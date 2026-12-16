<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    /**
     * The budget data, one table per kind of record. Every table carries the same sync columns:
     * - uid: the record's id as the phone made it (unique per person)
     * - client_updated_at: when the phone last changed it (ms since 1970); the latest change wins
     * - server_version: this person's change number, so a phone can ask for "everything after N"
     * - deleted: a deletion marker, so other phones learn about deletions (the data itself is wiped)
     * Data columns are nullable because a deleted record keeps only its id; the API enforces what's required.
     */
    public function up(): void
    {
        $tables = [
            'categories' => function (Blueprint $t) {
                $t->string('name', 60)->nullable();
                $t->string('icon', 16)->nullable();
                $t->string('color', 16)->nullable();
                $t->boolean('hidden')->nullable();
                $t->boolean('carry')->nullable();
                $t->unsignedInteger('position')->nullable();
            },
            'months' => function (Blueprint $t) {
                $t->char('ym', 7)->nullable();
                $t->bigInteger('income')->nullable();
            },
            'extra_incomes' => function (Blueprint $t) {
                $t->char('ym', 7)->nullable();
                $t->bigInteger('amount')->nullable();
                $t->string('note', 120)->nullable();
                $t->date('date')->nullable();
            },
            'budget_lines' => function (Blueprint $t) {
                $t->char('ym', 7)->nullable();
                $t->string('type', 8)->nullable();
                $t->string('name', 80)->nullable();
                $t->bigInteger('amount')->nullable();
                $t->string('cat_id', 64)->nullable();
                $t->string('kind', 8)->nullable();
                $t->boolean('paid')->nullable();
                $t->bigInteger('paid_amt')->nullable();
                $t->unsignedTinyInteger('due')->nullable();
                $t->string('goal_id', 64)->nullable();
                $t->unsignedInteger('position')->nullable();
            },
            'transactions' => function (Blueprint $t) {
                $t->date('date')->nullable();
                $t->bigInteger('amount')->nullable();
                $t->string('cat_id', 64)->nullable();
                $t->string('method', 10)->nullable();
                $t->string('note', 120)->nullable();
            },
            'goals' => function (Blueprint $t) {
                $t->string('name', 60)->nullable();
                $t->bigInteger('target')->nullable();
                $t->bigInteger('start')->nullable();
                $t->char('by_ym', 7)->nullable();
            },
            'goal_moves' => function (Blueprint $t) {
                $t->string('goal_id', 64)->nullable();
                $t->date('date')->nullable();
                $t->bigInteger('amount')->nullable();
                $t->string('note', 120)->nullable();
            },
            'settings' => function (Blueprint $t) {
                $t->text('value')->nullable(); // JSON
            },
        ];

        foreach ($tables as $name => $columns) {
            Schema::create($name, function (Blueprint $t) use ($columns) {
                $t->id();
                $t->foreignId('user_id')->constrained()->cascadeOnDelete();
                $t->string('uid', 64);
                $t->unsignedBigInteger('client_updated_at');
                $t->unsignedBigInteger('server_version');
                $t->boolean('deleted')->default(false);
                $columns($t);
                $t->timestamps();
                $t->unique(['user_id', 'uid']);
                $t->index(['user_id', 'server_version']);
            });
        }
    }

    public function down(): void
    {
        foreach (['settings', 'goal_moves', 'goals', 'transactions', 'budget_lines', 'extra_incomes', 'months', 'categories'] as $name) {
            Schema::dropIfExists($name);
        }
    }
};
