# MySalio backend

Laravel 13 API for MySalio's cloud sync: sign-in with a username and password (`docs/auth-password.md`), offline-first sync of the budget,
and the data-protection basics (export my data, delete my account). The budget maths itself runs on the phone
(see `../core`); the server stores and syncs records.

## API

All JSON. Signed-in calls send `Authorization: Bearer <token>`.

| Call | What it does |
|---|---|
| `POST /api/auth/request-code` `{phone}` | Sends a 6-digit code by SMS. Kenyan mobiles in any common format. One per minute, five per hour per number. |
| `POST /api/auth/verify` `{phone, code, device_name}` | Checks the code (10 minutes, 5 tries) and returns `{token, user}`. Only for accounts that already have the number: it never creates one (sign-up is `POST /api/auth/register`, see `docs/auth-password.md`). |
| `POST /api/auth/logout` | Signs this device out. |
| `GET /api/me` | The account. |
| `GET /api/me/export` | Everything stored about the person, as a JSON download. |
| `DELETE /api/me` `{confirm_phone}` | Deletes the account and all its data for good. |
| `POST /api/sync` `{since, changes}` | Sends this phone's changes and gets back everything after `since`. |

### Sync

Collections: `categories`, `months` (id = `"2026-12"`), `extra_incomes`, `budget_lines`, `transactions`, `goals`,
`goal_moves`, `settings` (id = `name`, `start_day`, `lang` or `last_method`; field `value`). Field rules are in
`app/Sync/Collections.php`.

Each record is `{id, updated_at, deleted?, ...fields}`. `id` is made on the phone; `updated_at` is the phone's time of
the change in milliseconds.

- **Conflicts:** per record, the later `updated_at` wins; a tie keeps what's stored. A time in the future is capped at
  the server's clock.
- **Deletes:** send `{id, updated_at, deleted: true}`. The data is wiped; the id stays so other phones learn of it.
- **Bad records** are listed in `rejected` with reasons; the rest still apply.
- **Paging:** keep the returned `cursor` and send it as `since` next time; call again while `has_more` is true.

## Run it locally

Uses EnvKit's PHP 8.4. From this folder:

```powershell
$php = "$env:LOCALAPPDATA\envkit\services\php\8.4.28\php.exe"
& $php artisan migrate
& $php artisan serve
```

Local sign-in codes are written to `storage/logs/laravel.log` (`SMS_DRIVER=log`), not sent. The log driver is refused
when `APP_ENV=production`.

Tests (SQLite in memory): `& $php artisan test`

## Before going live

- Database: set `DB_CONNECTION=mariadb` and the `DB_*` values (the migrations are written for MariaDB as well as
  SQLite, but have only been run on SQLite so far).
- SMS: an Africa's Talking account, then `SMS_DRIVER=africastalking` and `AFRICASTALKING_*`. Test with the sandbox first.
  The Africa's Talking sender has not been tried against their service yet.
- Run the scheduler (`php artisan schedule:run` every minute) so sign-in codes are deleted after a day.
- Kenya Data Protection Act: register with the ODPC as a data controller and publish a privacy policy before launch.

## Note on CLAUDE.md / AGENTS.md

These came with Laravel's starter project and tell AI agents to install Laravel Boost. It has not been installed.
