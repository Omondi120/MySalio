/*
 * Test data: a made-up year for Isaya, January 2026 up to [today], the same records as Android's Sample.kt ("Try it
 * with test data"). December is the one-file app's sample month, unchanged; the other months follow the same everyday
 * pattern with amounts that vary from month to month. Never future-dated, and nothing in it is waiting to sync.
 * Loaded from Home's "Try it with test data" (only while signed out and empty), and used by the tests and speed tests.
 */
import { seed } from './defaults'
import type { Col, Fields, Snapshot } from './store'

const YEAR = '2026'

/** [day, category, amount, method, note]: December's rows. */
const ROWS: [number, string, number, string, string][] = [
  [1, 'transport', 500, 'M-Pesa', 'Matatu fare, week 1'], [1, 'airtime', 500, 'M-Pesa', 'Monthly data bundle'],
  [2, 'food', 1000, 'Bank', 'Supermarket'], [3, 'household', 450, 'M-Pesa', 'Soap & tissue'],
  [4, 'food', 150, 'Cash', 'Lunch'], [5, 'food', 200, 'Cash', 'Mama mboga'], [5, 'airtime', 300, 'M-Pesa', 'Data top-up'],
  [6, 'transport', 100, 'Cash', 'Boda'],
  [6, 'entertainment', 600, 'M-Pesa', 'Movie night'], [7, 'health', 650, 'M-Pesa', 'Pharmacy'],
  [8, 'transport', 500, 'M-Pesa', 'Matatu fare, week 2'], [9, 'food', 900, 'Bank', 'Supermarket'],
  [10, 'personal', 300, 'Cash', 'Haircut'], [10, 'family', 1000, 'M-Pesa', 'Sent to mum'],
  [11, 'food', 150, 'Cash', 'Lunch'], [11, 'airtime', 350, 'M-Pesa', 'Data bundle'], [12, 'food', 250, 'Cash', 'Mama mboga'],
  [13, 'transport', 150, 'Cash', 'Boda'],
  [15, 'transport', 500, 'M-Pesa', 'Matatu fare, week 3'], [15, 'airtime', 300, 'M-Pesa', 'Data top-up'],
  [16, 'food', 1100, 'Bank', 'Supermarket'], [17, 'household', 450, 'M-Pesa', 'Cleaning supplies'],
  [18, 'food', 200, 'Cash', 'Lunch'], [19, 'food', 200, 'Cash', 'Mama mboga'], [20, 'transport', 150, 'Cash', 'Boda'],
  [22, 'transport', 500, 'M-Pesa', 'Matatu fare, week 4'],
  [22, 'airtime', 200, 'M-Pesa', 'Airtime'], [23, 'food', 1300, 'Bank', 'Christmas shopping'],
  [24, 'transport', 900, 'M-Pesa', 'Fare upcountry'], [25, 'entertainment', 1200, 'Cash', 'Christmas outing'],
  [26, 'food', 250, 'Cash', 'Mama mboga'], [27, 'personal', 200, 'M-Pesa', 'Toiletries'],
  [29, 'transport', 500, 'M-Pesa', 'Matatu fare, week 5'], [30, 'food', 600, 'Bank', 'Supermarket'],
]

/** The same plan each month: [type, name, amount, category]. */
const LINES: [string, string | null, number, string | null][] = [
  ['fixed', 'Rent', 9000, null], ['fixed', 'Electricity & water', 1500, null],
  ['spend', null, 7000, 'food'], ['spend', null, 3500, 'transport'],
  ['spend', null, 1000, 'airtime'], ['spend', null, 1500, 'household'],
  ['spend', null, 800, 'personal'], ['save', 'Emergency fund', 3000, null],
]

const DAYS = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31] // 2026 is not a leap year

const noteFor = (month: number, note: string): string =>
  month === 12 ? note : note === 'Christmas shopping' ? 'Supermarket' : note === 'Christmas outing' ? 'Outing with friends' : note

/** Month-to-month variety without randomness: 85–115% of December's amount, in KES 50 steps (at least 50). */
export function vary(amount: number, month: number, row: number): number {
  if (month === 12) return amount
  const pct = 85 + ((month * 7 + row * 13) % 31)
  return Math.max(50, Math.floor((amount * pct + 2500) / 5000) * 50)
}

/** The sample year up to [today], stamped [now]. Keeps [keep]'s language choice. */
export function sample(today: string, now: number, keep?: Snapshot): Snapshot {
  const s = seed()
  for (const r of Object.values(s.data.categories ?? {})) r.dirty = false
  const add = (col: Col, id: string, fields: Fields) => {
    s.data[col] = { ...(s.data[col] ?? {}), [id]: { id, updatedAt: now, deleted: false, fields, dirty: false } }
  }
  const cur = today.slice(0, 7)
  for (let month = 1; month <= 12; month++) {
    const ym = `${YEAR}-${String(month).padStart(2, '0')}`
    if (ym > cur) break
    const past = ym < cur
    add('months', ym, { ym, income: month >= 7 ? 30000 : 28000 }) // a pay rise in July
    LINES.forEach(([type, name, amount, cat], i) => {
      // Bills of past months are paid; this month only the rent so far
      const paid = type === 'fixed' && (past || i === 0)
      add('budget_lines', `sample-${ym}-l${i}`, {
        ym, type, name, amount, paid, cat_id: cat, goal_id: type === 'save' ? 'sample-g-emerg' : null, position: i,
      })
    })
    ROWS.forEach(([day, cat, amount, method, note], i) => {
      if (day > DAYS[month - 1]) return
      const date = `${ym}-${String(day).padStart(2, '0')}`
      if (date <= today) add('transactions', `sample-${ym}-t${i}`, { date, amount: vary(amount, month, i), cat_id: cat, method, note: noteFor(month, note) })
    })
    const gig = `${ym}-10` // a side gig in March and August
    if ((month === 3 || month === 8) && gig <= today) add('extra_incomes', `sample-${ym}-x`, { ym, amount: 2500, note: 'Side gig', date: gig })
  }
  add('goals', 'sample-g-emerg', { name: 'Emergency fund', target: 80000, start: 15000, by_ym: '2027-12' })
  if ('2026-06-05' <= today) add('goal_moves', 'sample-gm0', { goal_id: 'sample-g-emerg', date: '2026-06-05', amount: 2000, note: 'Chama payout' })
  if ('2026-12-05' <= today) add('goal_moves', 'sample-gm1', { goal_id: 'sample-g-emerg', date: '2026-12-05', amount: 2000, note: 'Chama payout' })
  add('settings', 'name', { value: 'Isaya' })
  add('settings', 'last_method', { value: 'M-Pesa' })
  const lang = keep?.data.settings?.lang
  if (lang && !lang.deleted) add('settings', 'lang', lang.fields)
  s.meta = { ...s.meta, sample: true }
  return s
}
