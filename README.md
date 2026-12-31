# MySalio

A personal budgeting app for Kenya, in Kenyan shillings (KES). It answers one question every day:
**how much is safe to spend today?**

In English and Kiswahili. It works offline, and your budget stays on your device unless you create an account to sync it.

## Screenshots

<table>
  <tr>
    <th>Home</th>
    <th>Add spending</th>
    <th>Budget</th>
    <th>Insights</th>
    <th>Records</th>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" width="160" alt="Home screen: KES 469 safe to spend today, spendable money left, a bill to pay and spending limits"></td>
    <td><img src="docs/screenshots/add.png" width="160" alt="Add spending screen: a Say it button, recent purchases, a number keypad and categories"></td>
    <td><img src="docs/screenshots/budget.png" width="160" alt="Budget screen: income, bills with paid ticks, and savings"></td>
    <td><img src="docs/screenshots/insights.png" width="160" alt="Insights screen: spending for December, the payday forecast and the spending trend"></td>
    <td><img src="docs/screenshots/records.png" width="160" alt="Records screen: purchases listed by day, with search and filters"></td>
  </tr>
</table>

The Android app, with its built-in sample budget.

## What it does

- **Safe to spend today**: one number, worked out from your income, bills, savings and what you've already spent.
- **Add spending** in seconds: amount, category, and M-Pesa, Cash or Bank. Or say it: "Chapati 150, M-Pesa".
- **Budget**: income, bills, loans and contributions, savings, and a spending limit for each category.
- **Payday months**: start the month on the day you're paid.
- **Insights**: where the money went, and whether it will last until payday.
- **Your data**: optional account sync between devices, and a way to download your data.

MySalio only knows what you enter. It isn't connected to M-Pesa or any bank, and it never moves money.

## Where things stand

In development, not launched yet.

| Part | Status |
|---|---|
| Android app | Works; test builds only, not on Google Play |
| Web app | Works; can be added to an iPhone's Home Screen once it's hosted on https. There is no native iOS app |
| Accounts and sync | Built and tested, but the server isn't hosted yet |
| Premium | Screens are ready; payments aren't connected |
| Privacy policy and terms | Drafts: details to fill in, and an advocate must check them |

## What's in this repository

| Folder | What it is | Built with |
|---|---|---|
| [`android/`](android/README.md) | The Android app | Kotlin, Jetpack Compose |
| [`web/`](web/README.md) | The web app | React, TypeScript, Vite |
| [`backend/`](backend/README.md) | Accounts and sync | Laravel, SQLite |
| [`core/`](core/README.md) | The budget maths both apps share, so their numbers match | Kotlin Multiplatform |
| [`counter/`](counter/README.md) | An optional anonymous count of users | Cloudflare Workers |
| [`docs/`](docs) | Sign-in design, Firebase setup, and audits | |

`index.html`, `sw.js`, `manifest.webmanifest` and the icons at the top level are the original one-file app, kept separate.

## Run it

These are the Windows PowerShell commands. Each folder's README has the one-time setup and the details.

**Web app** (from `web`, after its one-time setup), at http://localhost:5180:

```powershell
npm run dev
```

**Android app** (from `android`; needs Android Studio): runs the tests and builds the debug APK.

```powershell
powershell -ExecutionPolicy Bypass -File tools\build.ps1
```

**Server** (from `android`; only needed for accounts and sync): updates the local database, then starts on port 8000.

```powershell
powershell -ExecutionPolicy Bypass -File tools\backend.ps1
```

## Tests

| Part | From | Command |
|---|---|---|
| Web | `web` | `npm test` |
| Server | `backend` | `php artisan test` |
| Android | `android` | `powershell -ExecutionPolicy Bypass -File tools\build.ps1` |

## More

- [How sign-in works](docs/auth-password.md)
- [Legal audit, December 2026](docs/LEGAL-AUDIT-2026-12-19.md)
- [Data protection drafts](docs/data-protection): impact assessment, retention schedule and breach plan
- [Privacy policy](web/public/legal/privacy.html) and [terms](web/public/legal/terms.html) (drafts)
