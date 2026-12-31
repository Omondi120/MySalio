<?php

namespace Tests\Feature;

use App\Models\PushDevice;
use App\Models\ResetCode;
use App\Models\User;
use App\Push\InvalidPushToken;
use App\Push\PushSender;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

/** Username + password sign-in, the recovery code, and reset codes sent as phone notifications. */
class PasswordAuthTest extends TestCase
{
    use RefreshDatabase;

    /** @var array<int, array{0: string, 1: string}> token, body */
    private array $pushes = [];
    /** @var string[] */
    private array $deadTokens = [];

    protected function setUp(): void
    {
        parent::setUp();
        $this->app->instance(PushSender::class, new class($this) implements PushSender {
            public function __construct(private PasswordAuthTest $t) {}

            public function send(string $token, string $title, string $body): void
            {
                $this->t->pushed($token, $body);
            }
        });
    }

    public function pushed(string $token, string $body): void
    {
        if (in_array($token, $this->deadTokens, true)) {
            throw new InvalidPushToken('gone');
        }
        $this->pushes[] = [$token, $body];
    }

    private function register(string $username = 'Isaya', string $password = 'kitabu-2026'): array
    {
        return $this->postJson('/api/auth/register', ['username' => $username, 'password' => $password, 'device_name' => 'Pixel', 'terms_version' => '2026-12-19'])
            ->assertCreated()->json();
    }

    private function lastPushCode(): string
    {
        preg_match('/\b(\d{6})\b/', end($this->pushes)[1], $m);

        return $m[1];
    }

    public function test_register_then_sign_in_with_any_case(): void
    {
        $r = $this->register();
        $this->assertSame('isaya', $r['user']['username']);
        $this->assertMatchesRegularExpression('/^[A-Z2-9]{4}(-[A-Z2-9]{4}){3}$/', $r['recovery_code']);
        $this->assertNotEmpty($r['token']);

        $user = User::first();
        $this->assertNotSame('kitabu-2026', $user->password);
        $this->assertStringNotContainsString(str_replace('-', '', $r['recovery_code']), (string) $user->recovery_code_hash);

        $this->postJson('/api/auth/login', ['username' => 'ISAYA', 'password' => 'kitabu-2026', 'device_name' => 'Tablet'])
            ->assertOk()->assertJsonPath('user.username', 'isaya');
        $this->getJson('/api/me', ['Authorization' => 'Bearer '.$r['token']])->assertOk()->assertJsonMissingPath('user.password');
    }

