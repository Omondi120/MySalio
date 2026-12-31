# Data protection impact assessment: MySalio accounts and sync

**Draft, 31 December 2026. Not submitted.** Fill in the [brackets], have an advocate check it, then sign and submit it.

It follows the template in the Third Schedule of the Data Protection (General) Regulations, 2021, and section 31 of the Data Protection Act, 2019 ("DPA").

> **Timing.** DPA s.31(5) says the report must be submitted **60 days before processing starts**. Under regulation 52(3), if the Commissioner says nothing within 60 days of submission, processing may start and the report counts as approved. So the server can't take other people's data until about two months after this is sent. Ask the advocate to confirm.

| | |
|---|---|
| Data controller | [NAME OR REGISTERED BUSINESS] |
| Postal address | [POSTAL ADDRESS] |
| Email | [PRIVACY EMAIL] |
| Telephone | [TELEPHONE] |
| Processors | [HOSTING PROVIDER]; Google (Firebase); Africa's Talking, only if phone accounts are kept |

## 1. Project name

MySalio: accounts and cloud sync for a personal budgeting app (Android and web).

## 2. Is an assessment needed?

**Yes, to be safe.** Regulation 49(1)(e) lists processing sensitive personal data. MySalio doesn't ask for any, but free-text notes and bill names can reveal health, belief or family details. Large-scale processing, 49(1)(g), would also apply if many people sign up.

Without an account, nothing reaches the server, so this assessment covers accounts only.

## 3. What the project does

People record income, bills, loans, savings and spending, and see how much is safe to spend each day. An account keeps a copy on a server, so the budget is backed up and matches on each device. MySalio never holds or moves money, lends, or connects to M-Pesa or a bank.

## 4. Personal data

- **Budget:** income, bills, loans, purchases, notes, categories, goals, settings, optional first name
- **Sign-in:** username, hashed password, hashed recovery code, device names, sign-in dates
- **Consent record:** the version accepted, and when
- **Notification address** of a signed-in Android phone
- **Phone number,** for older phone accounts only
- **IP address and browser type,** in the host's logs

## 5. How the data flows

| Step | What happens |
|---|---|
| Collected | Typed in by the person. "Say it" uses the phone's or browser's own speech service; MySalio receives the words, not the recording |
| Sent | Over https, after the person creates an account and agrees |
| Stored | [HOSTING PROVIDER], [COUNTRY] |
| Shared | Firebase delivers password reset codes to Android phones. Africa's Talking delivers SMS codes for phone accounts. Nobody else |
| Kept | See the [retention schedule](retention-schedule.md) |
| Deleted | By the person in the app or on the web; erased from the live database at once |
| People affected | [EXPECTED NUMBER IN THE FIRST YEAR] |

## 6. Necessity and proportionality

| Question | Answer |
|---|---|
| Lawful basis | Consent for storing the budget; the service requested for sign-in details; legitimate interest for security logs |
| How consent is obtained | Two boxes at sign-up, neither ticked in advance: 18+ and terms; storing data, including outside Kenya. The server refuses accounts without them and records the version and time |
| Is the data key to the purpose? | Yes: a budget can't be backed up or synced without storing it |
| Another way without it? | Yes, and it's the default: the app works fully offline without an account |
| Data minimisation | No email, ID number, bank details, contacts or location. First name is optional |
| Telling people | Short notice above the sign-up button, plus the privacy policy in English and Kiswahili |
| Rights | View, correct, download and delete in the app or on the web; other requests to [PRIVACY EMAIL] |
| Children | Accounts are for 18 and over, confirmed at sign-up. Age is not checked against a document |
| Automated decisions | None with a legal or similar effect. Money Coach runs on the device and only suggests |
| Processors | Written contract with each before launch (regulation 24): [NOT YET SIGNED] |
| Transfer outside Kenya | Consent, plus [SAFEGUARDS] |

## 7. Risks and measures

Likelihood and impact are the writer's judgement, for the advocate to challenge.

| Risk | Likelihood | Impact | In place now | Still to do | Left over |
|---|---|---|---|---|---|
| Someone steals the server's database: income, debts and private notes exposed | Low | High | Hashed passwords and codes; each person reaches only their own records | Encrypt the disk and backups; restrict server access; install updates | Medium |
| Someone guesses or reuses a password | Medium | High | Limits on wrong passwords and codes; sign-ins expire after 90 days; changing the password signs other devices out | Consider an optional second step at sign-in | Medium |
| Data is intercepted on the way | Low | High | Release builds accept https addresses only | https certificate and redirect on the host | Low |
| A lost or shared phone shows the budget | Medium | Medium | The phone's own lock; Android cloud backup is off | Consider an app lock | Medium |
| Notes reveal health, belief or family | Medium | Medium | The privacy policy warns about it | Consider a short hint beside the note field | Low |
| Data is kept too long | Medium | Low | Daily clean-up of codes, expired sign-ins and counters; self-service deletion | Turn the scheduler on; decide on unused accounts | Low |
| A processor misuses or loses data | Low | High | Firebase receives only the notification | Sign the processing contracts | Low |
| The person loses their data | Low | Medium | A copy stays on each device; data can be downloaded | Server backups, tested by restoring one | Low |

**Result:** no risk is left at "high" **if** the "still to do" items are finished before launch. If any can't be, consult the Commissioner first (DPA s.31(3)).

## 8. Sign-off

| | |
|---|---|
| Consultation with the Data Commissioner | [DATE SUBMITTED, REFERENCE, REPLY] |
| Kept under review by | [NAME]. Review once a year, and before any new kind of data, new processor or bank/M-Pesa connection |
| Approved by | [NAME, DATE, SIGNATURE] |
