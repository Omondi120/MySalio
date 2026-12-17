<?php

namespace Tests\Feature;

use App\Http\Controllers\SyncController;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class SyncTest extends TestCase
{
    use RefreshDatabase;

    private function sync(string $token, int $since, array $changes = [])
    {
        return $this->asUser($token)->postJson('/api/sync', ['since' => $since, 'changes' => (object) $changes]);
    }

    private function tx(string $id, int $at, array $over = []): array
    {
        return $over + ['id' => $id, 'updated_at' => $at, 'date' => '2026-12-13', 'amount' => 150, 'cat_id' => 'food', 'method' => 'Cash', 'note' => 'Lunch'];
    }

    public function test_a_full_budget_round_trips_between_two_phones(): void
    {
        $phone = $this->signIn(device: 'Phone');
        $t = 1_797_000_000_000;
        $budget = [
            'categories' => [['id' => 'food', 'updated_at' => $t, 'name' => 'Food', 'icon' => 'F', 'color' => '#3FB979', 'carry' => true, 'position' => 0]],
            'months' => [['id' => '2026-12', 'updated_at' => $t, 'ym' => '2026-12', 'income' => 30000]],
            'extra_incomes' => [['id' => 'x1', 'updated_at' => $t, 'ym' => '2026-12', 'amount' => 2000, 'note' => 'Side job', 'date' => '2026-12-10']],
            'budget_lines' => [
                ['id' => 'l1', 'updated_at' => $t, 'ym' => '2026-12', 'type' => 'fixed', 'name' => 'Rent', 'amount' => 9000, 'paid' => true, 'paid_amt' => 9500, 'due' => 5],
                ['id' => 'l2', 'updated_at' => $t, 'ym' => '2026-12', 'type' => 'spend', 'amount' => 7000, 'cat_id' => 'food'],
                ['id' => 'l3', 'updated_at' => $t, 'ym' => '2026-12', 'type' => 'fixed', 'name' => 'Fuliza', 'amount' => 3000, 'kind' => 'loan', 'paid' => false, 'paid_amt' => 1000, 'due' => 31],
                ['id' => 'l4', 'updated_at' => $t, 'ym' => '2026-12', 'type' => 'save', 'name' => 'Emergency', 'amount' => 3000, 'goal_id' => 'g1'],
            ],
            'transactions' => [$this->tx('t1', $t)],
            'goals' => [['id' => 'g1', 'updated_at' => $t, 'name' => 'Emergency fund', 'target' => 50000, 'start' => 15000, 'by_ym' => '2027-12']],
            'goal_moves' => [['id' => 'm1', 'updated_at' => $t, 'goal_id' => 'g1', 'date' => '2026-12-05', 'amount' => -500, 'note' => 'Withdrawn']],
            'settings' => [
                ['id' => 'start_day', 'updated_at' => $t, 'value' => 25],
                ['id' => 'lang', 'updated_at' => $t, 'value' => 'sw'],
                ['id' => 'name', 'updated_at' => $t, 'value' => 'Isaya'],
            ],
        ];
        $push = $this->sync($phone, 0, $budget)->assertOk()->assertJson(['applied' => 13, 'stale' => 0, 'rejected' => [], 'has_more' => false]);
        $this->assertSame(13, $push->json('cursor'));

        $this->travel(2)->minutes();
        $tablet = $this->signIn(device: 'Tablet');
        $pull = $this->sync($tablet, 0)->assertOk()->json();
        $this->assertSame(13, $pull['cursor']);
        foreach ($budget as $collection => $records) {
            $this->assertCount(count($records), $pull['changes'][$collection], $collection);
            foreach ($records as $i => $sent) {
                $got = $pull['changes'][$collection][$i];
                foreach ($sent as $k => $v) {
                    $this->assertSame($v, $got[$k], "{$collection}.{$sent['id']}.{$k}");
                }
                $this->assertFalse($got['deleted']);
            }
        }
        // Fields a phone left out come back as null, not missing
        $this->assertNull($pull['changes']['budget_lines'][1]['name']);

        // Nothing new after the cursor
        $this->sync($tablet, 13)->assertOk()->assertJson(['cursor' => 13, 'changes' => ['transactions' => []]]);
    }

    public function test_the_latest_change_wins_whatever_order_it_arrives_in(): void
    {
        $a = $this->signIn(device: 'A');
        $t = 1_797_000_000_000;
        $this->sync($a, 0, ['transactions' => [$this->tx('t1', $t + 500, ['amount' => 300])]])->assertJson(['applied' => 1]);
        // An older edit from another phone arrives late: ignored
        $this->sync($a, 1, ['transactions' => [$this->tx('t1', $t + 100, ['amount' => 999])]])->assertJson(['applied' => 0, 'stale' => 1, 'cursor' => 1]);
        // The same edit sent twice (a retry): ignored
        $this->sync($a, 1, ['transactions' => [$this->tx('t1', $t + 500, ['amount' => 300])]])->assertJson(['applied' => 0, 'stale' => 1]);
        // A newer edit: applied
        $res = $this->sync($a, 1, ['transactions' => [$this->tx('t1', $t + 900, ['amount' => 450])]])->assertJson(['applied' => 1, 'cursor' => 2]);
        $this->assertSame(450, $res->json('changes.transactions.0.amount'));
        $this->assertSame(1, DB::table('transactions')->count());
    }

    public function test_a_clock_set_in_the_future_cannot_win_forever(): void
    {
        $a = $this->signIn();
        $future = (int) (microtime(true) * 1000) + 365 * 86_400_000;
        $this->sync($a, 0, ['transactions' => [$this->tx('t1', $future, ['amount' => 999])]])->assertJson(['applied' => 1]);
        $stored = (int) DB::table('transactions')->value('client_updated_at');
        $this->assertLessThan($future, $stored);

        $this->travel(5)->seconds();
        $this->sync($a, 1, ['transactions' => [$this->tx('t1', (int) (microtime(true) * 1000) + 10_000, ['amount' => 200])]])
            ->assertJson(['applied' => 1]);
        $this->assertSame(200, (int) DB::table('transactions')->value('amount'));
    }

    public function test_deleting_wipes_the_data_but_tells_other_phones(): void
    {
        $a = $this->signIn();
        $t = 1_797_000_000_000;
        $this->sync($a, 0, ['transactions' => [$this->tx('t1', $t)]]);
        $res = $this->sync($a, 1, ['transactions' => [['id' => 't1', 'updated_at' => $t + 1, 'deleted' => true]]])->assertJson(['applied' => 1]);
        $this->assertSame(['id' => 't1', 'updated_at' => $t + 1, 'version' => 2, 'deleted' => true, 'date' => null, 'amount' => null, 'cat_id' => null, 'method' => null, 'note' => null],
            $res->json('changes.transactions.0'));
        $row = DB::table('transactions')->first();
        $this->assertNull($row->note);
        $this->assertNull($row->amount);

        // An older edit can't bring it back
        $this->sync($a, 2, ['transactions' => [$this->tx('t1', $t)]])->assertJson(['stale' => 1]);
    }

    public function test_bad_records_are_rejected_one_by_one_and_the_rest_apply(): void
    {
        $a = $this->signIn();
        $t = 1_797_000_000_000;
        $res = $this->sync($a, 0, [
            'transactions' => [
                $this->tx('ok', $t),
                $this->tx('neg', $t, ['amount' => -5]),
                $this->tx('date', $t, ['date' => '13/12/2026']),
                $this->tx('bad id!', $t),
                $this->tx('method', $t, ['method' => 'Card']),
                'not an object',
            ],
            'budget_lines' => [['id' => 'l1', 'updated_at' => $t, 'ym' => '2026-12', 'type' => 'spend', 'amount' => 100]], // limit without a category
            'months' => [['id' => '2026-11', 'updated_at' => $t, 'ym' => '2026-12', 'income' => 1]], // id must be the month
            'settings' => [['id' => 'start_day', 'updated_at' => $t, 'value' => 31], ['id' => 'pin', 'updated_at' => $t, 'value' => '1234']],
        ])->assertOk()->assertJson(['applied' => 1]);

        $rejected = collect($res->json('rejected'))->map(fn ($r) => $r['collection'].':'.($r['id'] ?? $r['index']))->all();
        $this->assertSame(['transactions:neg', 'transactions:date', 'transactions:bad id!', 'transactions:method', 'transactions:5',
            'budget_lines:l1', 'months:2026-11', 'settings:start_day', 'settings:pin'], $rejected);
        $this->assertSame(1, DB::table('transactions')->count());
    }

    public function test_records_with_unknown_fields_are_rejected(): void
    {
        $a = $this->signIn();
        $t = 1_797_000_000_000;
        $res = $this->sync($a, 0, [
            'transactions' => [
                $this->tx('ok', $t, ['version' => 7]), // echoed back from the server: tolerated
                $this->tx('extra', $t, ['user_id' => 99, 'pin' => '1234']),
                ['id' => 'gone', 'updated_at' => $t, 'deleted' => true, 'secret' => 'x'],
            ],
            'settings' => [['id' => 'lang', 'updated_at' => $t, 'value' => 'en', 'other' => 1]],
        ])->assertOk()->assertJson(['applied' => 1]);

        $rejected = $res->json('rejected');
        $this->assertSame(['extra', 'gone', 'lang'], array_column($rejected, 'id'));
        $this->assertSame(['user_id' => ['Unknown field.'], 'pin' => ['Unknown field.']], $rejected[0]['errors']);
        $this->assertSame(['secret'], array_keys($rejected[1]['errors']));
        $this->assertSame(1, DB::table('transactions')->count());
    }

    public function test_new_records_past_the_storage_limit_are_rejected(): void
    {
        $a = $this->signIn();
        $userId = $this->user()->id;
        $t = 1_797_000_000_000;
        $this->sync($a, 0, ['transactions' => [$this->tx('keep', $t)]])->assertJson(['applied' => 1]);
        // Fill up to one short of the limit
        $now = now();
        foreach (array_chunk(range(2, SyncController::MAX_ROWS - 1), 1000) as $chunk) {
            DB::table('goal_moves')->insert(array_map(fn ($i) => [
                'user_id' => $userId, 'uid' => "m{$i}", 'client_updated_at' => $t, 'server_version' => 1, 'deleted' => false,
                'goal_id' => 'g1', 'amount' => 1, 'created_at' => $now, 'updated_at' => $now,
            ], $chunk));
        }

        $res = $this->sync($a, 1, ['transactions' => [
            $this->tx('new1', $t),
            $this->tx('new2', $t),
            $this->tx('keep', $t + 1, ['amount' => 999]), // editing or deleting existing records is still allowed
        ], 'goal_moves' => [['id' => 'm2', 'updated_at' => $t + 1, 'deleted' => true]]])->assertOk()->assertJson(['applied' => 3]);
        $this->assertSame(['new2'], array_column($res->json('rejected'), 'id'));
        $this->assertSame(999, (int) DB::table('transactions')->where('uid', 'keep')->value('amount'));

        // Someone else isn't affected
        $other = $this->signIn('0722000111');
        $this->sync($other, 0, ['transactions' => [$this->tx('t1', $t)]])->assertJson(['applied' => 1, 'rejected' => []]);
    }

    public function test_deleting_records_frees_room_under_the_storage_limit(): void
    {
        $a = $this->signIn();
        $userId = $this->user()->id;
        $t = 1_797_000_000_000;
        $now = now();
        // At the limit, with 1000 of those rows already deleted (markers only)
        foreach (array_chunk(range(1, SyncController::MAX_ROWS), 1000) as $i => $chunk) {
            DB::table('goal_moves')->insert(array_map(fn ($n) => [
                'user_id' => $userId, 'uid' => "m{$n}", 'client_updated_at' => $t, 'server_version' => 1, 'deleted' => $i === 0,
                'goal_id' => $i === 0 ? null : 'g1', 'amount' => $i === 0 ? null : 1, 'created_at' => $now, 'updated_at' => $now,
            ], $chunk));
        }
        $this->sync($a, 1, ['transactions' => [$this->tx('new', $t)]])->assertOk()->assertJson(['applied' => 1, 'rejected' => []]);
    }

    public function test_malformed_settings_are_rejected_not_a_server_error_and_numbers_stay_numbers(): void
    {
        $a = $this->signIn();
        $t = 1_797_000_000_000;
        $this->sync($a, 0, ['settings' => [
            ['id' => ['x'], 'updated_at' => $t, 'value' => 1],
            ['id' => 'start_day', 'updated_at' => $t, 'value' => '5'],
        ]])->assertOk()->assertJson(['applied' => 1]);

        $back = $this->sync($a, 0)->json('changes.settings.0');
        $this->assertSame(5, $back['value']);
    }

    public function test_a_cursor_ahead_of_the_account_gets_everything_again(): void
    {
        // The account was deleted and made again (or the database restored): the phone's cursor is from before
        $a = $this->signIn();
        $t = 1_797_000_000_000;
        $this->sync($a, 0, ['transactions' => [$this->tx('t1', $t), $this->tx('t2', $t)]])->assertJson(['applied' => 2]);
        $res = $this->sync($a, 5000)->assertOk();
        $this->assertSame(['t1', 't2'], array_column($res->json('changes.transactions'), 'id'));
        $this->assertSame(2, $res->json('cursor'));
    }

    public function test_the_cursor_never_skips_a_change_committed_during_a_pull(): void
    {
        $a = $this->signIn(device: 'A');
        $userId = $this->user()->id;
        $t = 1_797_000_000_000;
        $this->sync($a, 0, ['transactions' => [$this->tx('t1', $t)]])->assertJson(['cursor' => 1]);

        // While A's pull reads the tables, another device's change (version 2) lands in a table A already read.
        // The cursor must stay at the version A saw, not jump past the change.
        $done = false;
        DB::listen(function ($query) use (&$done, $userId, $t) {
            if (! $done && str_starts_with($query->sql, 'select * from "settings"')) {
                $done = true;
                DB::table('categories')->insert(['user_id' => $userId, 'uid' => 'late', 'client_updated_at' => $t, 'server_version' => 2,
                    'deleted' => false, 'name' => 'Late', 'created_at' => now(), 'updated_at' => now()]);
                DB::table('users')->where('id', $userId)->update(['sync_version' => 2]);
            }
        });
        $res = $this->sync($a, 1)->assertOk();
        $this->assertSame(1, $res->json('cursor'));
        $this->assertSame([], $res->json('changes.categories'));

        $next = $this->sync($a, 1)->assertOk();
        $this->assertSame(['late'], array_column($next->json('changes.categories'), 'id'));
        $this->assertSame(2, $next->json('cursor'));
    }

    public function test_two_phones_taking_turns_see_every_change(): void
    {
        $a = $this->signIn(device: 'A');
        $this->travel(2)->minutes();
        $b = $this->signIn(device: 'B');
        $t = 1_797_000_000_000;
        $cursor = ['a' => 0, 'b' => 0];
        $seen = ['a' => [], 'b' => []];
        for ($i = 0; $i < 6; $i++) {
            foreach (['a' => $a, 'b' => $b] as $who => $token) {
                $res = $this->sync($token, $cursor[$who], ['transactions' => [$this->tx("{$who}{$i}", $t + $i)]])->assertOk()->json();
                foreach ($res['changes']['transactions'] as $r) {
                    $seen[$who][$r['id']] = true;
                }
                $cursor[$who] = $res['cursor'];
            }
        }
        foreach (['a', 'b'] as $who) {
            $res = $this->sync($who === 'a' ? $a : $b, $cursor[$who])->json();
            foreach ($res['changes']['transactions'] as $r) {
                $seen[$who][$r['id']] = true;
            }
            $this->assertCount(12, $seen[$who], $who);
            $this->assertSame(12, $res['cursor']);
        }
    }

    public function test_unknown_collections_and_oversized_pushes_are_refused_whole(): void
    {
        $a = $this->signIn();
        $this->sync($a, 0, ['passwords' => []])->assertStatus(422);
        $many = array_map(fn ($i) => $this->tx("t{$i}", 1_797_000_000_000), range(1, SyncController::MAX_PUSH + 1));
        $this->sync($a, 0, ['transactions' => $many])->assertStatus(422);
        $this->assertSame(0, DB::table('transactions')->count());
    }

    public function test_one_persons_data_is_never_visible_to_another(): void
    {
        $isaya = $this->signIn('0712345678');
        $other = $this->signIn('0722000111');
        $t = 1_797_000_000_000;
        $this->sync($isaya, 0, ['transactions' => [$this->tx('t1', $t, ['note' => 'Private'])]]);
        // Same record id from someone else: a separate record, and it can't overwrite Isaya's
        $this->sync($other, 0, ['transactions' => [$this->tx('t1', $t + 5, ['note' => 'Theirs'])]])->assertJson(['applied' => 1, 'cursor' => 1]);

        $this->assertSame('Private', $this->sync($isaya, 0)->json('changes.transactions.0.note'));
        $this->assertSame(['Theirs'], array_column($this->sync($other, 0)->json('changes.transactions'), 'note'));
    }

    public function test_large_histories_come_back_in_pages(): void
    {
        $a = $this->signIn();
        $t = 1_797_000_000_000;
        for ($batch = 0; $batch < 3; $batch++) {
            $this->sync($a, 0, ['transactions' => array_map(fn ($i) => $this->tx("t{$batch}-{$i}", $t), range(1, 1000))])->assertJson(['applied' => 1000]);
        }
        $this->sync($a, 0, ['goals' => [['id' => 'g1', 'updated_at' => $t, 'name' => 'Last', 'target' => 10]]]);

        $seen = [];
        $since = 0;
        $calls = 0;
        do {
            $res = $this->sync($a, $since)->assertOk()->json();
            foreach ($res['changes'] as $collection => $records) {
                foreach ($records as $r) {
                    $seen[$collection.':'.$r['id']] = true;
                }
            }
            $since = $res['cursor'];
            $calls++;
        } while ($res['has_more']);

        $this->assertSame(2, $calls);
        $this->assertCount(3001, $seen);
        $this->assertSame(3001, $since);
    }
}
