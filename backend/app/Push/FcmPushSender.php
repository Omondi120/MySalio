<?php

namespace App\Push;

use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use RuntimeException;

/**
 * Sends notifications through Firebase Cloud Messaging (HTTP v1 API), signed in with a Firebase service account.
 * The service account's JSON key file stays outside the project (FCM_CREDENTIALS = its path).
 */
class FcmPushSender implements PushSender
{
    private const SCOPE = 'https://www.googleapis.com/auth/firebase.messaging';

    public function __construct(private readonly string $credentialsPath) {}

    public function send(string $token, string $title, string $body): void
    {
        $creds = $this->credentials();
        $response = Http::withToken($this->accessToken($creds))->timeout(10)
            ->post("https://fcm.googleapis.com/v1/projects/{$creds['project_id']}/messages:send", [
                'message' => [
                    'token' => $token,
                    'notification' => ['title' => $title, 'body' => $body],
                    'android' => ['priority' => 'high', 'notification' => ['channel_id' => 'reset_codes']],
                ],
            ]);
        if ($response->successful()) {
            return;
        }
        $status = (string) $response->json('error.status');
        $detail = json_encode($response->json('error.details')) ?: '';
        if ($response->status() === 404 || $status === 'NOT_FOUND' || str_contains($detail, 'UNREGISTERED')
            || ($status === 'INVALID_ARGUMENT' && str_contains((string) $response->json('error.message'), 'token'))) {
            throw new InvalidPushToken('Push token no longer valid');
        }
        throw new RuntimeException("FCM send failed with HTTP {$response->status()} {$status}");
    }

    /** @return array{client_email: string, private_key: string, project_id: string, token_uri: string} */
    private function credentials(): array
    {
        $json = is_readable($this->credentialsPath) ? json_decode((string) file_get_contents($this->credentialsPath), true) : null;
        if (! is_array($json) || empty($json['client_email']) || empty($json['private_key']) || empty($json['project_id'])) {
            throw new RuntimeException('FCM_CREDENTIALS must point to a Firebase service account JSON key file.');
        }
        $json['token_uri'] ??= 'https://oauth2.googleapis.com/token';

        return $json;
    }

    /** A Google OAuth access token from a signed JWT (RS256), kept for 50 minutes. */
    private function accessToken(array $creds): string
    {
        return Cache::remember('fcm-access-token:'.md5($creds['client_email']), 3000, function () use ($creds) {
            $now = time();
            $b64 = fn (string $s) => rtrim(strtr(base64_encode($s), '+/', '-_'), '=');
            $unsigned = $b64(json_encode(['alg' => 'RS256', 'typ' => 'JWT'])).'.'.$b64(json_encode([
                'iss' => $creds['client_email'], 'scope' => self::SCOPE, 'aud' => $creds['token_uri'],
                'iat' => $now, 'exp' => $now + 3600,
            ]));
            if (! openssl_sign($unsigned, $signature, $creds['private_key'], OPENSSL_ALGO_SHA256)) {
                throw new RuntimeException('Could not sign the FCM sign-in request (check the service account key).');
            }
            $response = Http::asForm()->timeout(10)->post($creds['token_uri'], [
                'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
                'assertion' => $unsigned.'.'.$b64($signature),
            ]);
            if (! $response->successful() || ! $response->json('access_token')) {
                throw new RuntimeException("FCM sign-in failed with HTTP {$response->status()}");
            }

            return (string) $response->json('access_token');
        });
    }
}
