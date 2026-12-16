<?php

namespace App\Providers;

use App\Sms\AfricasTalkingSmsSender;
use App\Sms\LogSmsSender;
use App\Sms\SmsSender;
use Illuminate\Cache\RateLimiting\Limit;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\ServiceProvider;
use RuntimeException;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        $this->app->singleton(SmsSender::class, function ($app) {
            $driver = config('services.sms.driver');

            return match ($driver) {
                'africastalking' => new AfricasTalkingSmsSender(
                    (string) config('services.africastalking.username'),
                    (string) config('services.africastalking.api_key'),
                    config('services.africastalking.from') ?: null,
                ),
                'log' => $app->isProduction()
                    ? throw new RuntimeException('SMS_DRIVER=log would write sign-in codes to the log. Use africastalking in production.')
                    : new LogSmsSender,
                default => throw new RuntimeException("Unknown SMS_DRIVER '{$driver}'."),
            };
        });
    }

    public function boot(): void
    {
        // Sign-in: per network address, on top of the per-phone limits in AuthController
        RateLimiter::for('otp', fn (Request $request) => Limit::perMinute(10)->by($request->ip()));
        // Signed-in calls: per person
        RateLimiter::for('api', fn (Request $request) => Limit::perMinute(120)->by($request->user()?->id ?: $request->ip()));
    }
}
