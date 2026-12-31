# MySalio legal audit, 19 December 2026

Covers the Android app 0.5.0, the web app, the backend and the unused visitor counter, against Kenyan law and Google Play's rules.

**This is a compliance check, not legal advice.** An advocate should confirm the points in section 5. Kenyan Acts and Regulations were read on Kenya Law in the version consolidated to 31 December 2022. Later amendments were not checked.

## 1. Result

**Not ready for a public launch.** The app handles data carefully, but the legal documents don't exist yet, and two statements in the app are untrue.

| | Count |
|---|---|
| Must fix before anyone else's data reaches a hosted server | 8 |
| Must fix before Google Play | 4 |
| Must fix before taking payments | 4 |
| Already in good shape | 9 |

### Update, later on 19 December 2026

The findings below describe the app before these changes.

| Finding | Now |
|---|---|
| A1, B1, C2 policy and terms | **Drafted** in English and Kiswahili (`web/public/legal/`), linked in both apps. Not in force: the [brackets] need your details and an advocate must check them |
| A2, A3, A5 notice, consent, age | **Done** for username accounts: two unticked boxes (18+ and terms; storing data, including outside Kenya). The server refuses sign-ups without them and records the version and time |
| A4 deletion wording | **Corrected**: it now says other devices keep their own copy |
| A6 clean-ups | **Partly done**: expired sign-ins and reset codes are removed daily, once the server's scheduler runs. The impact assessment and breach plan are still missing |
| D1 web "backup and export" | **Done**: the claim is corrected and there's a "Download my data" button. Android no longer says its backup opens in the web app |
| D2, D4 advice and trademark wording | In the terms. Not yet shown beside the Money Coach |

**Also closed:** the old phone-number sign-in (`/api/auth/verify`) could create an account without consent. It now signs in existing accounts only; every new account goes through the consent step.

### Update, 31 December 2026

| Finding | Now |
|---|---|
| A6 documents and clean-ups | **Drafted**: [impact assessment](data-protection/impact-assessment.md), [retention schedule](data-protection/retention-schedule.md) and [breach plan](data-protection/breach-plan.md). The [brackets] need your details. Expired wrong-password counters are now cleaned up daily too, once the scheduler runs. No rule for unused accounts yet |
| B2 account deletion page | **Written** in English and Kiswahili (`web/public/legal/delete-account.html`). Public once hosted; needs a contact email |
| D2, D4 advice and trademark wording | **Done** in both apps: under Money Coach, and at the end of Account |
| D3 licences | **Done** in both apps: Account → Licences |

**Missed on 19 December:** DPA s.31(5) says an impact assessment report must be submitted **60 days before processing starts**. Under regulation 52(3), if the Commissioner doesn't reply within 60 days, processing may start. Allow about two months between sending it and opening accounts to the public.

**New, from the breach plan:** there's no way yet to tell all users something important, such as a breach. The accounts have no email address, so this needs a notice inside the apps.

Still open: A7, A8, B3, B4, C1, C4, D6, and the [brackets] in every draft.

## 2. What the app collects

| Data | Where it goes | When |
|---|---|---|
| Income, bills, loans, purchases, notes, goals | Stays on the device | Always |
| The same records, plus first name | MySalio's server | Only with an account |
| Username, hashed password, hashed recovery code, device names | MySalio's server | Only with an account |
| Phone number, hashed sign-in code | Server, and Africa's Talking for the SMS | Phone accounts only |
| Push token | Server, and Google Firebase | Android, signed in |
| Speech | The phone's or browser's speech service (often Google). MySalio keeps no recording | When "Say it" is used |
| IP address, browser | The `sessions` table exists for it; hosting logs may hold it too | Once hosted |
| Random ID, date, plan, version | Visitor counter | Never at present: only the old one-file app has the code, and its address is empty |

Under section 2 of the Data Protection Act, "sensitive personal data" does not list financial data, but it does list **property details, health status, belief, marital status and family details**. Purchase notes and bill names ("school fees for…", "clinic", "tithe") can reveal these, so treat the synced budget as possibly sensitive.

## 3. Findings

### A. Before anyone else's data reaches a hosted server

