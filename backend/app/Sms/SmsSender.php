<?php

namespace App\Sms;

interface SmsSender
{
    /** Sends one SMS. $phone is E.164 (+2547...). Throws if it could not be sent. */
    public function send(string $phone, string $message): void;
}
