<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/** A 6-digit password reset code sent to the account's phones. Only a keyed hash is stored. */
#[Fillable(['user_id', 'code_hash', 'expires_at'])]
class ResetCode extends Model
{
    protected function casts(): array
    {
        return ['expires_at' => 'datetime', 'consumed_at' => 'datetime', 'attempts' => 'integer'];
    }

    public static function hashFor(int $userId, string $code): string
    {
        return hash_hmac('sha256', $userId.'|'.$code, (string) config('app.key'));
    }
}