| # | Finding | Evidence | Rule | What to do |
|---|---|---|---|---|
| A1 | **No privacy policy** | None in either app, the backend or the repo | DPA s.29; General Regulations reg. 23 | Publish one at a public web address, and link it in both apps |
| A2 | **Nothing is explained at sign-up** | `AccountAuth.kt` and `Account.tsx` ask for a username and password only | DPA s.29: tell people *before* collecting what, why, who receives it, their rights and your contacts | Add a short notice and policy link above "Create account" |
| A3 | **No recorded consent** | `register` in `PasswordController.php` stores no consent or policy version | DPA s.30 and s.32 (you must prove consent); s.49 (consent to process sensitive data abroad) | Add an unticked box, and save the date and policy version |
| A4 | **"Deletes… on all your devices" is untrue** | Other devices only lose their sign-in (`tokenRevoked` in `store.ts` and `Store.kt`); their copy of the budget stays | Consumer Protection Act s.12 (false representation); DPA s.25(b) | Wipe other devices when the account is gone, or correct the sentence |
| A5 | **No child rule** | No age question or statement | DPA s.33: a child's data needs a parent's consent and an age check | Make it 18+, say so in the terms, and add a confirmation at sign-up |
| A6 | **No impact assessment, retention schedule or breach plan** | None in `docs/`. Only SMS codes are cleaned up on a schedule (`routes/console.php`); expired sign-ins, reset codes and abandoned accounts have no rule | DPA s.31, s.43 (tell the Commissioner **within 72 hours**); regs 19 and 49 | Write three short documents, and schedule the clean-ups |
| A7 | **Data leaves Kenya without paperwork** | Firebase is Google's; the host isn't chosen | DPA s.48–49; reg. 24 (written contract with each processor) | Accept and keep the data processing terms of Google, Africa's Talking and the host; name them in the policy |
| A8 | **ODPC registration undecided** | No record of registration | DPA s.18; Registration Regulations reg. 13 | See section 5, question 1 |

On A7: no rule found requires a budgeting app to be hosted in Kenya. Regulation 26's local-server rule covers state functions, elections, basic education and health care.

On A8: the exemption needs revenue below KES 5 million **and** fewer than 10 employees. It is lost if you process data for the "provision of financial services" (Third Schedule, item 8). Registration costs **KES 4,000**, then KES 2,000 every two years. At that price, registering is safer than arguing about it.

### B. Before Google Play

