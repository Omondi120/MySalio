<?php

namespace App\Push;

interface PushSender
{
    /**
     * Shows a notification on one phone. Throws InvalidPushToken when the phone no longer accepts notifications
     * (app removed, token replaced), and any other exception when it could not be sent just now.
     */
    public function send(string $token, string $title, string $body): void;
}
