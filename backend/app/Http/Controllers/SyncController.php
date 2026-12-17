<?php

namespace App\Http\Controllers;

use App\Models\User;
use App\Sync\Collections;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;
use Illuminate\Validation\ValidationException;

/**
 * Offline-first sync. A phone sends the records it changed since it last synced and gets back every change made
 * after its cursor (by any of the person's devices), in one call:
 *
 *   POST /api/sync  { "since": 0, "changes": { "transactions": [ {id, updated_at, deleted?, ...fields} ] } }
 *   → { "applied", "stale", "rejected": [...], "changes": { collection: [records] }, "cursor", "has_more" }
 *
 * Conflicts: per record, the change with the later updated_at (the phone's clock, in ms) wins; a tie keeps what's
 * stored. A clock set in the future is capped at the server's time, so one wrong clock can't win forever.
 * A record is rejected (listed in "rejected", the rest still apply) if it fails validation, has a field its collection
 * doesn't know, or would be new while the person already stores MAX_ROWS records.
 * The phone stores "cursor" and sends it as "since" next time; while "has_more" is true it should call again.
 */
class SyncController extends Controller
{
    public const MAX_PUSH = 1000;
    public const PAGE = 2000;
    /** Most records one person can store, across all collections; new records past it are rejected. */
    public const MAX_ROWS = 50_000;

    public function __invoke(Request $request): JsonResponse
    {
        $data = $request->validate([
            'since' => ['required', 'integer', 'min:0'],
            'changes' => ['present', 'array'],
            'changes.*' => ['array'],
        ]);
        $changes = $data['changes'];
        $unknown = array_diff(array_keys($changes), Collections::names());
        if ($unknown) {
            throw ValidationException::withMessages(['changes' => 'Unknown collection: '.implode(', ', $unknown)]);
        }
        if (array_sum(array_map('count', $changes)) > self::MAX_PUSH) {
            throw ValidationException::withMessages(['changes' => 'Send at most '.self::MAX_PUSH.' records per call.']);
        }

        $userId = $request->user()->id;
        $since = (int) $data['since'];

        // Push and pull run in one transaction while holding this person's lock, so the cursor handed back always
        // matches exactly the rows read: a sync running at the same time can't slip in a change the cursor skips.
        $result = DB::transaction(function () use ($userId, $changes, $since) {
            $version = $this->lockUser($userId);
            [$pushed, $version] = $this->apply($userId, $version, $changes);
            // A cursor ahead of the account (it was deleted and made again, or the database restored) would skip
            // changes: send everything again instead. The client keeps whichever copy is newer, so nothing is lost.
            $from = $since > $version ? 0 : $since;

            return $pushed + $this->pull($userId, $from, $version);
        });

        return response()->json($result);
    }

    /** Takes this person's sync lock for the rest of the transaction and returns their current sync_version. */
    private function lockUser(int $userId): int
    {
        if (DB::connection()->getDriverName() === 'sqlite') {
            // SQLite ignores FOR UPDATE and starts transactions deferred (reads don't block each other). Writing
            // first takes the database write lock now, so a second sync waits here (see busy_timeout) instead of
            // reading the same version and both handing out the same change numbers.
            DB::table('users')->where('id', $userId)->update(['sync_version' => DB::raw('sync_version')]);
        }

        return (int) User::whereKey($userId)->lockForUpdate()->firstOrFail()->sync_version;
    }

    /** @return array{0: array, 1: int} the push result and the person's sync_version after it */
    private function apply(int $userId, int $startVersion, array $changes): array
    {
        $version = $startVersion;
        $nowMs = (int) floor(microtime(true) * 1000);
        $applied = 0;
        $stale = 0;
        $rejected = [];
        $rows = null; // this person's stored row count, counted on the first insert

        foreach ($changes as $collection => $records) {
            foreach ($records as $i => $record) {
                if (! is_array($record)) {
                    $rejected[] = ['collection' => $collection, 'index' => $i, 'id' => null, 'errors' => ['record' => ['Must be an object.']]];

                    continue;
                }
                $id = is_scalar($record['id'] ?? null) ? $record['id'] : null;
                $unknown = Collections::unknownFields($collection, $record);
                if ($unknown) {
                    $rejected[] = ['collection' => $collection, 'index' => $i, 'id' => $id,
                        'errors' => array_fill_keys($unknown, ['Unknown field.'])];

                    continue;
                }
                $v = Validator::make($record, Collections::rules($collection, $record));
                if ($v->fails()) {
                    $rejected[] = ['collection' => $collection, 'index' => $i, 'id' => $id, 'errors' => $v->errors()->toArray()];

                    continue;
                }

                $updatedAt = min((int) $record['updated_at'], $nowMs);
                $deleted = (bool) ($record['deleted'] ?? false);
                $table = DB::table($collection);
                $existing = $table->clone()->where('user_id', $userId)->where('uid', $record['id'])->first(['id', 'client_updated_at']);
                if ($existing && (int) $existing->client_updated_at >= $updatedAt) {
                    $stale++; // an equal or newer change is already stored

                    continue;
                }
                if (! $existing) {
                    $rows ??= $this->storedRows($userId);
                    if ($rows >= self::MAX_ROWS) {
                        $rejected[] = ['collection' => $collection, 'index' => $i, 'id' => $id,
                            'errors' => ['id' => ['Storage limit reached ('.self::MAX_ROWS.' records). Delete old records first.']]];

                        continue;
                    }
                    $rows++;
                }

                $row = Collections::toRow($collection, $record, $deleted) + [
                    'client_updated_at' => $updatedAt,
                    'server_version' => ++$version,
                    'deleted' => $deleted,
                    'updated_at' => now(),
                ];
                if ($existing) {
                    $table->clone()->where('id', $existing->id)->update($row);
                } else {
                    $table->clone()->insert($row + ['user_id' => $userId, 'uid' => $record['id'], 'created_at' => now()]);
                }
                $applied++;
            }
        }

        if ($version !== $startVersion) {
            DB::table('users')->where('id', $userId)->update(['sync_version' => $version]);
        }

        return [['applied' => $applied, 'stale' => $stale, 'rejected' => $rejected], $version];
    }

    /**
     * How many live records this person has stored across every collection. Deletion markers don't count: they hold
     * no data, and counting them would mean deleting old records could never free room under the limit.
     */
    private function storedRows(int $userId): int
    {
        $total = 0;
        foreach (Collections::names() as $collection) {
            $total += DB::table($collection)->where('user_id', $userId)->where('deleted', false)->count();
        }

        return $total;
    }

    /** Changes after $since, oldest first, at most one page. $version is the person's sync_version, read under the lock. */
    private function pull(int $userId, int $since, int $version): array
    {
        $rows = [];
        foreach (Collections::names() as $collection) {
            $found = DB::table($collection)
                ->where('user_id', $userId)
                ->where('server_version', '>', $since)
                ->orderBy('server_version')
                ->limit(self::PAGE + 1)
                ->get();
            foreach ($found as $row) {
                $rows[] = [$collection, $row];
            }
        }
        usort($rows, fn ($a, $b) => $a[1]->server_version <=> $b[1]->server_version);

        $hasMore = count($rows) > self::PAGE;
        $rows = array_slice($rows, 0, self::PAGE);
        $out = array_fill_keys(Collections::names(), []);
        foreach ($rows as [$collection, $row]) {
            $out[$collection][] = Collections::toApi($collection, $row);
        }
        $cursor = $hasMore
            ? (int) end($rows)[1]->server_version
            : max($since, $version);

        return ['changes' => $out, 'cursor' => $cursor, 'has_more' => $hasMore];
    }
}
