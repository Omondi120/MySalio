import { L } from '../app/lang'
import { bool, live, num, str, type Snapshot } from './store'

/** Unpaid bills falling due on [today] (a day past the month's length means its last day, as everywhere). */
export function billsDue(s: Snapshot, ym: string, today: string): string[] {
  const [y, m, d] = today.split('-').map(Number)
  const length = new Date(Date.UTC(y, m, 0)).getUTCDate()
  return live(s, 'budget_lines')
    .filter((b) => str(b, 'ym') === ym && str(b, 'type') === 'fixed' && !bool(b, 'paid'))
    .filter((b) => {
      const due = num(b, 'due')
      return due != null && Math.min(due, length) === d
    })
    .map((b) => str(b, 'name') ?? L('Bill', 'Bili'))
}

/** What Home knows about the person's day, for the line under the greeting. */
export interface Day {
  hour: number
  today: string
  hasPlan: boolean
  /** Today is the first day of the budget month (payday). */
  firstDay: boolean
  daysLeft: number
  spentToday: number
  safeToday: number
  spendable: number
  /** Names of unpaid bills that fall due today. */
  billsToday: string[]
}

/**
 * A short, personal line under Home's greeting: whatever matters most about today, said kindly. The first rule that
 * fits wins: no plan, payday, last day, a bill due today, a tight month, over today's amount, how the evening went,
 * the weekend, and otherwise a line for the time of day. The Android app's HomeLine.kt says the same.
 */
export function homeLine(d: Day): string {
  const evening = d.hour >= 17 || d.hour < 5
  if (!d.hasPlan) return L("Let's plan this month together. It takes a minute.", 'Tupange mwezi huu pamoja. Inachukua dakika moja.')
  if (d.firstDay) return L('Payday! A fresh month starts today.', 'Siku ya mshahara! Mwezi mpya unaanza leo.')
  if (d.daysLeft === 1) return L('Last day of the month: payday is tomorrow.', 'Siku ya mwisho ya mwezi: mshahara ni kesho.')
  if (d.billsToday.length === 1) return L(`${d.billsToday[0]} is due today.`, `${d.billsToday[0]} inalipwa leo.`)
  if (d.billsToday.length > 1) return L(`${d.billsToday.length} bills are due today.`, `Bili ${d.billsToday.length} zinalipwa leo.`)
  if (d.spendable < 0) return L('A tight month. Every shilling you hold back helps.', 'Mwezi mgumu. Kila shilingi unayobakiza inasaidia.')
  if (d.safeToday < 0) return L("Today's gone over. Tomorrow is a fresh start.", 'Leo umezidi. Kesho ni mwanzo mpya.')
  if (evening && d.spentToday === 0) return L('Nothing spent today. Well done.', 'Hujatumia chochote leo. Hongera.')
  if (evening) return L("You stayed within today's amount. Well done.", 'Umebaki ndani ya kiasi cha leo. Hongera.')
  const weekday = new Date(`${d.today}T00:00:00Z`).getUTCDay()
  if (weekday === 0 || weekday === 6) return L('Enjoy your weekend.', 'Furahia wikendi yako.')
  if (d.hour >= 12) return L("Here's how today is going.", 'Hivi ndivyo leo inavyoendelea.')
  return L("Here's what you can spend today.", 'Hiki ndicho unachoweza kutumia leo.')
}