    public function test_register_needs_and_records_acceptance_of_the_terms(): void
    {
        $this->postJson('/api/auth/register', ['username' => 'wanjiru', 'password' => 'long-enough', 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonValidationErrors('terms_version');
        $this->assertSame(0, User::count());

        $r = $this->register();
        $this->assertSame('2026-12-19', User::first()->terms_version);
        $this->assertNotNull(User::first()->terms_accepted_at);
        $this->getJson('/api/me/export', ['Authorization' => 'Bearer '.$r['token']])->assertOk()->assertJsonPath('account.terms_version', '2026-12-19');
    }

    public function test_old_reset_codes_and_expired_sign_ins_are_cleaned_up(): void
    {
        $this->register();
        $user = User::first();
        foreach ([now()->subDays(2), now()] as $i => $at) {
            \Illuminate\Support\Facades\DB::table('reset_codes')->insert(['user_id' => $user->id, 'code_hash' => "h$i", 'expires_at' => $at, 'created_at' => $at, 'updated_at' => $at]);
        }
        $user->tokens()->update(['created_at' => now()->subDays(92)]);

        $events = collect(app(\Illuminate\Console\Scheduling\Schedule::class)->events());
        $events->first(fn ($e) => $e->description === 'prune-reset-codes')->run($this->app);
        $this->artisan('sanctum:prune-expired --hours=24')->assertSuccessful();

        $this->assertSame(['h1'], \Illuminate\Support\Facades\DB::table('reset_codes')->pluck('code_hash')->all());
        $this->assertSame(0, $user->tokens()->count());
        $this->assertTrue($events->contains(fn ($e) => str_contains((string) $e->command, 'sanctum:prune-expired')));

        // Used-up counters go too (a username can be in the name); ones still counting stay
        \Illuminate\Support\Facades\DB::table('cache')->insert([
            ['key' => 'login:old', 'value' => 'i:5;', 'expiration' => now()->subHour()->timestamp],
            ['key' => 'login:live', 'value' => 'i:5;', 'expiration' => now()->addHour()->timestamp],
        ]);
        $events->first(fn ($e) => $e->description === 'prune-expired-cache')->run($this->app);
        $this->assertSame(['login:live'], \Illuminate\Support\Facades\DB::table('cache')->where('key', 'like', 'login:%')->pluck('key')->all());
    }

    public function test_register_rejects_taken_names_short_passwords_and_odd_characters(): void
    {
        $this->register();
        $this->postJson('/api/auth/register', ['username' => 'isaya', 'password' => 'another-one', 'device_name' => 'x', 'terms_version' => '2026-12-19'])
            ->assertStatus(422)->assertJsonValidationErrors('username');
        $this->postJson('/api/auth/register', ['username' => 'wanjiru', 'password' => 'short', 'device_name' => 'x', 'terms_version' => '2026-12-19'])
            ->assertStatus(422)->assertJsonValidationErrors('password');
        $this->postJson('/api/auth/register', ['username' => 'wa njiru!', 'password' => 'long-enough', 'device_name' => 'x', 'terms_version' => '2026-12-19'])
            ->assertStatus(422)->assertJsonValidationErrors('username');
    }

    public function test_wrong_password_gives_the_same_answer_as_unknown_user_and_locks_after_ten(): void
    {
        $this->register();
        $wrong = $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'nope-nope', 'device_name' => 'x'])->assertStatus(422);
        $unknown = $this->postJson('/api/auth/login', ['username' => 'nobody', 'password' => 'nope-nope', 'device_name' => 'x'])->assertStatus(422);
        $this->assertSame($wrong->json('errors'), $unknown->json('errors'));

        for ($i = 1; $i < 10; $i++) {
            $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'nope-'.$i.'xxx', 'device_name' => 'x']);
        }
        $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'kitabu-2026', 'device_name' => 'x'])
            ->assertStatus(429)->assertJsonStructure(['retry_after']);
        $this->travel(16)->minutes();
        $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'kitabu-2026', 'device_name' => 'x'])->assertOk();
    }

    public function test_forgot_sends_a_code_to_signed_in_phones_and_reset_signs_out_everywhere(): void
    {
        $r = $this->register();
        $auth = ['Authorization' => 'Bearer '.$r['token']];
        $this->postJson('/api/devices', ['push_token' => 'phone-token-1', 'platform' => 'android'], $auth)->assertOk();

        $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertOk()->assertJson(['sent' => true]);
        $this->assertCount(1, $this->pushes);
        $this->assertSame('phone-token-1', $this->pushes[0][0]);
        $this->assertSame(1, ResetCode::count());
        $this->assertStringNotContainsString($this->lastPushCode(), ResetCode::first()->code_hash);

        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'code' => $this->lastPushCode(), 'new_password' => 'mpya-kabisa', 'device_name' => 'Pixel'])
            ->assertOk()->assertJson(['recovery_code' => null])->assertJsonStructure(['token']);

        $this->app['auth']->forgetGuards();
        $this->getJson('/api/me', $auth)->assertUnauthorized();
        $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'kitabu-2026', 'device_name' => 'x'])->assertStatus(422);
        $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'mpya-kabisa', 'device_name' => 'x'])->assertOk();
    }

    public function test_a_password_reset_or_change_stops_reset_codes_going_to_old_phones(): void
    {
        // An attacker who knew the old password linked their phone; the owner then resets the password
        $r = $this->register();
        $this->postJson('/api/devices', ['push_token' => 'attacker-phone', 'platform' => 'android'], ['Authorization' => 'Bearer '.$r['token']])->assertOk();
        $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertOk();
        $reset = $this->postJson('/api/auth/reset', ['username' => 'isaya', 'code' => $this->lastPushCode(), 'new_password' => 'mpya-kabisa', 'device_name' => 'Owner'])->assertOk()->json();
        $this->assertSame(0, PushDevice::count());

        $this->travel(2)->minutes(); // past the resend wait
        $before = count($this->pushes);
        $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertOk();
        $this->assertCount($before, $this->pushes); // the old phone gets nothing

        // A change of password unlinks too; the phone that made it links itself again
        $this->app['auth']->forgetGuards();
        $auth = ['Authorization' => 'Bearer '.$reset['token']];
        $this->postJson('/api/devices', ['push_token' => 'owner-phone', 'platform' => 'android'], $auth)->assertOk();
        $this->postJson('/api/auth/password', ['current_password' => 'mpya-kabisa', 'new_password' => 'nyingine-tena'], $auth)->assertOk();
        $this->assertSame(0, PushDevice::count());
    }

    public function test_forgot_does_not_reveal_whether_an_account_exists(): void
    {
        $this->register();
        $a = $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertOk()->json();
        $b = $this->postJson('/api/auth/forgot', ['username' => 'nobody'])->assertOk()->json();
        $this->assertSame($a, $b);
        $this->assertCount(0, $this->pushes); // no phone signed in yet
    }

    public function test_reset_code_tries_expiry_and_resend_wait(): void
    {
        $r = $this->register();
        $this->postJson('/api/devices', ['push_token' => 't1', 'platform' => 'android'], ['Authorization' => 'Bearer '.$r['token']]);
        $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertOk();
        $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertStatus(429);

        $code = $this->lastPushCode();
        $bad = $code === '000000' ? '111111' : '000000';
        for ($i = 4; $i >= 1; $i--) {
            $this->postJson('/api/auth/reset', ['username' => 'isaya', 'code' => $bad, 'new_password' => 'mpya-kabisa', 'device_name' => 'x'])
                ->assertStatus(422)->assertJsonPath('errors.code.0', "That code isn't right. {$i} ".($i === 1 ? 'try' : 'tries').' left.');
        }
        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'code' => $bad, 'new_password' => 'mpya-kabisa', 'device_name' => 'x'])->assertStatus(422);
        // Out of tries: even the right code no longer works
        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'code' => $code, 'new_password' => 'mpya-kabisa', 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonValidationErrors('code');

        $this->travel(2)->minutes();
        $this->postJson('/api/auth/forgot', ['username' => 'isaya'])->assertOk();
        $this->travel(11)->minutes();
        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'code' => $this->lastPushCode(), 'new_password' => 'mpya-kabisa', 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonPath('errors.code.0', 'This code has expired. Ask for a new one, or use your recovery code.');
    }

    public function test_recovery_code_resets_once_and_issues_a_new_one(): void
    {
        $r = $this->register();
        $typed = strtolower(str_replace('-', ' ', $r['recovery_code']));
        $reset = $this->postJson('/api/auth/reset', ['username' => 'isaya', 'recovery_code' => $typed, 'new_password' => 'mpya-kabisa', 'device_name' => 'x'])
            ->assertOk()->json();
        $this->assertNotNull($reset['recovery_code']);
        $this->assertNotSame($r['recovery_code'], $reset['recovery_code']);

        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'recovery_code' => $r['recovery_code'], 'new_password' => 'tena-tena', 'device_name' => 'x'])
            ->assertStatus(422)->assertJsonValidationErrors('recovery_code');
        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'recovery_code' => $reset['recovery_code'], 'new_password' => 'tena-tena', 'device_name' => 'x'])
            ->assertOk();
    }

    public function test_change_password_and_new_recovery_code_need_the_current_password(): void
    {
        $r = $this->register();
        $other = $this->postJson('/api/auth/login', ['username' => 'isaya', 'password' => 'kitabu-2026', 'device_name' => 'Tablet'])->json('token');
        $auth = ['Authorization' => 'Bearer '.$r['token']];

        $this->postJson('/api/auth/password', ['current_password' => 'wrong-one', 'new_password' => 'mpya-kabisa'], $auth)
            ->assertStatus(422)->assertJsonValidationErrors('current_password');
        $this->postJson('/api/auth/password', ['current_password' => 'kitabu-2026', 'new_password' => 'mpya-kabisa'], $auth)->assertOk();
        $this->app['auth']->forgetGuards();
        $this->getJson('/api/me', $auth)->assertOk();                                   // this device stays in
        $this->app['auth']->forgetGuards();
        $this->getJson('/api/me', ['Authorization' => 'Bearer '.$other])->assertUnauthorized(); // the other is signed out

        $new = $this->postJson('/api/auth/recovery-code', ['current_password' => 'mpya-kabisa'], $auth)->assertOk()->json('recovery_code');
        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'recovery_code' => $r['recovery_code'], 'new_password' => 'tena-tena', 'device_name' => 'x'])
            ->assertStatus(422);
        $this->postJson('/api/auth/reset', ['username' => 'isaya', 'recovery_code' => $new, 'new_password' => 'tena-tena', 'device_name' => 'x'])->assertOk();
    }

    public function test_push_tokens_move_between_accounts_dead_ones_are_dropped_and_logout_unlinks(): void
    {
        $a = $this->register('isaya');
        $b = $this->register('wanjiru');
        $this->postJson('/api/devices', ['push_token' => 'shared-phone', 'platform' => 'android'], ['Authorization' => 'Bearer '.$a['token']])->assertOk();
        $this->app['auth']->forgetGuards();
        $this->postJson('/api/devices', ['push_token' => 'shared-phone', 'platform' => 'android'], ['Authorization' => 'Bearer '.$b['token']])->assertOk();
        $this->assertSame(1, PushDevice::count());
        $this->assertSame('wanjiru', User::find(PushDevice::first()->user_id)->username);

        $this->deadTokens = ['shared-phone'];
        $this->postJson('/api/auth/forgot', ['username' => 'wanjiru'])->assertOk();
        $this->assertSame(0, PushDevice::count());
        $this->assertNotNull(ResetCode::first()->consumed_at); // nothing was delivered, so the code is void

        $this->deadTokens = [];
        $this->app['auth']->forgetGuards();
        $this->postJson('/api/devices', ['push_token' => 'phone-2', 'platform' => 'android'], ['Authorization' => 'Bearer '.$a['token']]);
        $this->postJson('/api/auth/logout', ['push_token' => 'phone-2'], ['Authorization' => 'Bearer '.$a['token']])->assertOk();
        $this->assertSame(0, PushDevice::count());
    }

    public function test_delete_account_by_typing_the_username(): void
    {
        $r = $this->register();
        $auth = ['Authorization' => 'Bearer '.$r['token']];
        $this->postJson('/api/devices', ['push_token' => 't1', 'platform' => 'android'], $auth);
        $this->deleteJson('/api/me', ['confirm' => 'someone'], $auth)->assertStatus(422)->assertJsonValidationErrors('confirm');
        $this->deleteJson('/api/me', ['confirm' => 'Isaya'], $auth)->assertNoContent();
        $this->assertSame(0, User::count());
        $this->assertSame(0, PushDevice::count());
    }
}
