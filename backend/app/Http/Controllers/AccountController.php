<?php

namespace App\Http\Controllers;

use App\Models\OtpCode;
use App\Models\User;
use App\Support\Phone;
use App\Sync\Collections;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;

/**
 * The person's own account: who they are, a copy of all their data, and deleting everything
 * (the access and erasure rights in Kenya's Data Protection Act, 2019).
 */
class AccountController extends Controller
{
    public static function profile(User $user): array
    {
        return [
            'id' => $user->id,
            'username' => $user->username,
            'phone' => $user->phone,
            'created_at' => $user->created_at?->toIso8601String(),
        ];
    }

    public function show(Request $request): JsonResponse
    {
        return response()->json(['user' => self::profile($request->user())]);
    }

    /** Everything stored about this person, as one JSON file. Deleted records are left out. */
    public function export(Request $request): JsonResponse
    {
        $user = $request->user();
        $data = [];
        foreach (Collections::names() as $collection) {
            $data[$collection] = DB::table($collection)
                ->where('user_id', $user->id)->where('deleted', false)->orderBy('id')->get()
                ->map(function ($row) use ($collection) {
                    $r = Collections::toApi($collection, $row);
                    unset($r['version'], $r['deleted']);

                    return $r;
                })->all();
        }
        $devices = $user->tokens()->orderBy('id')->get()->map(fn ($t) => [
            'name' => $t->name,
            'signed_in_at' => $t->created_at?->toIso8601String(),
            'last_used_at' => $t->last_used_at?->toIso8601String(),
        ])->all();

        return response()->json([
            'exported_at' => now()->toIso8601String(),
            'account' => self::profile($user) + [
                'phone_verified_at' => $user->phone_verified_at?->toIso8601String(),
                'terms_version' => $user->terms_version,
                'terms_accepted_at' => $user->terms_accepted_at?->toIso8601String(),
            ],
            'devices' => $devices,
            'data' => $data,
        ], 200, ['Content-Disposition' => 'attachment; filename="mysalio-export-'.now()->format('Y-m-d').'.json"']);
    }

    /**
     * Deletes the account and all its data for good. The person types their username (or, for a phone account,
     * its phone number) again to confirm. `confirm_phone` is still accepted from older apps.
     */
    public function destroy(Request $request): Response
    {
        $request->validate(['confirm' => ['required_without:confirm_phone', 'nullable', 'string', 'max:30'], 'confirm_phone' => ['nullable', 'string', 'max:20']]);
        $user = $request->user();
        $typed = trim((string) ($request->input('confirm') ?? $request->input('confirm_phone')));
        $matches = $user->username !== null ? strtolower($typed) === $user->username : Phone::normalize($typed) === $user->phone;
        if (! $matches) {
            $field = $request->has('confirm') ? 'confirm' : 'confirm_phone';
            throw ValidationException::withMessages([$field => $user->username !== null ? 'Type the username of this account to confirm.' : 'Type the phone number of this account to confirm.']);
        }

        DB::transaction(function () use ($user) {
            foreach (Collections::names() as $collection) {
                DB::table($collection)->where('user_id', $user->id)->delete();
            }
            $user->tokens()->delete();
            if ($user->phone) {
                OtpCode::where('phone', $user->phone)->delete();
            }
            $user->pushDevices()->delete();
            DB::table('reset_codes')->where('user_id', $user->id)->delete();
            DB::table('sessions')->where('user_id', $user->id)->delete();
            $user->delete();
        });

        return response()->noContent();
    }
}
