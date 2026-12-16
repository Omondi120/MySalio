<?php

namespace App\Models;

use Database\Factories\UserFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Laravel\Sanctum\HasApiTokens;

/**
 * A MySalio account. Identified by a verified phone number; there is no password.
 */
#[Fillable(['phone', 'phone_verified_at'])]
class User extends Authenticatable
{
    /** @use HasFactory<UserFactory> */
    use HasApiTokens, HasFactory;

    protected function casts(): array
    {
        return [
            'phone_verified_at' => 'datetime',
            'sync_version' => 'integer',
        ];
    }
}
