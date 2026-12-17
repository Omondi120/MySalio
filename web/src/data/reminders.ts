import { kes, monthName } from '../app/format'
import { L, days } from '../app/lang'
import { compute, dateAdd } from './budget'
import { bool, get, live, num, str, type Snapshot } from './store'

/*
 * What the morning reminders say: the Android app's ReminderRules, same rules and the same test numbers
 * (reminders.test.ts / RemindersTest.kt). Worked out from the budget alone, nothing is sent anywhere.
 *  - Daily: today's Safe to spend, the number Home shows.
 *  - Bills: unpaid bills due today or tomorrow.
 *  - On payday, a month with no plan yet gets one nudge; other days stay quiet.
 */
export interface Note {
  id: 'daily' | 'bills'
  title: string
  body: string
}

export function dailyNote(s: Snapshot, today: string): Note | null {
  const v = compute(s, today)
  const ym = v.currentMonth
  const c = v.months[ym]
  const firstDay = c.start === today
  const planned = get(s, 'months', ym) != null || live(s, 'budget_lines').some((r) => str(r, 'ym') === ym)
  if (!planned) {
    return firstDay
      ? {
          id: 'daily',
          title: L(`Payday: plan ${monthName(ym)}`, `Siku ya mshahara: panga ${monthName(ym)}`),
          body: L("Three quick questions and MySalio works out what's safe to spend each day.",
            'Maswali matatu mafupi na MySalio itakokotoa unachoweza kutumia kwa usalama kila siku.'),
        }
      : null
  }
  const left = L(`Left for ${days(c.daysLeft)}: ${kes(c.spendable)}.`, `Kimebaki kwa ${days(c.daysLeft)}: ${kes(c.spendable)}.`)
  if (c.spendable < 0) {
    return {
      id: 'daily',
      title: L(`Over this month by ${kes(-c.spendable)}`, `Umezidi mwezi huu kwa ${kes(-c.spendable)}`),
      body: L(`Payday is in ${days(c.daysLeft)}. Holding off on extras until then keeps it from growing.`,
        `Mshahara ni baada ya ${days(c.daysLeft)}. Kuacha matumizi ya ziada hadi hapo kutazuia isiongezeke.`),
    }
  }
  if (c.safeToday < 1) {
    return {
      id: 'daily',
      title: L('Nothing safe to spend today', 'Hakuna cha kutumia kwa usalama leo'),
      body: L(`Bills and savings take what's left. ${left}`, `Bili na akiba zinachukua kilichobaki. ${left}`),
    }
  }
  if (firstDay) {
    return {
      id: 'daily',
      title: L(`New month: ${kes(c.safeToday)} a day is safe to spend`, `Mwezi mpya: ${kes(c.safeToday)} kwa siku ni salama kutumia`),
      body: left,
    }
  }
  return { id: 'daily', title: L(`Safe to spend today: ${kes(c.safeToday)}`, `Salama kutumia leo: ${kes(c.safeToday)}`), body: left }
}

/** Does a bill due on day [due] fall on [date]? A day past the month's length means its last day (31 → 30). */
function falls(due: number, date: string): boolean {
  const [y, m, d] = date.split('-').map(Number)
  const length = new Date(Date.UTC(y, m, 0)).getUTCDate()
  return Math.min(due, length) === d
}

export function billsNote(s: Snapshot, today: string): Note | null {
  const v = compute(s, today)
  const ym = v.currentMonth
  const end = v.months[ym].end
  const tomorrow = dateAdd(today, 1)
  const soon = live(s, 'budget_lines')
    .filter((b) => str(b, 'ym') === ym && str(b, 'type') === 'fixed' && !bool(b, 'paid'))
    .flatMap((b) => {
      const due = num(b, 'due')
      const owed = (num(b, 'amount') ?? 0) - (num(b, 'paid_amt') ?? 0)
      if (due == null || owed <= 0) return []
      if (falls(due, today)) return [{ name: str(b, 'name') ?? L('Bill', 'Bili'), owed, n: 0, pos: num(b, 'position') ?? 0 }]
      if (tomorrow <= end && falls(due, tomorrow)) return [{ name: str(b, 'name') ?? L('Bill', 'Bili'), owed, n: 1, pos: num(b, 'position') ?? 0 }]
      return []
    })
    .sort((a, b) => a.n - b.n || a.pos - b.pos)
  if (soon.length === 0) return null
  const when = (n: number) => (n === 0 ? L('today', 'leo') : L('tomorrow', 'kesho'))
  if (soon.length === 1) {
    const b = soon[0]
    return {
      id: 'bills',
      title: L(`${b.name} is due ${when(b.n)}`, `${b.name} inalipwa ${when(b.n)}`),
      body: L(`${kes(b.owed)}. Open MySalio to mark it paid.`, `${kes(b.owed)}. Fungua MySalio uweke kuwa imelipwa.`),
    }
  }
  const total = soon.reduce((a, b) => a + b.owed, 0)
  return {
    id: 'bills',
    title: L(`${soon.length} bills due soon: ${kes(total)}`, `Bili ${soon.length} zinakaribia: ${kes(total)}`),
    body: soon.map((b) => `${b.name} · ${kes(b.owed)} · ${when(b.n)}`).join('\n'),
  }
}
