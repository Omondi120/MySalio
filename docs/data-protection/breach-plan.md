# Data breach plan

**Draft, 31 December 2026.** Based on section 43 of the Data Protection Act, 2019 and regulations 37 and 38 of the General Regulations, 2021. Have an advocate check it.

**A breach** is when someone who shouldn't have personal data sees or gets it: a stolen database, a leaked backup, a hijacked admin account, one person seeing another's budget.

## Who does what

| Role | Who |
|---|---|
| Leads, and decides | [NAME, PHONE] |
| Stands in | [NAME, PHONE] |
| Host's emergency contact | [CONTACT] |
| Advocate | [NAME, PHONE] |
| Data Commissioner (ODPC) | [www.odpc.go.ke](https://www.odpc.go.ke): find the current breach form now, not on the day |

## Is it reportable?

**Assume yes.** By regulation 37, a breach counts as a real risk of harm when it involves:

- an account name together with a password or code that opens the account, or
- a person's full name or ID number together with data such as **salary, income or debts**, which MySalio budgets contain.

MySalio holds usernames and first names rather than full names, so the second may not strictly apply. Report anyway unless the advocate advises otherwise.

## The first 72 hours

The clock starts when you **become aware**. Write down that time first.

**Hour 0 to 4: stop it**
1. Note the time, who noticed and what they saw.
2. Cut off the way in: take the server offline if needed, change server and database passwords, replace the Firebase and SMS keys.
3. **Copy the logs before changing or wiping anything.** They are the evidence.
4. If passwords or sign-ins may be exposed, sign everyone out (delete all rows in `personal_access_tokens`).

**Hour 4 to 24: understand it**

5. What data, how many people, since when, and is it still going on?
6. Call the advocate and the host.

**By hour 72: report it**

7. Notify the Data Commissioner, even with gaps; the rest can follow in stages (s.43(7)). If late, give the reason (s.43(2)).
8. Tell the people affected in writing as soon as is reasonably practical. MySalio has no email addresses, so this means a notice in the app and on the website. **There is no in-app notice yet: build one before launch.**

A processor (the host, Google, Africa's Talking) should tell you within 48 hours of learning of a breach (s.43(3)). Check each contract says so.

## What the Commissioner's notice must say (regulation 38)

- when and how you became aware
- what you did since, step by step, and why you judged it reportable
- how it happened
- how many people, and which kinds of data
- the harm that could follow
- what you have done or will do to limit the harm and fix the cause
- how the people affected are being told and can protect themselves; if you won't tell them, why
- who to contact

## Message to the people affected

> **Important: your MySalio data**
>
> On [DATE] we learned that [WHAT HAPPENED]. It involved [KINDS OF DATA].
>
> What we have done: [ACTIONS].
>
> What you should do: change your MySalio password, and change it anywhere else you used the same one. Be careful with calls or messages that mention your money. **We will never ask for your password, M-Pesa PIN or a code.**
>
> Questions: [PRIVACY EMAIL]. You can also contact the Office of the Data Protection Commissioner.

Prepare a Kiswahili version at the same time.

## Afterwards

Fix the cause, update the [impact assessment](impact-assessment.md), and record it here. The law requires the facts, effects and action taken (s.43(8)), even for small breaches.

| Date and time known | Facts | Effects | Action taken | Reported on |
|---|---|---|---|---|
| | | | | |

**Practise once before launch:** pretend the database leaked, and time how long steps 1 to 7 take.
