<?php

namespace App\Support;

final class Phone
{
    /**
     * A Kenyan mobile number in E.164 form (+2547XXXXXXXX or +2541XXXXXXXX), or null if it isn't one.
     * Accepts the ways people type them: 0712 345 678, 712345678, 254712345678, +254 712-345-678.
     */
    public static function normalize(?string $raw): ?string
    {
        $digits = preg_replace('/[\s\-().]/', '', (string) $raw);

        return preg_match('/^(?:\+?254|0)?([17]\d{8})$/', $digits, $m) ? '+254'.$m[1] : null;
    }
}
