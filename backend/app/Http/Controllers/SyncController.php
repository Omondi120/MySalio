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
 * The phone stores "cursor" and sends it as "since" next time; while "has_more" is true it should call again.
 */
class SyncController extends Controller
{
    public const MAX_PUSH = 1000;
    public const PAGE = 2000;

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
        $result = DB::transaction(fn () => $this->apply($userId, $changes));

        return response()->json($result + $this->pull($userId, (int) $data['since']));
    }

    private function apply(int $userId, array $changes): array
    {
        $user = User::whereKey($userId)->lockForUpdate()->firstOrFail(); // one sync at a time per person
        $version = $user->sync_version;
        $nowMs = (int) floor(microtime(true) * 1000);
        $applied = 0;
        $stale = 0;
        $rejected = [];

        foreach ($changes as $collection => $records) {
            foreach ($records as $i => $record) {
                if (! is_array($record)) {
                    $rejected[] = ['collection' => $collection, 'index' => $i, 'id' => null, 'errors' => ['record' => ['Must be an object.']]];

                    continue;
                }
                $v = Validator::make($record, Collections::rules($collection, $record));
                if ($v->fails()) {
                    $rejected[] = ['collection' => $collection, 'index' => $i, 'id' => is_scalar($record['id'] ?? null) ? $record['id'] : null, 'errors' => $v->errors()->toArray()];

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

        if ($version !== $user->sync_version) {
            $user->forceFill(['sync_version' => $version])->save();
        }

        return ['applied' => $applied, 'stale' => $stale, 'rejected' => $rejected];
    }

    /** Changes after $since, oldest first, at most one page. */
    private function pull(int $userId, int $since): array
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
            : max($since, (int) User::whereKey($userId)->value('sync_version'));

        return ['changes' => $out, 'cursor' => $cursor, 'has_more' => $hasMore];
    }
}
