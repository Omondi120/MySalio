<?php

namespace Database\Factories;

use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<User>
 */
class UserFactory extends Factory
{
    public function definition(): array
    {
        return [
            // Safaricom-style test numbers; never a real person's
            'phone' => '+2547'.fake()->unique()->numerify('########'),
            'phone_verified_at' => now(),
        ];
    }
}
