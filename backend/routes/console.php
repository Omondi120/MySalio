<?php

use App\Models\OtpCode;
use App\Models\ResetCode;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schedule;

// Sign-in codes are only needed for minutes: keep a day for the rate limits, then delete them
Schedule::call(fn () => OtpCode::where('created_at', '<', now()->subDay())->delete())->daily()->name('prune-otp-codes');

// The same for password reset codes, and sign-ins that have expired (the privacy policy says how long each is kept)
Schedule::call(fn () => ResetCode::where('created_at', '<', now()->subDay())->delete())->daily()->name('prune-reset-codes');
Schedule::command('sanctum:prune-expired --hours=24')->daily();

// Used-up counters of wrong passwords and code requests: some have a username in their name, and the database cache keeps
// expired rows until someone asks for them again
Schedule::call(fn () => DB::table('cache')->where('expiration', '<', now()->timestamp)->delete())->daily()->name('prune-expired-cache');