| # | Finding | Rule | What to do |
|---|---|---|---|
| B1 | No privacy policy link in the app or for the Play Console | [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311): needed in both places, public, not a PDF | Same page as A1 |
| B2 | No web page for deleting an account | [Account deletion](https://support.google.com/googleplay/android-developer/answer/13327111): in the app **and** through a web link | The web app can delete once hosted; give it a direct, public page |
| B3 | Data safety form and Financial features declaration not done | [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469), [Financial features](https://support.google.com/googleplay/android-developer/answer/13849271): every published app | Fill in from section 2. "Financial advice" is one of the listed features, so decide how to describe the Money Coach |
| B4 | No release-signed build | The current APK is a debug build | Signed, https-only release build |

A personal developer account opened after 13 November 2023 also needs [12 testers for 14 days](https://support.google.com/googleplay/android-developer/answer/14151465) first.

### C. Before taking payments

| # | Finding | Evidence | Rule | What to do |
|---|---|---|---|---|
| C1 | **M-Pesa for Premium may break Play's rules** | `Premium.kt:180` says "M-Pesa · opens at launch" | [Payments policy](https://support.google.com/googleplay/android-developer/answer/9858738): in-app features need Google Play's billing; financial management software is an example it gives. No exception for Kenya was found | On Play, use Play billing. M-Pesa can be used on the web |
| C2 | No terms of service, refund rule or seller details | None found | Consumer Protection Act s.31–33: show the terms, let people accept or correct, give a copy; otherwise they can cancel | Write terms, and email or show a receipt with them |
| C3 | Renewal isn't explained | "cancel anytime" appears, but not whether it renews or how to cancel | [Subscriptions policy](https://support.google.com/googleplay/android-developer/answer/9900533): price, period, auto-renewal, how the trial converts, easy online cancelling | State it beside the button, and add a cancel screen |
| C4 | No registered business or tax setup on record | Not visible from the code | KRA: income tax, invoicing, VAT | Register a business name or company and ask a tax adviser. Secondary sources put the VAT threshold at KES 5 million turnover and disagree on eTIMS for small sellers |

### D. Fix soon

| # | Finding | Evidence | What to do |
|---|---|---|---|
| D1 | **The web app promises "backup and export" but has neither** | `web/src/screens/Premium.tsx:36`; no export code in `web/src`. The server's `/me/export` works but no app calls it | Add a "Download my data" button. It also answers the right of access (7 days, free: reg. 9) |
| D2 | Money Coach has no "not financial advice" line | It says "You decide what to try", but also advises on loans and Fuliza (`Coach.kt:198`) | Add: "General budgeting ideas, not financial advice" |
| D3 | Font licences are packed in the app but can't be seen | `assets/licenses/` is never opened | Add a "Licences" row, including the open-source libraries |
| D4 | M-Pesa, Fuliza and M-Shwari are other companies' names | Payment and loan labels | Plain labels are low risk. Add "not affiliated with Safaricom", and never use their logos without permission |
| D5 | No licence file in the repo | Repo root (the GitHub repo is private) | Nothing needed while it stays private. Before making it public, add a licence or "All rights reserved" |
| D6 | The name "MySalio" hasn't been checked | Not searched in this audit | Search at KIPI and the Business Registration Service before spending on branding |

## 4. Already in good shape

1. The app works without an account, and data then stays on the device (data minimisation).
2. Accounts can be deleted inside both apps, and the server erases the records, sign-ins, codes and push tokens at once.
3. The server can export everything it holds about a person.
4. Passwords, recovery codes and SMS codes are stored hashed. Sign-ins expire after 90 days.
5. Few Android permissions: no contacts, SMS, location or microphone.
6. Android cloud backup is off.
7. The voice button says that the internet may be used and that no recording is kept.
8. No advertising or analytics code was found in the apps.
9. Nothing in the app lends, holds or moves money. The Central Bank licence rule that Google cites for Kenya is for digital lenders.

## 5. Questions for an advocate

1. **Is a budgeting app "provision of financial services"** for ODPC registration? Nothing read defines it.
2. **Who owns MySalio?** Copyright Act s.31 gives an employer the copyright in work made in the course of employment, unless there's an agreement otherwise. This project sits in a work OneDrive folder on what looks like a work computer. If you're employed, check your contract and consider a short written confirmation from your employer **before launch**, and move the project to your own storage.
3. Does the internet-agreement part of the Consumer Protection Act apply at KES 199 a month? It may only start above a set amount, which wasn't found.
4. Does the Money Coach need any licence if it ever names specific financial products? It doesn't today.
5. Are the consent wording and transfer safeguards enough once the host is chosen?

## 6. Penalties

- Data Commissioner: up to KES 5 million or 1% of the previous year's turnover, **whichever is lower** (DPA s.63).
- Courts, for offences with no penalty of their own: up to KES 3 million, 10 years in prison, or both (DPA s.73).
- Google: rejection or removal from Play.

## 7. Not checked

- Amendments after 2022, the Computer Misuse and Cybercrimes Act, and tax law at source.
- Whether Play billing has a Kenya exception: none on the pages read, but Google's country list wasn't opened.
- Apple's rules (there is no App Store app) and the law of any other country.
- Trademark and business-name registers.
- Whether the app's behaviour matches the code here: this audit read code and did not run the apps.

## 8. Sources

- [Data Protection Act, 2019](https://kenyalaw.org/akn/ke/act/2019/24/eng@2022-12-31)
- [Data Protection (General) Regulations, 2021](https://kenyalaw.org/akn/ke/act/ln/2021/263/eng@2022-12-31)
- [Data Protection (Registration) Regulations, 2021](https://kenyalaw.org/akn/ke/act/ln/2021/265/eng@2022-12-31)
- [Consumer Protection Act, 2012](https://kenyalaw.org/akn/ke/act/2012/46/eng@2022-12-31)
- [Copyright Act, 2001](https://kenyalaw.org/akn/ke/act/2001/12/eng@2022-12-31)
- Google Play pages: linked in section 3
- Tax (secondary only): [VATabout](https://vatabout.com/kenya-16-vat-digital-payment-services), [Lookuptax](https://lookuptax.com/docs/country/kenya-vat-guidelines-indirect-tax)
