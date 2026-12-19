# MySalio for Android

Native Android app (Kotlin + Jetpack Compose). The budget maths comes from the shared core in `../core`
(the same numbers as the web app, checked by tests), and data syncs with the Laravel backend in `../backend`.

## What works

- **Home**: Safe to spend today, Spendable left and Reserved, bills that need attention (soonest due first),
  the 3 limits most used up, unplanned spending, the payday forecast and savings goals. Each opens its detail:
  how Safe to spend is worked out (with today's purchases), how Spendable left is made up, what's reserved,
  every limit, unplanned spending, one category (left per day, purchases, add spending for it) and a bill.
- **Look**: the one-file app's colours, rounder cards, big money with a small raised KES, and dark mode
  (Account › Settings › Appearance: follow the phone, Light or Dark, kept on this phone).
- **Add spending** (the + button): amount on MySalio's own keypad, category (most used first), M-Pesa / Cash / Bank, today, yesterday or
  any earlier day, a name; one tap repeats a recent purchase. Before saving, it says what the purchase does to its
  spending limit and to today's Safe to spend. Every change offers Undo.
- **Say it** (in Add spending): tap the microphone and say "Chapati 150, M-Pesa" or "Jana nilitumia mia tatu kwa
  matatu". It fills in the amount, category, day, how it was paid and the name; nothing is saved until you tap Add.
  The phone's own speech screen does the listening (it may use the internet), so MySalio needs no microphone
  permission and keeps no recording. The phrase rules are in the shared core (`Spoken.kt`). Hidden on phones with
  no speech service.
- **Records**: Today, Yesterday, this week, any month or your own dates; filter by Unplanned, payment method or
  category; search every purchase by name, category, method, date or amount. Tap a purchase to change or delete it.
- **Insights**: where the money went, for any month, today, yesterday, this week or your own dates: a headline,
  the payday forecast, the spending trend (running total or daily, with a table), categories, unplanned spending
  and payment methods; tap through to the month summary, a category, a day or the method details.
- **Budget**: a new month starts with setup (income, then copy the last plan, the starter template, or blank).
  Income plus extra income during the month; bills, savings and spending limits. Tick a bill when paid, or open it
  to record a part payment, paying more than planned, or a bill that settled for less. Carry over what a category
  doesn't use into next month's limit. Add your own categories, rename or hide them.
- **Savings goals** (Budget › Savings goals): a target, an optional date and a starting amount; a monthly savings
  line linked to it, money added or taken out, progress, whether it's on track, and its history.
- **Kiswahili**: every screen in English or Kiswahili (Account › Settings › Language). The choice syncs with the
  budget; dates, month names and the built-in category names follow it, while names the person typed stay as typed.
- **Account**: sign in with a phone number and SMS code to back up and sync; sign out; delete the account;
  your name and the day your month starts.
- **Try it with test data**: on an empty, signed-out phone, Home offers the one-file app's sample December
  (KES 30,000 budget, spending up to today). While it's loaded, Account offers Reload and Erase instead of sign-in,
  so test data is never synced to an account.
- **Back up and export** (Account): download a full backup (.json, the same format as the one-file app, so a
  backup moves between the two), export a CSV for Excel, restore from a backup. Home shows when the last backup
  was while signed out. Test-data backups can't be restored while signed in.
- **Week and year in review**: Monday to Wednesday, Home offers last week (each day against its guide, where it
  went); in January, last year (each month against its plan, top categories). Any year opens from Account.
- **Premium**: a 30-day trial from first use, then Free. Premium covers Insights, the payday forecast, the year
  in review and savings goals; on Free they show what they add and the plans (KES 199 a month, 1,990 a year).
  Payments aren't connected: the button only says payments open at launch. Account › Your plan has a preview
  switch (Real / Trial / Free / Paid) for testing.
- Works offline. Everything is saved on the phone first and synced when there is a connection.

Fonts: the one-file app's Inter (text) and Space Grotesk (headings and money), bundled in `res/font` from
Google Fonts under the SIL Open Font Licence (texts in `assets/licenses`).

- **Calendar and this week**: tap the month's dates on Home for the month calendar (each day green within its
  guide, red ▲ over; tap a day for its purchases). Safe to spend shows this week's days against each day's guide.
- **Category colours**: each category's icon sits on its own colour; pick one when adding or editing a category.
- On Free, Records keeps last month open; earlier months, and searching them, are Premium.

Not yet: M-Pesa payments for Premium. (Notifications aren't in the one-file app either.)

## Build

Needs Android Studio (for its JDK and the Android SDK). From this folder:

```powershell
powershell -ExecutionPolicy Bypass -File tools\build.ps1
```

This runs the unit tests and builds `app-debug.apk`. Build output goes to `%USERPROFILE%\.mysalio-build`,
outside OneDrive, so OneDrive doesn't upload thousands of temporary files. The log is in `build\last-build.log`.
You can also open this folder in Android Studio.

## Try it on the emulator

```powershell
powershell -ExecutionPolicy Bypass -File tools\emulator.ps1 -TestData
```

This starts the emulator, installs the app and loads the web app's December sample ("Isaya").
**Test data is for the emulator only.** `tools\tour.ps1` then screenshots every tab into `build\screens`.

The debug app talks to a backend on your PC at `http://10.0.2.2:8000/api/` (the emulator's name for your PC).
Start it with `php artisan serve` in `../backend`. Codes are written to the backend's log while `SMS_DRIVER=log`.
Release builds have no server address yet; set `API_BASE` in `app/build.gradle.kts` once the backend is hosted.

## Try it on a real phone, with sync

Until the backend is hosted, a phone on the same Wi-Fi can sync with the backend on this PC:

1. `tools\backend.ps1 -Lan` runs the backend for the whole network, not just this PC.
2. Once, in an administrator PowerShell, allow it through Windows Firewall:
   `New-NetFirewallRule -DisplayName "MySalio backend (dev)" -Direction Inbound -Protocol TCP -LocalPort 8000 -Action Allow -Profile Public,Private -RemoteAddress LocalSubnet`
3. `tools\build-phone.ps1` builds the app with this PC's Wi-Fi address and copies it to `Downloads\MySalio-phone.apk`.
   Install that on the phone. Build again if the PC's address changes.
4. Sign in on the phone. No SMS is sent while `SMS_DRIVER=log`: `tools\last-code.ps1` shows the code.

## Tests

- `StoreTest`: saving, sync bookkeeping and conflict rules on the phone.
- `SyncE2ETest`: two simulated phones on one account, using the app's own sync code against the backend on
  this PC: upload, a new phone getting the whole budget, edits and deletes travelling both ways, the later of
  two edits winning, signing out, deleting the account. Skipped in normal builds; to run it, start
  `tools\backend.ps1` and then run `tools\sync-e2e.ps1` (made-up test accounts only, deleted at the end).
- `BudgetMapperTest`: runs every web-app scenario in `../core/testdata/golden.json` through the app's own
  data format and checks the numbers match the web app.
- `InsightsTest`: the same cases as the web app's `insights.test.ts` (periods, trend, unplanned across months,
  month summary), so both apps show the same Insights.
