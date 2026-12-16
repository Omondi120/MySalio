<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/** A phone that receives this account's reset codes as notifications. */
#[Fillable(['user_id', 'token', 'platform'])]
class PushDevice extends Model {}
