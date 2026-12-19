# Sign-in with a username and password

Replaces the phone + SMS code sign-in in the apps (those endpoints stay on the server for later, when an SMS
provider is connected, and only sign in accounts that already have a phone number: they never create one). All bodies are JSON; errors use Laravel's usual shapes:

- 422 `{ "message": "...", "errors": { "field": ["..."] } }`
- 429 `{ "message": "...", "retry_after": seconds }` with a `Retry-After` header
- 401 when a token is missing, wrong or expired (tokens last 90 days)

## Rules

- **username**: 3–30 characters, letters, digits, `.` and `_`; stored and compared in lower case.
- **password**: 8–128 characters.
- **recovery code**: 16 characters shown as `XXXX-XXXX-XXXX-XXXX` (A–Z and 2–9, no look-alikes). Dashes, spaces and
  case are ignored when typed. Shown once; the server keeps only a hash. Using it issues a new one.
- **reset code**: 6 digits, sent as a push notification to the phones signed in to the account; 10 minutes, 5 tries,
  only the newest works.

## Endpoints (no token)

`POST /api/auth/register` `{ username, password, device_name, terms_version }`
`terms_version` is the date of the privacy policy and terms the person accepted (web/public/legal). It is stored with the
time; without it, 422.
→ 201 `{ token, recovery_code, user }`. 422 on `username` if taken.

`POST /api/auth/login` `{ username, password, device_name }`
→ 200 `{ token, user }`. Wrong username or password → 422 on `password`: "Wrong username or password."
10 wrong tries for one username in 15 minutes → 429.

`POST /api/auth/forgot` `{ username }`
→ 200 `{ sent: true, message }` whether or not the account exists or has a phone (so it can't be used to find
accounts). The message tells the person to check the notification on their phone, or use their recovery code.
One every 60 s per username (429), 5 an hour, 10 a day.

`POST /api/auth/reset` `{ username, code? , recovery_code?, new_password, device_name }` (one of code / recovery_code)
→ 200 `{ token, recovery_code, user }`. `recovery_code` is the NEW one when the old recovery code was used,
otherwise `null`. Every other signed-in device is signed out. Wrong code → 422 on `code` or `recovery_code`.
15 wrong codes for one username in a day → 429.

## Endpoints (Authorization: Bearer token)

`POST /api/auth/password` `{ current_password, new_password }` → `{ changed: true }`; other devices are signed out.

`POST /api/auth/recovery-code` `{ current_password }` → `{ recovery_code }` (a new one; the old one stops working).

`POST /api/devices` `{ push_token, platform: "android" | "web" }` → `{ registered: true }`. Links this phone to the
account so reset codes can reach it. A push token belongs to one account at a time.

`POST /api/auth/logout` `{ push_token? }` → `{ signed_out: true }`. With `push_token`, this phone stops getting the
account's reset codes.

`GET /api/me` → `{ user }`. `DELETE /api/me` `{ confirm }`: the account's username (or its phone number, for
phone accounts) → 204.

`user` is `{ id, username, phone, created_at }` (`username` or `phone` may be null).
