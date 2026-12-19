<?php

namespace App\Http\Controllers;

use App\Models\PushDevice;
use App\Models\ResetCode;
use App\Models\User;
use App\Push\InvalidPushToken;
use App\Push\PushSender;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Validation\ValidationException;
use Throwable;

/**
 * Sign-in with a username and password. A forgotten password is reset with a 6-digit code sent as a notification
 * to the phones signed in to the account, or with the recovery code shown when the account was made.
 * The contract is in docs/auth-password.md.
 */
class PasswordController extends Controller
{
    public const CODE_TTL_MINUTES = 10;
    public const MAX_CODE_TRIES = 5;
    public const MAX_LOGIN_FAILURES = 10;      // per username, per 15 minutes
    public const MAX_RESET_FAILURES = 15;      // wrong reset or recovery codes per username, per day
    public const MAX_DEVICES = 10;
    /** No 0/O, 1/I/L: easy to copy by hand. 32 letters × 16 = 80 bits. */
    private const RECOVERY_ALPHABET = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';

    public function register(Request $request): JsonResponse
    {
        $data = $request->validate([
            'username' => ['required', 'string', 'regex:/^[A-Za-z0-9._]{3,30}$/'],
            'password' => ['required', 'string', 'min:8', 'max:128'],
            'device_name' => ['required', 'string', 'max:60'],
            'terms_version' => ['required', 'date_format:Y-m-d'], // the privacy policy and terms the person accepted
        ], [
            'username.regex' => 'Use 3 to 30 letters, numbers, dots or underscores.',
            'terms_version.required' => 'Accept the terms and privacy policy to create an account. If you don\'t see them, update MySalio.',
        ]);
        $username = strtolower($data['username']);
        if (User::where('username', $username)->exists()) {
            throw ValidationException::withMessages(['username' => 'That username is taken. Try another.']);
        }

        $recovery = self::newRecoveryCode();
        try {
            $user = DB::transaction(function () use ($username, $data, $recovery) {
                $user = new User(['username' => $username, 'password' => $data['password']]);
                $user->forceFill(['recovery_code_hash' => Hash::make(self::normalizeRecovery($recovery)), 'password_changed_at' => now(),
                    'terms_version' => $data['terms_version'], 'terms_accepted_at' => now()])->save();

                return $user;
            });
        } catch (UniqueConstraintViolationException) {
            // Two sign-ups for the same name at once: the second gets the same answer as if it had come later
            throw ValidationException::withMessages(['username' => 'That username is taken. Try another.']);
        }

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
            'recovery_code' => $recovery,
            'user' => AccountController::profile($user),
        ], 201);
    }

    public function login(Request $request): JsonResponse
    {
        $data = $request->validate([
            'username' => ['required', 'string', 'max:30'],
            'password' => ['required', 'string', 'max:128'],
            'device_name' => ['required', 'string', 'max:60'],
        ]);
        $username = strtolower(trim($data['username']));
        $key = 'login:'.$username;
        if (RateLimiter::tooManyAttempts($key, self::MAX_LOGIN_FAILURES)) {
            return $this->tooMany('Too many wrong passwords. Try again later, or reset your password.', RateLimiter::availableIn($key));
        }

        $user = User::where('username', $username)->first();
        // Check a hash even when there's no such account, so the answer takes the same time either way
        $ok = Hash::check($data['password'], $user?->password ?? '$2y$12$'.str_repeat('a', 53));
        if (! $user || ! $user->password || ! $ok) {
            RateLimiter::hit($key, 900);
            throw ValidationException::withMessages(['password' => 'Wrong username or password.']);
        }
        RateLimiter::clear($key);

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
            'user' => AccountController::profile($user),
        ]);
    }

    /** Sends a reset code to the account's phones. Answers the same whether or not the account exists. */
    public function forgot(Request $request, PushSender $push): JsonResponse
    {
        $data = $request->validate(['username' => ['required', 'string', 'max:30']]);
        $username = strtolower(trim($data['username']));
        foreach ([['minute', 1, 60], ['hour', 5, 3600], ['day', 10, 86400]] as [$name, $max, $decay]) {
            $key = "forgot-{$name}:{$username}";
            if (RateLimiter::tooManyAttempts($key, $max)) {
                return $this->tooMany($name === 'minute' ? 'Wait a moment before asking for another code.' : 'Too many reset codes for this account. Try again later, or use your recovery code.', RateLimiter::availableIn($key));
            }
        }
        foreach ([['minute', 60], ['hour', 3600], ['day', 86400]] as [$name, $decay]) {
            RateLimiter::hit("forgot-{$name}:{$username}", $decay);
        }

        $user = User::where('username', $username)->first();
        if ($user) {
            $this->sendResetCode($user, $push);
        }

        return response()->json([
            'sent' => true,
            'message' => 'If this account has a phone signed in, a reset code is on its way to it as a notification. '
                .'No phone, or nothing arrived? Use your recovery code.',
        ]);
    }

    public function reset(Request $request): JsonResponse
    {
        $data = $request->validate([
            'username' => ['required', 'string', 'max:30'],
            'code' => ['nullable', 'string', 'regex:/^\d{6}$/', 'required_without:recovery_code'],
            'recovery_code' => ['nullable', 'string', 'max:40', 'required_without:code'],
            'new_password' => ['required', 'string', 'min:8', 'max:128'],
            'device_name' => ['required', 'string', 'max:60'],
        ]);
        $username = strtolower(trim($data['username']));
        $failKey = 'reset-fail:'.$username;
        if (RateLimiter::tooManyAttempts($failKey, self::MAX_RESET_FAILURES)) {
            return $this->tooMany('Too many wrong codes for this account. Try again tomorrow.', RateLimiter::availableIn($failKey));
        }
        $user = User::where('username', $username)->first();
        $usingRecovery = empty($data['code']);
        $field = $usingRecovery ? 'recovery_code' : 'code';
        $wrong = function (string $message) use ($failKey, $field) {
            RateLimiter::hit($failKey, 86400);

            return ValidationException::withMessages([$field => $message]);
        };

        if ($usingRecovery) {
            $ok = Hash::check(self::normalizeRecovery($data['recovery_code']), $user?->recovery_code_hash ?? '$2y$12$'.str_repeat('a', 53));
            if (! $user || ! $user->recovery_code_hash || ! $ok) {
                throw $wrong("That recovery code isn't right.");
            }
        } else {
            $this->useResetCode($user, $data['code'], $wrong);
        }

        $newRecovery = $usingRecovery ? self::newRecoveryCode() : null;
        DB::transaction(function () use ($user, $data, $newRecovery) {
            $user->password = $data['new_password'];
            $user->password_changed_at = now();
            if ($newRecovery) {
                $user->recovery_code_hash = Hash::make(self::normalizeRecovery($newRecovery));
            }
            $user->save();
            // Whoever had the old password is signed out everywhere, and no phone gets reset codes until it signs in
            // again (an attacker's phone registered with the old password would otherwise get the next code)
            $user->tokens()->delete();
            $user->pushDevices()->delete();
            ResetCode::where('user_id', $user->id)->whereNull('consumed_at')->update(['consumed_at' => now()]);
        });
        RateLimiter::clear($failKey);
        RateLimiter::clear('login:'.$username);

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
            'recovery_code' => $newRecovery,
            'user' => AccountController::profile($user),
        ]);
    }

    public function change(Request $request): JsonResponse
    {
        $data = $request->validate([
            'current_password' => ['required', 'string', 'max:128'],
            'new_password' => ['required', 'string', 'min:8', 'max:128'],
        ]);
        $user = $request->user();
        $this->checkCurrent($user, $data['current_password']);

        DB::transaction(function () use ($user, $data, $request) {
            $user->password = $data['new_password'];
            $user->password_changed_at = now();
            $user->save();
            // Other devices sign in again with the new password; this one stays signed in
            $user->tokens()->whereKeyNot($request->user()->currentAccessToken()->id)->delete();
            // Phones that are signed out no longer get reset codes; this phone registers itself again straight after
            $user->pushDevices()->delete();
        });

        return response()->json(['changed' => true]);
    }

    public function newRecovery(Request $request): JsonResponse
    {
        $data = $request->validate(['current_password' => ['required', 'string', 'max:128']]);
        $user = $request->user();
        $this->checkCurrent($user, $data['current_password']);
        $code = self::newRecoveryCode();
        $user->forceFill(['recovery_code_hash' => Hash::make(self::normalizeRecovery($code))])->save();

        return response()->json(['recovery_code' => $code]);
    }

    /** Links this phone to the account so reset codes can reach it. */
    public function registerDevice(Request $request): JsonResponse
    {
        $data = $request->validate([
            'push_token' => ['required', 'string', 'max:512'],
            'platform' => ['required', 'in:android,web'],
        ]);
        $user = $request->user();
        // A push token belongs to one account at a time (the phone's newest sign-in)
        PushDevice::updateOrCreate(['token' => $data['push_token']], ['user_id' => $user->id, 'platform' => $data['platform']]);
        $keep = $user->pushDevices()->latest('updated_at')->limit(self::MAX_DEVICES)->pluck('id');
        $user->pushDevices()->whereNotIn('id', $keep)->delete();

        return response()->json(['registered' => true]);
    }

    public static function newRecoveryCode(): string
    {
        $chars = '';
        for ($i = 0; $i < 16; $i++) {
            $chars .= self::RECOVERY_ALPHABET[random_int(0, strlen(self::RECOVERY_ALPHABET) - 1)];
        }

        return implode('-', str_split($chars, 4));
    }

    /** Dashes, spaces and case don't matter when the code is typed back. */
    public static function normalizeRecovery(string $code): string
    {
        return strtoupper(preg_replace('/[^A-Za-z0-9]/', '', $code));
    }

    private function sendResetCode(User $user, PushSender $push): void
    {
        $devices = $user->pushDevices()->get();
        if ($devices->isEmpty()) {
            return;
        }
        $code = str_pad((string) random_int(0, 999999), 6, '0', STR_PAD_LEFT);
        $reset = DB::transaction(function () use ($user, $code) {
            ResetCode::where('user_id', $user->id)->whereNull('consumed_at')->update(['consumed_at' => now()]);

            return ResetCode::create([
                'user_id' => $user->id,
                'code_hash' => ResetCode::hashFor($user->id, $code),
                'expires_at' => now()->addMinutes(self::CODE_TTL_MINUTES),
            ]);
        });

        $sent = 0;
        foreach ($devices as $device) {
            try {
                $push->send($device->token, 'MySalio reset code',
                    "Your code is {$code}. It expires in ".self::CODE_TTL_MINUTES." minutes. Didn't ask for it? Ignore this.");
                $sent++;
            } catch (InvalidPushToken) {
                $device->delete();
            } catch (Throwable $e) {
                report($e);
            }
        }
        if ($sent === 0) {
            $reset->forceFill(['consumed_at' => now()])->save();
        }
    }

    private function useResetCode(?User $user, string $code, callable $wrong): void
    {
        $expired = fn () => $wrong('This code has expired. Ask for a new one, or use your recovery code.');
        $reset = $user ? ResetCode::where('user_id', $user->id)->whereNull('consumed_at')->latest('id')->first() : null;
        if (! $reset || $reset->expires_at->isPast() || $reset->attempts >= self::MAX_CODE_TRIES) {
            throw $expired();
        }
        // Claim a try before comparing, in one UPDATE, so parallel guesses share the same few tries
        $claimed = ResetCode::whereKey($reset->id)->whereNull('consumed_at')->where('attempts', '<', self::MAX_CODE_TRIES)->increment('attempts');
        if (! $claimed) {
            throw $expired();
        }
        if (! hash_equals($reset->code_hash, ResetCode::hashFor($user->id, $code))) {
            $left = self::MAX_CODE_TRIES - (int) ResetCode::whereKey($reset->id)->value('attempts');
            throw $wrong($left > 0 ? "That code isn't right. {$left} ".($left === 1 ? 'try' : 'tries').' left.' : "That code isn't right. Ask for a new one.");
        }
        if (! ResetCode::whereKey($reset->id)->whereNull('consumed_at')->update(['consumed_at' => now()])) {
            throw $expired();
        }
    }

    private function checkCurrent(User $user, string $password): void
    {
        $key = 'current-password:'.$user->id;
        if (RateLimiter::tooManyAttempts($key, self::MAX_LOGIN_FAILURES)) {
            throw ValidationException::withMessages(['current_password' => 'Too many wrong passwords. Try again in a few minutes.']);
        }
        if (! $user->password || ! Hash::check($password, $user->password)) {
            RateLimiter::hit($key, 900);
            throw ValidationException::withMessages(['current_password' => "That isn't your current password."]);
        }
        RateLimiter::clear($key);
    }

    private function tooMany(string $message, int $retryAfter): JsonResponse
    {
        $retryAfter = max(1, $retryAfter);

        return response()->json(['message' => $message, 'retry_after' => $retryAfter], 429, ['Retry-After' => $retryAfter]);
    }
}
