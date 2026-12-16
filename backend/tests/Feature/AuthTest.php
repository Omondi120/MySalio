<?php

namespace Tests\Feature;

use App\Models\OtpCode;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class AuthTest extends TestCase
{
    use RefreshDatabase;

    public function test_sign_in_creates_account_then_signs_back_in(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712 345 678'])
            ->assertOk()->assertJson(['sent' => true, 'phone' => '+254712345678']);
        $this->assertSame('+254712345678', $this->sms[0][0]);

        $first = $this->postJson('/api/auth/verify', ['phone' => '+254712345678', 'code' => $this->lastCode(), 'device_name' => 'Pixel'])
            ->assertOk()->assertJson(['new_account' => true, 'user' => ['phone' => '+254712345678']]);
        $this->assertNotEmpty($first->json('token'));

        $this->travel(2)->minutes();
        $this->postJson('/api/auth/request-code', ['phone' => '254712345678'])->assertOk();
        $this->postJson('/api/auth/verify', ['phone' => '712345678', 'code' => $this->lastCode(), 'device_name' => 'Tablet'])
            ->assertOk()->assertJson(['new_account' => false]);
        $this->assertSame(1, User::count());
        $this->assertSame(2, $this->user()->tokens()->count());
    }

    public function test_codes_are_stored_hashed_not_in_plain_text(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
        $row = OtpCode::first();
        $this->assertStringNotContainsString($this->lastCode(), $row->code_hash);
        $this->assertSame(OtpCode::hashFor('+254712345678', $this->lastCode()), $row->code_hash);
    }

    public function test_rejects_numbers_that_are_not_kenyan_mobiles(): void
    {
        foreach (['', '12345', '0212345678', '+14155550123', '07123456789'] as $bad) {
            $this->postJson('/api/auth/request-code', ['phone' => $bad])->assertStatus(422)->assertJsonValidationErrors('phone');
        }
        $this->assertSame([], $this->sms);
    }

    public function test_wrong_code_counts_down_then_locks(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $good = $this->lastCode();
        $bad = $good === '000000' ? '111111' : '000000';

        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $bad, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', "That code isn't right. 4 tries left.");
        for ($i = 0; $i < 4; $i++) {
            $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $bad, 'device_name' => 'x'])->assertStatus(422);
        }
        // Locked: even the right code no longer works
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $good, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', 'This code has expired. Ask for a new one.');
        $this->assertSame(0, User::count());
    }

    public function test_code_expires_and_works_only_once(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $code = $this->lastCode();
        $this->travel(11)->minutes();
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $code, 'device_name' => 'x'])->assertStatus(422);

        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $code = $this->lastCode();
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $code, 'device_name' => 'x'])->assertOk();
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $code, 'device_name' => 'x'])->assertStatus(422);
    }

    public function test_only_the_newest_code_works(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $old = $this->lastCode();
        $this->travel(61)->seconds();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        if ($old !== $this->lastCode()) {
            $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $old, 'device_name' => 'x'])->assertStatus(422);
        }
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $this->lastCode(), 'device_name' => 'x'])->assertOk();
    }

    public function test_resend_waits_a_minute_and_caps_per_hour(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertStatus(429)->assertHeader('Retry-After');
        for ($i = 0; $i < 4; $i++) {
            $this->travel(61)->seconds();
            $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
        }
        $this->travel(61)->seconds();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertStatus(429)->assertJson(['retry_after' => 3600]);
        $this->assertCount(5, $this->sms);
    }

    public function test_logout_revokes_only_this_device(): void
    {
        $a = $this->signIn(device: 'Phone');
        $this->travel(2)->minutes();
        $b = $this->signIn(device: 'Tablet');

        $this->asUser($a)->postJson('/api/auth/logout')->assertOk();
        $this->asUser($a)->getJson('/api/me')->assertUnauthorized();
        $this->asUser($b)->getJson('/api/me')->assertOk();
    }

    public function test_signed_out_requests_are_refused(): void
    {
        $this->getJson('/api/me')->assertUnauthorized();
        $this->postJson('/api/sync', ['since' => 0, 'changes' => []])->assertUnauthorized();
        $this->getJson('/api/me/export')->assertUnauthorized();
        $this->deleteJson('/api/me')->assertUnauthorized();
    }

    public function test_old_codes_are_pruned_daily(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $this->travel(25)->hours();
        $this->artisan('schedule:test', ['--name' => 'prune-otp-codes'])->assertSuccessful();
        $this->assertSame(0, DB::table('otp_codes')->count());
    }
}
