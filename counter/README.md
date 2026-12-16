# MySalio user counter

A tiny free server that counts how many people use MySalio, without ever seeing their budgets.

## What it receives

Once a day, each phone sends:

| Field | Example | Why |
|---|---|---|
| `id` | `3f9c…` (random, made on the phone) | Count each phone once |
| `day` | `2026-12-13` | Daily / monthly active users |
| `plan` | `trial`, `free` or `paid` | Trial and paid numbers |
| `v` | `1.0` | Which app version is in use |

No names, amounts, categories or purchases. People can switch it off in **Your plan and data → Anonymous usage count**.

## What you get

A private page with:

- users active today, in the last 7 days and in the last 30 days
- all phones ever
- how many are on the trial, paying, or free after the trial ended
- active and new users for each of the last 14 days

## Set it up (about 15 minutes, free)

You need a free Cloudflare account and Node.js installed. Run these in PowerShell inside this `counter` folder.

1. Install Cloudflare's tool:
   ```powershell
   npm install -g wrangler
   ```
2. Sign in (a browser window opens):
   ```powershell
   wrangler login
   ```
3. Create the database, then copy the `database_id` it prints into `wrangler.toml`:
   ```powershell
   wrangler d1 create mysalio-counter
   ```
4. Create the table:
   ```powershell
   wrangler d1 execute mysalio-counter --remote --file=schema.sql
   ```
5. Choose a long private key for your stats page. Type it when asked, and keep it somewhere safe:
   ```powershell
   wrangler secret put STATS_KEY
   ```
6. Put it online:
   ```powershell
   wrangler deploy
   ```
   It prints an address like `https://mysalio-counter.yourname.workers.dev`.

7. In `index.html`, set the counter address (add `/ping` at the end):
   ```js
   const COUNT_URL = 'https://mysalio-counter.yourname.workers.dev/ping';
   ```
   Then republish the app. Until this is set, the app sends nothing at all.

## See your numbers

Open `https://mysalio-counter.yourname.workers.dev/stats?key=YOUR-KEY` in your browser.
Add `&format=json` for raw numbers.

Don't share that link: the key in it is what keeps the page private.

## Good to know

- One phone = one user. Someone using two phones, or clearing their browser, counts twice.
- A phone that is offline checks in the next time the app opens with a connection.
- Cloudflare's free plan covers 100,000 check-ins a day, far more than you'll need early on.
