<?php

namespace App\Providers;

use App\Sms\AfricasTalkingSmsSender;
use App\Sms\LogSmsSender;
use App\Sms\SmsSender;
use Illuminate\Cache\RateLimiting\Limit;
use Illuminate\Http\Middleware\TrustProxies;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\Facades\URL;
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
                'log' => $app->environment('local', 'testing')
                    ? new LogSmsSender
                    : throw new RuntimeException("SMS_DRIVER=log writes sign-in codes to the log, so it only runs when APP_ENV is local or testing (it is '{$app->environment()}'). Use africastalking."),
                default => throw new RuntimeException("Unknown SMS_DRIVER '{$driver}'."),
            };
        });
    }

    public function boot(): void
    {
        // Behind a load balancer or reverse proxy, trust its X-Forwarded-* headers only from the listed addresses
        $proxies = trim((string) config('app.trusted_proxies'));
        if ($proxies !== '') {
            TrustProxies::at($proxies === '*' ? '*' : array_map('trim', explode(',', $proxies)));
        }
        if ($this->app->isProduction()) {
            URL::forceScheme('https');
        }

        // Sign-in: per network address, on top of the per-phone limits in AuthController
        RateLimiter::for('otp', fn (Request $request) => Limit::perMinute(10)->by($request->ip()));
        // Signed-in calls: per person
        RateLimiter::for('api', fn (Request $request) => Limit::perMinute(120)->by($request->user()?->id ?: $request->ip()));
    }
}
