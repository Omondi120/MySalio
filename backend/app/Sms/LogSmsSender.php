<?php

namespace App\Sms;

use Illuminate\Support\Facades\Log;

/**
 * For local development only: writes the message to the log (storage/logs/laravel.log) instead of sending it.
 * Refused in production (see AppServiceProvider).
 */
class LogSmsSender implements SmsSender
{
    public function send(string $phone, string $message): void
    {
        Log::info("SMS to {$phone}: {$message}");
    }
}
