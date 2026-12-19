<?php

namespace Tests\Feature;

use App\Http\Controllers\AuthController;
use App\Models\OtpCode;
use App\Models\User;
use App\Sms\LogSmsSender;
use App\Sms\SmsSender;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use RuntimeException;
use Tests\TestCase;

class AuthTest extends TestCase
{
    use RefreshDatabase;

    public function test_an_existing_account_signs_in_on_two_devices(): void
    {
        $this->account();
        $this->postJson('/api/auth/request-code', ['phone' => '0712 345 678'])
            ->assertOk()->assertJson(['sent' => true, 'phone' => '+254712345678']);
        $this->assertSame('+254712345678', $this->sms[0][0]);

        $first = $this->postJson('/api/auth/verify', ['phone' => '+254712345678', 'code' => $this->lastCode(), 'device_name' => 'Pixel'])
            ->assertOk()->assertJson(['user' => ['phone' => '+254712345678']]);
        $this->assertNotEmpty($first->json('token'));

        $this->travel(2)->minutes();
        $this->postJson('/api/auth/request-code', ['phone' => '254712345678'])->assertOk();
        $this->postJson('/api/auth/verify', ['phone' => '712345678', 'code' => $this->lastCode(), 'device_name' => 'Tablet'])->assertOk();
        $this->assertSame(1, User::count());
        $this->assertSame(2, $this->user()->tokens()->count());
    }

    public function test_a_number_without_an_account_cannot_create_one(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk(); // same answer as for an account
        $code = $this->lastCode();
        $bad = $code === '000000' ? '111111' : '000000';

        // A wrong code doesn't say whether the number has an account
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $bad, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonValidationErrors('code')->assertJsonMissingValidationErrors('phone');
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $code, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonValidationErrors('phone')->assertJsonMissing(['token']);

        $this->assertSame(0, User::count());
        $this->assertSame(0, DB::table('personal_access_tokens')->count());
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
        $this->account();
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
        $this->account();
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

    public function test_the_last_try_can_be_used_only_once(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $good = $this->lastCode();
        $bad = $good === '000000' ? '111111' : '000000';
        DB::table('otp_codes')->update(['attempts' => 4]);

        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $bad, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', "That code isn't right. Ask for a new one.");
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $bad, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', 'This code has expired. Ask for a new one.');
        $this->assertSame(5, (int) DB::table('otp_codes')->value('attempts'));
    }

    public function test_a_try_is_claimed_atomically_even_if_another_request_took_the_last_one(): void
    {
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $good = $this->lastCode();
        DB::table('otp_codes')->update(['attempts' => 4]);

        // Another request claims the last try right after this one has read the code (attempts still 4)
        $this->afterQuery('select * from "otp_codes"', fn () => DB::table('otp_codes')->update(['attempts' => 5]));

        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $good, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', 'This code has expired. Ask for a new one.');
        $this->assertSame(0, User::count());
        $this->assertSame(5, (int) DB::table('otp_codes')->value('attempts'));
    }

    public function test_a_right_code_signs_in_only_once_even_in_parallel(): void
    {
        $this->account();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678']);
        $code = $this->lastCode();

        // Another request with the same code uses it up while this one is between checking and consuming it
        $this->afterQuery('update "otp_codes" set "attempts"', fn () => DB::table('otp_codes')->update(['consumed_at' => now()]));

        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $code, 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', 'This code has expired. Ask for a new one.');
        $this->assertSame(0, DB::table('personal_access_tokens')->count());
    }

    public function test_a_used_code_does_not_count_as_a_wrong_try(): void
    {
        $this->signIn();
        $row = DB::table('otp_codes')->first();
        $this->assertNotNull($row->consumed_at);
        $this->assertSame(0, (int) $row->attempts);
    }

    public function test_codes_per_phone_are_capped_per_day(): void
    {
        for ($i = 0; $i < AuthController::MAX_CODES_PER_DAY; $i++) {
            $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
            $this->travel(13)->minutes(); // under the hourly limit
        }
        $res = $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])
            ->assertStatus(429)->assertJsonPath('message', 'Too many codes for this number today. Try again tomorrow.')->assertHeader('Retry-After');
        // Until the first code is 24 hours old: it was sent 130 minutes ago
        $this->assertEqualsWithDelta(86_400 - 130 * 60, $res->json('retry_after'), 2);
        $this->assertCount(AuthController::MAX_CODES_PER_DAY, $this->sms);

