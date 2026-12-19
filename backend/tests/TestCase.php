<?php

namespace Tests;

use App\Models\User;
use App\Sms\SmsSender;
use App\Support\Phone;
use Illuminate\Foundation\Testing\TestCase as BaseTestCase;

abstract class TestCase extends BaseTestCase
{
    /** SMS messages "sent" during the test: [[phone, message], ...] */
    protected array $sms = [];

    protected function setUp(): void
    {
        parent::setUp();
        $test = $this;
        $this->app->instance(SmsSender::class, new class($test) implements SmsSender
        {
            public function __construct(private TestCase $test) {}

            public function send(string $phone, string $message): void
            {
                $this->test->recordSms($phone, $message);
            }
        });
    }

    public function recordSms(string $phone, string $message): void
    {
        $this->sms[] = [$phone, $message];
    }

    protected function lastCode(): string
    {
        preg_match('/\b(\d{6})\b/', end($this->sms)[1], $m);

        return $m[1];
    }

    /** Signs in to the account with this number (made if needed) through the real two-step flow; returns the bearer token. */
    protected function signIn(string $phone = '0712345678', string $device = 'Test phone'): string
    {
        $this->account($phone);
        $this->postJson('/api/auth/request-code', ['phone' => $phone])->assertOk();

        return $this->postJson('/api/auth/verify', ['phone' => $phone, 'code' => $this->lastCode(), 'device_name' => $device])
            ->assertOk()->json('token');
    }

    /** An account that already has this number, as made before sign-up moved to usernames. */
    protected function account(string $phone = '0712345678'): User
    {
        return User::firstOrCreate(['phone' => Phone::normalize($phone)]);
    }

    protected function asUser(string $token): static
    {
        $this->app['auth']->forgetGuards(); // each request authenticates afresh, like separate phones

        return $this->withToken($token);
    }

    protected function user(string $phone = '+254712345678'): User
    {
        return User::where('phone', $phone)->firstOrFail();
    }
}
