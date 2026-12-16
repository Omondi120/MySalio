# MySalio core

The budget maths shared by every MySalio app (Android, iOS, the React web app, and checks on the Laravel server),
written once in Kotlin Multiplatform. Pure Kotlin, no dependencies.

What it covers, with the same results as the current web app (`../index.html`):

- **Safe to spend today**: `dailyGuide = max(0, spendable + spentToday) ÷ daysLeft`, `safeToday = dailyGuide − spentToday`
- Month totals: income and extra income, bills and loans (paid, part-paid, paid over or under plan), savings, limits,
  spending, unplanned spending, unallocated money
- Payday-to-payday months (`BudgetCalendar`, month start 1–28)
- Spending limits with carry-over, and their colour state
- Daily guides for each day of the month, bill due dates
- Payday forecast ("will I make it to payday?")
- Savings goal progress

Main entry point: `MySalioCore(budget, today)` in `src/commonMain/kotlin/app/mysalio/core/MySalioCore.kt`.

## Tests

The tests compare the core against answers recorded from the web app across 10 scenarios (the December test data, payday
months starting on the 12th, 16th, 25th and 28th, loans, carry-over, overspending, an empty budget) and the calendar
maths for 7 month-start days.

Run them without Gradle, using the Kotlin compiler that comes with Android Studio:

```powershell
powershell -ExecutionPolicy Bypass -File tools\test-jvm.ps1
```

With Gradle (once Android Studio has downloaded it): `gradlew jvmTest`.

To refresh the recorded answers after a deliberate change to the web app's maths:

1. Open the web app locally and run `tools/export_golden.js` in its console. It works on test data in memory only.
2. Save the JSON it returns as `testdata/golden.json`.
3. Run `python tools/gen_golden.py` to regenerate `GoldenData.kt`, then run the tests.

## Status

- Verified: compiles and passes all tests on the JVM with Kotlin 2.4.0.
- Not yet verified: the Gradle build (`build.gradle.kts`). No Gradle is installed on this PC yet; Android Studio
  downloads it when the project is opened. iOS targets need a Mac to build.
