<?php

use App\Models\OtpCode;
use Illuminate\Support\Facades\Schedule;

// Sign-in codes are only needed for minutes: keep a day for the rate limits, then delete them
Schedule::call(fn () => OtpCode::where('created_at', '<', now()->subDay())->delete())->daily()->name('prune-otp-codes');