        // Another number isn't affected, and the limit clears as codes age out
        $this->postJson('/api/auth/request-code', ['phone' => '0722000111'])->assertOk();
        $this->travel($res->json('retry_after') + 1)->seconds();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
    }

    public function test_many_wrong_codes_lock_the_number_for_the_day(): void
    {
        for ($n = 0; $n < 3; $n++) {
            $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
            $bad = $this->lastCode() === '000000' ? '111111' : '000000';
            for ($i = 0; $i < AuthController::MAX_ATTEMPTS; $i++) {
                $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $bad, 'device_name' => 'x'])->assertStatus(422);
            }
            $this->travel(13)->minutes();
        }
        $msg = 'Too many wrong codes for this number. Try again tomorrow.';
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])
            ->assertStatus(429)->assertJsonPath('message', $msg)->assertJsonStructure(['message', 'retry_after']);
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => '123456', 'device_name' => 'x'])
            ->assertStatus(429)->assertJsonPath('message', $msg);
        $this->assertCount(3, $this->sms);

        $this->travel(1)->day();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
    }

    public function test_a_failed_sms_keeps_the_previous_code_and_uses_no_quota(): void
    {
        $this->account();
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertOk();
        $first = $this->lastCode();
        $this->travel(61)->seconds();

        $this->app->instance(SmsSender::class, new class implements SmsSender
        {
            public function send(string $phone, string $message): void
            {
                throw new RuntimeException('Gateway down');
            }
        });
        $this->postJson('/api/auth/request-code', ['phone' => '0712345678'])->assertStatus(503)->assertJsonStructure(['message']);

        $this->assertSame(1, DB::table('otp_codes')->count());
        $this->postJson('/api/auth/verify', ['phone' => '0712345678', 'code' => $first, 'device_name' => 'x'])->assertOk();
    }

    public function test_the_log_sms_driver_only_runs_locally_or_in_tests(): void
    {
        config(['services.sms.driver' => 'log']);
        foreach (['local' => true, 'testing' => true, 'staging' => false, 'production' => false] as $env => $allowed) {
            $this->app['env'] = $env;
            $this->app->forgetInstance(SmsSender::class);
            try {
                $this->assertInstanceOf(LogSmsSender::class, $this->app->make(SmsSender::class));
                $this->assertTrue($allowed, "log driver should be refused in {$env}");
            } catch (RuntimeException $e) {
                $this->assertFalse($allowed, "log driver should work in {$env}");
                $this->assertStringContainsString('SMS_DRIVER=log', $e->getMessage());
            }
        }
    }

    public function test_tokens_are_prefixed_and_expire(): void
    {
        $this->assertSame('msl_', config('sanctum.token_prefix'));
        $this->assertSame(60 * 24 * 90, config('sanctum.expiration'));

        $token = $this->signIn();
        $this->assertMatchesRegularExpression('/^\d+\|msl_/', $token);
        $this->travel(89)->days();
        $this->asUser($token)->getJson('/api/me')->assertOk();
        $this->travel(2)->days();
        $this->asUser($token)->getJson('/api/me')->assertUnauthorized();
    }

    /** Runs $then once, right after the first query whose SQL starts with $sqlStart (simulates a parallel request). */
    private function afterQuery(string $sqlStart, callable $then): void
    {
        $done = false;
        DB::listen(function ($query) use (&$done, $sqlStart, $then) {
            if (! $done && str_starts_with($query->sql, $sqlStart)) {
                $done = true;
                $then();
            }
        });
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
