<?php

namespace Tests\Feature;

use App\Models\User;
use App\Sync\Collections;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class AccountTest extends TestCase
{
    use RefreshDatabase;

    private function addData(string $token): void
    {
        $t = 1_797_000_000_000;
        $this->asUser($token)->postJson('/api/sync', ['since' => 0, 'changes' => [
            'months' => [['id' => '2026-12', 'updated_at' => $t, 'ym' => '2026-12', 'income' => 30000]],
            'transactions' => [
                ['id' => 't1', 'updated_at' => $t, 'date' => '2026-12-13', 'amount' => 150, 'cat_id' => 'food'],
                ['id' => 't2', 'updated_at' => $t, 'date' => '2026-12-13', 'amount' => 90, 'cat_id' => 'food'],
            ],
            'goals' => [['id' => 'g1', 'updated_at' => $t, 'name' => 'Fund', 'target' => 5000]],
        ]])->assertJson(['applied' => 4]);
        $this->asUser($token)->postJson('/api/sync', ['since' => 4, 'changes' => [
            'transactions' => [['id' => 't2', 'updated_at' => $t + 1, 'deleted' => true]],
        ]])->assertJson(['applied' => 1]);
    }

    public function test_me_shows_the_account(): void
    {
        $token = $this->signIn();
        $this->asUser($token)->getJson('/api/me')->assertOk()->assertJson(['user' => ['phone' => '+254712345678']]);
    }

    public function test_export_contains_all_live_data_and_devices(): void
    {
        $token = $this->signIn(device: 'Pixel 8');
        $this->addData($token);

        $res = $this->asUser($token)->getJson('/api/me/export')->assertOk();
        $this->assertStringContainsString('attachment; filename="mysalio-export-', $res->headers->get('Content-Disposition'));
        $res->assertJsonPath('account.phone', '+254712345678')
            ->assertJsonPath('devices.0.name', 'Pixel 8')
            ->assertJsonPath('data.months.0.income', 30000)
            ->assertJsonPath('data.goals.0.name', 'Fund');
        $this->assertSame(['t1'], array_column($res->json('data.transactions'), 'id')); // deleted t2 left out
        $this->assertSame(Collections::names(), array_keys($res->json('data')));
    }

    public function test_delete_needs_the_phone_number_typed_again(): void
    {
        $token = $this->signIn();
        $this->asUser($token)->deleteJson('/api/me')->assertStatus(422);
        $this->asUser($token)->deleteJson('/api/me', ['confirm_phone' => '0799999999'])->assertStatus(422);
        $this->assertSame(1, User::count());
    }

    public function test_delete_removes_the_account_and_everything_in_it(): void
    {
        $mine = $this->signIn('0712345678');
        $theirs = $this->signIn('0722000111');
        $this->addData($mine);
        $this->addData($theirs);

        $this->asUser($mine)->deleteJson('/api/me', ['confirm_phone' => '0712 345 678'])->assertNoContent();

        $this->asUser($mine)->getJson('/api/me')->assertUnauthorized();
        $this->assertSame(['+254722000111'], User::pluck('phone')->all());
        $gone = User::query()->where('phone', '+254712345678')->exists();
        $this->assertFalse($gone);
        $this->assertSame(0, DB::table('otp_codes')->where('phone', '+254712345678')->count());
        $this->assertSame(1, DB::table('personal_access_tokens')->count());
        foreach (Collections::names() as $collection) {
            $this->assertSame(0, DB::table($collection)->whereNotIn('user_id', User::pluck('id'))->count(), $collection);
        }
        // The other person's data is untouched
        $this->assertSame(2, DB::table('transactions')->count());

        // Signing in again with that number starts a fresh, empty account
        $this->travel(2)->minutes();
        $again = $this->signIn('0712345678');
        $this->asUser($again)->postJson('/api/sync', ['since' => 0, 'changes' => (object) []])
            ->assertJson(['cursor' => 0, 'changes' => ['transactions' => []]]);
    }
}
