<?php

namespace App\Sms;

use Illuminate\Support\Facades\Http;
use RuntimeException;

/**
 * Sends SMS through Africa's Talking (https://africastalking.com). Set SMS_DRIVER=africastalking and the
 * AFRICASTALKING_* values in .env. Use the username "sandbox" with a sandbox API key to test without real messages.
 */
class AfricasTalkingSmsSender implements SmsSender
{
    public function __construct(
        private readonly string $username,
        private readonly string $apiKey,
        private readonly ?string $from = null,
    ) {}

    public function send(string $phone, string $message): void
    {
        $url = $this->username === 'sandbox'
            ? 'https://api.sandbox.africastalking.com/version1/messaging'
            : 'https://api.africastalking.com/version1/messaging';

        $response = Http::asForm()
            ->withHeaders(['apiKey' => $this->apiKey, 'Accept' => 'application/json'])
            ->timeout(10)
            ->post($url, array_filter([
                'username' => $this->username,
                'to' => $phone,
                'message' => $message,
                'from' => $this->from,
            ]));

        $recipient = $response->json('SMSMessageData.Recipients.0');
        if ($response->failed() || ! $recipient || ! in_array($recipient['statusCode'] ?? null, [100, 101, 102], true)) {
            throw new RuntimeException('SMS not sent: '.($recipient['status'] ?? $response->status()));
        }
    }
}
