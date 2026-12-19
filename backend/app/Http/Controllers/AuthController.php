<?php

namespace App\Http\Controllers;

use App\Models\OtpCode;
use App\Models\User;
use App\Sms\SmsSender;
use App\Support\Phone;
use Illuminate\Http\JsonResponse;
use Illuminate\Database\Eloquent\Collection;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;
use Throwable;

/**
 * Sign-in with a phone number and a one-time SMS code, for accounts that already have a phone number. It never creates
 * one: new accounts need the terms accepted, so they're made with a username (PasswordController::register).
 */
class AuthController extends Controller
{
    public const CODE_TTL_MINUTES = 10;
    public const RESEND_SECONDS = 60;
    public const MAX_CODES_PER_HOUR = 5;
    public const MAX_ATTEMPTS = 5;
    /** Codes one phone can be sent in any 24 hours (SMS cost and abuse cap). */
    public const MAX_CODES_PER_DAY = 10;
    /** Wrong codes one phone can enter in any 24 hours before sign-in is refused for that number until they age out. */
    public const MAX_FAILURES_PER_DAY = 15;

    /** Step 1: send a 6-digit code to the phone. */
    public function requestCode(Request $request, SmsSender $sms): JsonResponse
    {
        $phone = $this->phone($request);

        // One request per phone at a time, so parallel requests can't all pass the limits below and each send an SMS
        $lock = Cache::lock('otp-request:'.$phone, 30);
        if (! $lock->get()) {
            return $this->tooMany('Wait a moment before asking for another code.', self::RESEND_SECONDS);
        }

        try {
            $codes = $this->codesToday($phone);
            if ($refused = $this->lockedOut($codes)) {
                return $refused;
            }
            $last = $codes->last();
            if ($last && $last->created_at->gt(now()->subSeconds(self::RESEND_SECONDS))) {
                $wait = self::RESEND_SECONDS - (int) $last->created_at->diffInSeconds(now());

                return $this->tooMany('Wait a moment before asking for another code.', max(1, $wait));
            }
            if ($codes->where('created_at', '>', now()->subHour())->count() >= self::MAX_CODES_PER_HOUR) {
                return $this->tooMany('Too many codes for this number. Try again in an hour.', 3600);
            }
            if ($codes->count() >= self::MAX_CODES_PER_DAY) {
                return $this->tooMany('Too many codes for this number today. Try again tomorrow.',
                    $this->untilBelow($codes, self::MAX_CODES_PER_DAY, fn () => 1));
            }

            // Send first: if the SMS fails, nothing is stored, so it doesn't use up the limits or cancel an earlier code
            $code = str_pad((string) random_int(0, 999999), 6, '0', STR_PAD_LEFT);
            try {
                $sms->send($phone, "Your MySalio code is {$code}. It expires in ".self::CODE_TTL_MINUTES." minutes. Don't share it with anyone.");
            } catch (Throwable $e) {
                report($e);

                return response()->json(['message' => "We couldn't send the code just now. Try again in a moment."], 503);
            }

            DB::transaction(function () use ($phone, $code) {
                $otp = OtpCode::create([
                    'phone' => $phone,
                    'code_hash' => OtpCode::hashFor($phone, $code),
                    'expires_at' => now()->addMinutes(self::CODE_TTL_MINUTES),
                ]);
                // Only the newest code works
                OtpCode::where('phone', $phone)->whereNull('consumed_at')->where('id', '<', $otp->id)->update(['consumed_at' => now()]);
            });
        } finally {
            $lock->release();
        }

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

        if ($refused = $this->lockedOut($this->codesToday($phone))) {
            return $refused;
        }

        $otp = OtpCode::where('phone', $phone)->whereNull('consumed_at')->latest('id')->first();
        if (! $otp || $otp->expires_at->isPast() || $otp->attempts >= self::MAX_ATTEMPTS) {
            throw $this->expired();
        }
        // Claim one of the code's tries before comparing, in a single UPDATE, so requests sent in parallel can't
        // get more than MAX_ATTEMPTS guesses between them
        $claimed = OtpCode::whereKey($otp->id)->whereNull('consumed_at')->where('attempts', '<', self::MAX_ATTEMPTS)->increment('attempts');
        if (! $claimed) {
            throw $this->expired();
        }
        if (! hash_equals($otp->code_hash, OtpCode::hashFor($phone, $data['code']))) {
            $left = self::MAX_ATTEMPTS - (int) OtpCode::whereKey($otp->id)->value('attempts');
            throw ValidationException::withMessages(['code' => $left > 0
                ? "That code isn't right. {$left} ".($left === 1 ? 'try' : 'tries').' left.'
                : 'That code isn\'t right. Ask for a new one.']);
        }
        // Right code: use it up (only one request can) and hand back the try it claimed, so attempts counts wrong codes only
        $used = OtpCode::whereKey($otp->id)->whereNull('consumed_at')
            ->update(['consumed_at' => now(), 'attempts' => DB::raw('attempts - 1')]);
        if (! $used) {
            throw $this->expired();
        }

        // Said only after the right code, so this can't be used to find out which numbers have an account
        $user = User::where('phone', $phone)->first();
        if (! $user) {
            throw ValidationException::withMessages(['phone' => 'There is no account with this number. Create one with a username instead.']);
        }
        $user->forceFill(['phone_verified_at' => now()])->save();

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
            'user' => AccountController::profile($user),
        ]);
    }

    /** Signs this device out (its token stops working). */
    public function logout(Request $request): JsonResponse
    {
        $request->validate(['push_token' => ['nullable', 'string', 'max:512']]);
        // With its push token, this phone also stops getting the account's reset codes
        if ($request->filled('push_token')) {
            $request->user()->pushDevices()->where('token', $request->input('push_token'))->delete();
        }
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

    /** This phone's codes from the last 24 hours, oldest first (what the daily limits count). */
    private function codesToday(string $phone): Collection
    {
        return OtpCode::where('phone', $phone)->where('created_at', '>', now()->subDay())
            ->orderBy('created_at')->orderBy('id')->get(['id', 'created_at', 'attempts']);
    }

    /** A 429 if too many wrong codes were entered for this phone in the last 24 hours. */
    private function lockedOut(Collection $codes): ?JsonResponse
    {
        $failures = fn (OtpCode $c) => (int) $c->attempts;
        if ($codes->sum($failures) < self::MAX_FAILURES_PER_DAY) {
            return null;
        }

        return $this->tooMany('Too many wrong codes for this number. Try again tomorrow.',
            $this->untilBelow($codes, self::MAX_FAILURES_PER_DAY, $failures));
    }

    /** Seconds until the codes still in the 24-hour window weigh less than $limit in total. */
    private function untilBelow(Collection $codes, int $limit, callable $weight): int
    {
        $total = $codes->sum($weight);
        foreach ($codes as $c) {
            $total -= $weight($c);
            if ($total < $limit) {
                return max(1, (int) ceil(now()->diffInSeconds($c->created_at->copy()->addDay())));
            }
        }

        return 1;
    }

    private function expired(): ValidationException
    {
        return ValidationException::withMessages(['code' => 'This code has expired. Ask for a new one.']);
    }

    private function tooMany(string $message, int $retryAfter): JsonResponse
    {
        return response()->json(['message' => $message, 'retry_after' => $retryAfter], 429, ['Retry-After' => $retryAfter]);
    }
}
