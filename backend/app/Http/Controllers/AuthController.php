<?php

namespace App\Http\Controllers;

use App\Models\OtpCode;
use App\Models\User;
use App\Sms\SmsSender;
use App\Support\Phone;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;

/**
 * Sign-in with a phone number and a one-time SMS code. The same two steps create an account the first time.
 */
class AuthController extends Controller
{
    public const CODE_TTL_MINUTES = 10;
    public const RESEND_SECONDS = 60;
    public const MAX_CODES_PER_HOUR = 5;
    public const MAX_ATTEMPTS = 5;

    /** Step 1: send a 6-digit code to the phone. */
    public function requestCode(Request $request, SmsSender $sms): JsonResponse
    {
        $phone = $this->phone($request);

        $last = OtpCode::where('phone', $phone)->latest('id')->first();
        if ($last && $last->created_at->gt(now()->subSeconds(self::RESEND_SECONDS))) {
            $wait = self::RESEND_SECONDS - (int) $last->created_at->diffInSeconds(now());

            return $this->tooMany('Wait a moment before asking for another code.', max(1, $wait));
        }
        if (OtpCode::where('phone', $phone)->where('created_at', '>', now()->subHour())->count() >= self::MAX_CODES_PER_HOUR) {
            return $this->tooMany('Too many codes for this number. Try again in an hour.', 3600);
        }

        $code = str_pad((string) random_int(0, 999999), 6, '0', STR_PAD_LEFT);
        $otp = OtpCode::create([
            'phone' => $phone,
            'code_hash' => OtpCode::hashFor($phone, $code),
            'expires_at' => now()->addMinutes(self::CODE_TTL_MINUTES),
        ]);
        // Only the newest code works
        OtpCode::where('phone', $phone)->whereNull('consumed_at')->where('id', '<', $otp->id)->update(['consumed_at' => now()]);

        $sms->send($phone, "Your MySalio code is {$code}. It expires in ".self::CODE_TTL_MINUTES." minutes. Don't share it with anyone.");

        return response()->json([
            'sent' => true,
            'phone' => $phone,
            'retry_after' => self::RESEND_SECONDS,
            'expires_in' => self::CODE_TTL_MINUTES * 60,
        ]);
    }

    /** Step 2: check the code and hand back an API token for this device. */
    public function verifyCode(Request $request): JsonResponse
    {
        $phone = $this->phone($request);
        $data = $request->validate([
            'code' => ['required', 'string', 'regex:/^\d{6}$/'],
            'device_name' => ['required', 'string', 'max:60'],
        ]);

        $otp = OtpCode::where('phone', $phone)->whereNull('consumed_at')->latest('id')->first();
        if (! $otp || $otp->expires_at->isPast() || $otp->attempts >= self::MAX_ATTEMPTS) {
            throw ValidationException::withMessages(['code' => 'This code has expired. Ask for a new one.']);
        }
        if (! hash_equals($otp->code_hash, OtpCode::hashFor($phone, $data['code']))) {
            $otp->increment('attempts');
            $left = self::MAX_ATTEMPTS - $otp->attempts;
            throw ValidationException::withMessages(['code' => $left > 0
                ? "That code isn't right. {$left} ".($left === 1 ? 'try' : 'tries').' left.'
                : 'That code isn\'t right. Ask for a new one.']);
        }
        $otp->update(['consumed_at' => now()]);

        $user = User::firstOrCreate(['phone' => $phone]);
        $user->forceFill(['phone_verified_at' => now()])->save();

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
            'new_account' => $user->wasRecentlyCreated,
            'user' => AccountController::profile($user),
        ]);
    }

    /** Signs this device out (its token stops working). */
    public function logout(Request $request): JsonResponse
    {
        $request->user()->currentAccessToken()->delete();

        return response()->json(['signed_out' => true]);
    }

    private function phone(Request $request): string
    {
        $request->validate(['phone' => ['required', 'string', 'max:20']]);
        $phone = Phone::normalize($request->input('phone'));
        if (! $phone) {
            throw ValidationException::withMessages(['phone' => 'Enter a Kenyan mobile number, like 0712 345 678.']);
        }

        return $phone;
    }

    private function tooMany(string $message, int $retryAfter): JsonResponse
    {
        return response()->json(['message' => $message, 'retry_after' => $retryAfter], 429, ['Retry-After' => $retryAfter]);
    }
}
