<?php

namespace Tests\Feature;

use Tests\TestCase;

class HttpSecurityTest extends TestCase
{
    public function test_hsts_is_sent_only_in_production(): void
    {
        $this->getJson('/api/me')->assertUnauthorized()->assertHeaderMissing('Strict-Transport-Security');

        $this->app['env'] = 'production';
        $this->getJson('/api/me')->assertUnauthorized()->assertHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
    }

    public function test_cors_allows_only_the_configured_web_origins_without_credentials(): void
    {
        $preflight = fn (string $origin) => $this->call('OPTIONS', '/api/sync', server: [
            'HTTP_ORIGIN' => $origin,
            'HTTP_ACCESS_CONTROL_REQUEST_METHOD' => 'POST',
            'HTTP_ACCESS_CONTROL_REQUEST_HEADERS' => 'authorization,content-type',
        ]);

        $preflight('http://localhost:5180')
            ->assertHeader('Access-Control-Allow-Origin', 'http://localhost:5180')
            ->assertHeaderMissing('Access-Control-Allow-Credentials');
        $this->assertNotSame('http://evil.example', $preflight('http://evil.example')->headers->get('Access-Control-Allow-Origin'));
    }
}
