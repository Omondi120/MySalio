<?php

use App\Http\Controllers\AccountController;
use App\Http\Controllers\AuthController;
use App\Http\Controllers\SyncController;
use Illuminate\Support\Facades\Route;

// Sign-in (no account needed)
Route::middleware('throttle:otp')->group(function () {
    Route::post('/auth/request-code', [AuthController::class, 'requestCode']);
    Route::post('/auth/verify', [AuthController::class, 'verifyCode']);
});

// Signed in with a token: Authorization: Bearer <token>
Route::middleware(['auth:sanctum', 'throttle:api'])->group(function () {
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::get('/me', [AccountController::class, 'show']);
    Route::get('/me/export', [AccountController::class, 'export']);
    Route::delete('/me', [AccountController::class, 'destroy']);
    Route::post('/sync', SyncController::class);
});
