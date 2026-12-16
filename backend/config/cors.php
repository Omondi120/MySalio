<?php

/*
| Cross-origin requests (the web app on another origin calling the API). The API uses bearer tokens, not cookies,
| so credentials are never allowed. Set CORS_ALLOWED_ORIGINS to the web app's origin(s), comma-separated, e.g.
| https://app.example.com. The default allows only the local Vite dev server.
*/

$origins = env('CORS_ALLOWED_ORIGINS', 'http://localhost:5180,http://127.0.0.1:5180');

return [

    'paths' => ['api/*'],

    'allowed_methods' => ['GET', 'POST', 'DELETE', 'OPTIONS'],

    'allowed_origins' => array_values(array_filter(array_map('trim', explode(',', (string) $origins)))),

    'allowed_origins_patterns' => [],

    'allowed_headers' => ['Accept', 'Authorization', 'Content-Type', 'X-Requested-With'],

    'exposed_headers' => ['Retry-After'],

    'max_age' => 3600,

    'supports_credentials' => false,

];
