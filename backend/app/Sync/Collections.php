<?php

namespace App\Sync;

use InvalidArgumentException;

/**
 * Every kind of record the apps sync, its table and its fields. Field names in the API are the column names.
 * Each field is [type, validation rules]; the rules apply only to records that aren't deleted.
 */
final class Collections
{
    /** Largest amount accepted, in shillings. */
    public const MAX = 1_000_000_000_000;

    private const YM = 'regex:/^\d{4}-(0[1-9]|1[0-2])$/';

    private const ID = 'regex:/^[A-Za-z0-9_\-:.]{1,64}$/';

    /** Settings that sync, by key (the record id) => rules for its value. */
    public const SETTINGS = [
        'name' => ['nullable', 'string', 'max:40'],
        'start_day' => ['required', 'integer', 'between:1,28'],
        'lang' => ['required', 'in:en,sw'],
        'last_method' => ['nullable', 'in:Cash,M-Pesa,Bank'],
    ];

    public static function all(): array
    {
        $max = self::MAX;
        $amount = ['required', 'integer', 'between:0,'.$max];

        return [
            'categories' => [
                'name' => ['string', ['required', 'string', 'max:60']],
                'icon' => ['string', ['nullable', 'string', 'max:16']],
                'color' => ['string', ['nullable', 'string', 'max:16']],
                'hidden' => ['bool', ['sometimes', 'boolean']],
                'carry' => ['bool', ['sometimes', 'boolean']],
                'position' => ['int', ['nullable', 'integer', 'between:0,100000']],
            ],
            'months' => [ // one per budget month; its id is the month key itself ("2026-12")
                'ym' => ['string', ['required', self::YM, 'same:id']],
                'income' => ['int', $amount],
            ],
            'extra_incomes' => [
                'ym' => ['string', ['required', self::YM]],
                'amount' => ['int', ['required', 'integer', 'between:1,'.$max]],
                'note' => ['string', ['nullable', 'string', 'max:120']],
                'date' => ['string', ['nullable', 'date_format:Y-m-d']],
            ],
            'budget_lines' => [
                'ym' => ['string', ['required', self::YM]],
                'type' => ['string', ['required', 'in:fixed,spend,save']],
                'name' => ['string', ['nullable', 'string', 'max:80']],
                'amount' => ['int', $amount],
                'cat_id' => ['string', ['nullable', 'required_if:type,spend', self::ID]],
                'kind' => ['string', ['nullable', 'in:loan']],
                'paid' => ['bool', ['sometimes', 'boolean']],
                'paid_amt' => ['int', ['nullable', 'integer', 'between:0,'.$max]],
                'due' => ['int', ['nullable', 'integer', 'between:1,31']],
                'goal_id' => ['string', ['nullable', self::ID]],
                'position' => ['int', ['nullable', 'integer', 'between:0,100000']],
            ],
            'transactions' => [
                'date' => ['string', ['required', 'date_format:Y-m-d']],
                'amount' => ['int', ['required', 'integer', 'between:1,'.$max]],
                'cat_id' => ['string', ['required', self::ID]],
                'method' => ['string', ['nullable', 'in:Cash,M-Pesa,Bank']],
                'note' => ['string', ['nullable', 'string', 'max:120']],
            ],
            'goals' => [
                'name' => ['string', ['required', 'string', 'max:60']],
                'target' => ['int', ['required', 'integer', 'between:1,'.$max]],
                'start' => ['int', ['nullable', 'integer', 'between:0,'.$max]],
                'by_ym' => ['string', ['nullable', self::YM]],
            ],
            'goal_moves' => [ // money added to (+) or taken from (−) a goal outside the monthly plan
                'goal_id' => ['string', ['required', self::ID]],
                'date' => ['string', ['nullable', 'date_format:Y-m-d']],
                'amount' => ['int', ['required', 'integer', 'between:-'.$max.','.$max, 'not_in:0']],
                'note' => ['string', ['nullable', 'string', 'max:120']],
            ],
            'settings' => [ // one record per setting; its id is the setting's key
                'value' => ['json', []],
            ],
        ];
    }

    public static function names(): array
    {
        return array_keys(self::all());
    }

    public static function fields(string $collection): array
    {
        return self::all()[$collection] ?? throw new InvalidArgumentException("Unknown collection {$collection}");
    }

    /**
     * Keys in an incoming record that the collection doesn't have. "version" is tolerated (and ignored) because the
     * server itself sends it, so a phone echoing a record back isn't refused for it.
     */
    public static function unknownFields(string $collection, array $record): array
    {
        $known = array_merge(['id', 'updated_at', 'deleted', 'version'], array_keys(self::fields($collection)));

        return array_values(array_diff(array_map('strval', array_keys($record)), $known));
    }

    /** Validation rules for one incoming record. */
    public static function rules(string $collection, array $record): array
    {
        $rules = [
            'id' => ['required', 'string', self::ID],
            'updated_at' => ['required', 'integer', 'min:0'],
            'deleted' => ['sometimes', 'boolean'],
        ];
        if ($collection === 'settings') {
            $rules['id'][] = 'in:'.implode(',', array_keys(self::SETTINGS));
        }
        if (! empty($record['deleted'])) {
            return $rules;
        }
        if ($collection === 'settings') {
            // The id is checked by its own rule; a malformed one (an array, say) must not break the lookup first
            $key = is_string($record['id'] ?? null) ? $record['id'] : '';
            $rules['value'] = self::SETTINGS[$key] ?? ['nullable'];

            return $rules;
        }
        foreach (self::fields($collection) as $field => [, $fieldRules]) {
            $rules[$field] = $fieldRules;
        }

        return $rules;
    }

    /** Column values to store for an incoming record (all null for a deletion: the data is wiped). */
    public static function toRow(string $collection, array $record, bool $deleted): array
    {
        $row = [];
        foreach (self::fields($collection) as $field => [$type]) {
            $v = $deleted ? null : ($record[$field] ?? null);
            // "5" passes the integer rule; store it as the number every client expects
            if ($collection === 'settings' && $field === 'value' && ($record['id'] ?? null) === 'start_day' && is_numeric($v)) {
                $v = (int) $v;
            }
            $row[$field] = $v === null ? null : match ($type) {
                'int' => (int) $v,
                'bool' => (bool) $v,
                'json' => json_encode($v),
                default => (string) $v,
            };
        }

        return $row;
    }

    /** A stored row as the API sends it. */
    public static function toApi(string $collection, object $row): array
    {
        $out = [
            'id' => $row->uid,
            'updated_at' => (int) $row->client_updated_at,
            'version' => (int) $row->server_version,
            'deleted' => (bool) $row->deleted,
        ];
        foreach (self::fields($collection) as $field => [$type]) {
            $v = $row->{$field};
            if ($v !== null && $field === 'date') {
                $v = substr((string) $v, 0, 10); // some databases hand dates back with a time
            }
            $out[$field] = $v === null ? null : match ($type) {
                'int' => (int) $v,
                'bool' => (bool) $v,
                'json' => json_decode($v, true),
                default => (string) $v,
            };
        }

        return $out;
    }
}
