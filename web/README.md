# MySalio web (React)

The browser version of the MySalio rebuild: React 19 + Vite + TypeScript, with the **same budget maths as Android**
(the shared Kotlin core, compiled to JavaScript) and the **same cloud sync** (the Laravel backend in `../backend`).

The original one-file app (`../index.html`) is separate and unchanged; this app keeps its data under its own
browser storage key (`mysalio.v2`) and never reads the old one.

## What's in it

- **Home**: Safe to spend today (or "Over today’s guide by" / "Over this month’s budget by"), the month so far,
  "Will I make it to payday?", and each spending limit.
- **Add spending**: amount, category, M-Pesa/Cash/Bank, today or yesterday, an optional note.
- **Say it** (in Add spending): tap the microphone and say "Chapati 150, M-Pesa" or "Jana nilitumia mia tatu kwa
  matatu" to fill in the form; nothing is saved until you tap Add. The browser does the listening (Chrome, Edge and
  Safari; it may use the internet) and MySalio keeps no recording. The phrase rules are the shared core's, the same as
  Android's. Needs https (or localhost); hidden where the browser can't listen, such as Firefox.
- **Records**: each budget month's purchases by day; tap one to delete it.
- **Insights**: where the money went, for this month, any past month, today, yesterday, this week or your own dates:
  a headline finding, the payday forecast, the spending trend (running total against plan pace, or each day against
  that day's guide, with a table), spending by category, unplanned spending and payment methods. Tapping opens the
  month summary (worth a look / going well / worth knowing), all spending, a category, a day, or the method details.
- **Budget**: income, bills/loans/contributions (with due days and paid ticks), savings, spending limits, and
  "copy last month's plan".
- **Account**: sign in with a phone number and SMS code, sync, sign out, delete the account; first name, the day
  the month starts, and the language.
- **Kiswahili**: every screen in English or Kiswahili (Account → Language), with the Android app's wording
  (`src/app/lang.ts`). Dates and month names follow the choice ("Jumapili 13 Des", "Desemba 2026"), built-in
  categories and Cash/Bank show their Kiswahili names unless renamed, and the choice is a synced setting, so it
  follows you to your other devices. Names you type yourself stay as typed; messages from the server stay in English.

Everything works offline in the browser. Signed in, changes sync a couple of seconds after they're made, when the tab
comes back into view, and when the connection returns.

## Layout

```
src/core/        the shared Kotlin core, built for the browser (generated: see below; don't edit)
src/data/        records, the store (same rules as Android's Store), JSON, defaults, budget.ts (calls the core)
src/sync/        the API client and the sync engine (same steps as Android's SyncEngine)
src/app/         App shell, shared UI pieces, formatting, services (store + sync wiring)
src/screens/     Home, AddSpending, Records, Budget, Account
```

## Run it (Windows, EnvKit's Node.js)

One-time setup: installs the packages **outside OneDrive** (in `%USERPROFILE%\.mysalio-build\web-deps`) and links
`node_modules` to them, so OneDrive doesn't upload thousands of files:

```powershell
powershell -ExecutionPolicy Bypass -File tools\setup.ps1
```

Then, from this folder, with `%LOCALAPPDATA%\envkit\services\nodejs\26.4.0` on PATH:

```powershell
npm run dev        # http://localhost:5180 (proxies /api to the backend on 127.0.0.1:8000)
npm test           # Vitest: the golden scenarios through the shared core, and the store rules
npm run build      # type-check and build to dist/
```

For sign-in and sync, start the backend too: `..\android\tools\backend.ps1` (SMS codes are written to
`backend\storage\logs\laravel.log` while `SMS_DRIVER=log`). To point at another server, set `VITE_API_BASE`
(e.g. `https://api.example.com/api/`).

## The shared core

`src/core/*.mjs` is the Kotlin core (`../core`) compiled to JavaScript. It is committed, so building the web app needs
no Java. After changing anything in `../core`, rebuild it (uses the Android project's Gradle and Android Studio's
Java):

```powershell
powershell -ExecutionPolicy Bypass -File tools\build-core.ps1
```

The entry point is `core/src/jsMain/kotlin/app/mysalio/core/Web.kt`: it takes the live records exactly as the backend
stores them and returns plain numbers, so the web app never touches Kotlin types. `src/data/budget.test.ts` runs the
recorded scenarios in `core/testdata/golden.json` through it, the same check Android's `BudgetMapperTest` does.
