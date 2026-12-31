# Data retention schedule

**Draft, 31 December 2026.** Required by regulation 19 of the Data Protection (General) Regulations, 2021. It must match section 7 of the [privacy policy](../../web/public/legal/privacy.html); change them together.

## What is kept, why and for how long

| Data | Why | Kept for | How it goes |
|---|---|---|---|
| Account and budget | To back up and sync | Until the person deletes the account | At once, from the live database |
| One deleted record inside a budget | So other devices learn it was deleted | Until the account is deleted | The content is wiped at once; only its ID and time stay |
| Consent record | To prove consent (DPA s.32) | With the account | With the account. **Ask the advocate** if proof must be kept longer |
| Sign-ins | To stay signed in | 90 days, then up to about 2 more | Daily clean-up |
| Password reset and SMS codes | To check a code; limit requests | They work for 10 minutes; removed within about 2 days | Daily clean-up |
| Counters of wrong passwords and code requests | To block guessing | Up to 1 day, then up to 1 more | Daily clean-up |
| Notification address | To send reset codes | Until sign-out, account deletion, or Firebase reports it dead | At that moment |
| Server and security logs | Security and fault-finding | [NUMBER] days | Set on the host |
| Server backups | Recovery | [NUMBER] days | Expire by themselves |
| Emails about privacy requests | To show they were answered | [NUMBER] months | Deleted by hand |
| Breach register | DPA s.43(8) | [NUMBER] years | Deleted by hand |

Budgets on a person's own device are theirs. MySalio can't reach or delete them.

## To set up before launch

- [ ] Run Laravel's scheduler every minute on the server. **Without it, no daily clean-up happens.**
- [ ] Set `LOG_STACK=daily` and `LOG_DAILY_DAYS=[NUMBER]`. The present setting, `single`, keeps one log file for ever.
- [ ] Never run a public server with `SMS_DRIVER=log` or logged push messages: codes would be written to the log.
- [ ] Set the backup expiry on the host to the number above.
- [ ] Decide on unused accounts. Suggested: after 24 months without a sign-in, warn in the app where possible, then delete after 60 days. **Not built**, and there's no email address to warn people by, so take advice first.

## Audit, every six months

Next: [DATE]. Done by: [NAME].

1. Check the daily clean-up ran: no expired codes, sign-ins or counters older than 2 days.
2. Check the oldest log and backup against the table.
3. Delete anything past its time.
4. Ask of each row: is it still needed? Is it still protected?
5. Write the date, what was found and what was done here.

| Date | By | Found | Done |
|---|---|---|---|
| | | | |
