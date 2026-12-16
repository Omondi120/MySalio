<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    /**
     * Sign-in with a username and password, a recovery code for a forgotten password, and the phones that
     * can receive a reset code as a notification. Phone accounts keep working; new accounts have no phone.
     */
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->string('phone', 16)->nullable()->change();
            $table->string('username', 30)->nullable()->unique();
            $table->string('password')->nullable();          // bcrypt hash
            $table->string('recovery_code_hash')->nullable(); // bcrypt hash of the 16-character code
            $table->timestamp('password_changed_at')->nullable();
        });

        Schema::create('push_devices', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('token', 512)->unique(); // the phone's Firebase Cloud Messaging token
            $table->string('platform', 10);
            $table->timestamps();
        });

        Schema::create('reset_codes', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('code_hash', 64);
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->timestamp('expires_at');
            $table->timestamp('consumed_at')->nullable();
            $table->timestamps();
            $table->index(['user_id', 'created_at']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('reset_codes');
        Schema::dropIfExists('push_devices');
        Schema::table('users', function (Blueprint $table) {
            $table->dropUnique(['username']);
            $table->dropColumn(['username', 'password', 'recovery_code_hash', 'password_changed_at']);
        });
    }
};
