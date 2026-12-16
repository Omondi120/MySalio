<?php

namespace App\Push;

use Illuminate\Support\Facades\Log;

/**
 * For local development only: writes the notification to the log instead of sending it.
 * Refused outside local and testing (see AppServiceProvider).
 */
class LogPushSender implements PushSender
{
    public function send(string $token, string $title, string $body): void
    {
        Log::info('Push to '.substr($token, 0, 8)."…: {$title}: {$body}");
    }
}
