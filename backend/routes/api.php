<?php

use App\Http\Controllers\AccountController;
use App\Http\Controllers\AuthController;
use App\Http\Controllers\PasswordController;
use App\Http\Controllers\SyncController;
use Illuminate\Support\Facades\Route;

// Sign-in (no account needed)
Route::middleware('throttle:otp')->group(function () {
    Route::post('/auth/request-code', [AuthController::class, 'requestCode']);
    Route::post('/auth/verify', [AuthController::class, 'verifyCode']);
});
// Username and password (docs/auth-password.md); per-account limits are in PasswordController
Route::middleware('throttle:auth')->group(function () {
    Route::post('/auth/register', [PasswordController::class, 'register']);
    Route::post('/auth/login', [PasswordController::class, 'login']);
    Route::post('/auth/forgot', [PasswordController::class, 'forgot']);
    Route::post('/auth/reset', [PasswordController::class, 'reset']);
});

// Signed in with a token: Authorization: Bearer <token>
Route::middleware(['auth:sanctum', 'throttle:api'])->group(function () {
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::post('/auth/password', [PasswordController::class, 'change']);
    Route::post('/auth/recovery-code', [PasswordController::class, 'newRecovery']);
    Route::post('/devices', [PasswordController::class, 'registerDevice']);
    Route::get('/me', [AccountController::class, 'show']);
    Route::get('/me/export', [AccountController::class, 'export']);
    Route::delete('/me', [AccountController::class, 'destroy']);
    Route::post('/sync', SyncController::class);
});
