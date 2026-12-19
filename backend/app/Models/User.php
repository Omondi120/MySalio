<?php

namespace App\Models;

use Database\Factories\UserFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Attributes\Hidden;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Laravel\Sanctum\HasApiTokens;

/**
 * A MySalio account: a username and password (with a recovery code), or, for older accounts, a verified phone number.
 */
#[Fillable(['phone', 'phone_verified_at', 'username', 'password'])]
#[Hidden(['password', 'recovery_code_hash'])]
class User extends Authenticatable
{
    /** @use HasFactory<UserFactory> */
    use HasApiTokens, HasFactory;

    protected function casts(): array
    {
        return [
            'phone_verified_at' => 'datetime',
            'password_changed_at' => 'datetime',
            'terms_accepted_at' => 'datetime',
            'password' => 'hashed',
            'sync_version' => 'integer',
        ];
    }

    public function pushDevices(): HasMany
    {
        return $this->hasMany(PushDevice::class);
    }
}
