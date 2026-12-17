/* The year in review, worked out as in the Android app's Reviews.year / yearToShow. */
import { budgetMonthOf, compute, type MonthView } from './budget'
import { live, setting, str, type Snapshot } from './store'

export interface MonthRow {
  ym: string
  c: MonthView
  spent: number
  /** That month's money for spending (income − bills − savings); 0 without a plan. */
  plan: number
}

export interface Year {
  y: string
  rows: MonthRow[]
  spent: number
  income: number
  saved: number
  bills: number
  unplanned: number
  /** What finished, planned months had left (negative: over). */
  leftOver: number
  byCat: Record<string, number>
  planned: MonthRow[]
  running: boolean
  within: number
  txCount: number
  partial: boolean
}

const pool = (c: MonthView) => Math.max(0, c.income - c.fixedTotal - c.saveTotal)

export function year(s: Snapshot, today: string, y: string): Year {
  const sd = setting(s, 'start_day')
  const startDay = typeof sd === 'number' ? sd : 1
  const yms = Array.from({ length: 12 }, (_, i) => `${y}-${String(i + 1).padStart(2, '0')}`)
  const v = compute(s, today, yms)
  const cur = v.currentMonth
  const txByMonth: Record<string, number> = {}
  for (const t of live(s, 'transactions')) {
    const d = str(t, 'date')
    if (d) txByMonth[budgetMonthOf(d, startDay)] = (txByMonth[budgetMonthOf(d, startDay)] ?? 0) + 1
  }
  const rows: MonthRow[] = yms
    .filter((ym) => ym <= cur)
    .flatMap((ym) => {
      const c = v.months[ym]
      if (!c || (!c.hasPlan && !txByMonth[ym])) return []
      return [{ ym, c, spent: c.spent, plan: c.hasPlan ? pool(c) : 0 }]
    })
  // Only finished months get a verdict: the running month's unspent money isn't "left over" yet
  const planned = rows.filter((r) => r.c.hasPlan && r.ym < cur)
  const byCat: Record<string, number> = {}
  for (const r of rows) for (const [k, n] of Object.entries(r.c.byCat)) byCat[k] = (byCat[k] ?? 0) + n
  const sum = (f: (r: MonthRow) => number, list = rows) => list.reduce((a, r) => a + f(r), 0)
  return {
    y, rows, byCat, planned,
    spent: sum((r) => r.spent),
    income: sum((r) => (r.c.hasPlan ? r.c.income : 0)),
    saved: sum((r) => (r.c.hasPlan ? r.c.saveTotal : 0)),
    bills: sum((r) => (r.c.hasPlan ? r.c.fixedTotal : 0)),
    unplanned: sum((r) => r.c.unplanned),
    leftOver: sum((r) => r.c.spendable, planned),
    running: rows.some((r) => r.ym === cur && r.c.hasPlan),
    within: planned.filter((r) => r.c.spendable >= 0).length,
    txCount: sum((r) => txByMonth[r.ym] ?? 0),
    partial: y === cur.slice(0, 4),
  }
}

/** Years with anything in them, newest first. */
export function yearsOf(s: Snapshot): string[] {
  const ys = new Set<string>()
  for (const t of live(s, 'transactions')) {
    const d = str(t, 'date')
    if (d) ys.add(d.slice(0, 4))
  }
  for (const m of live(s, 'months')) ys.add(m.id.slice(0, 4))
  return [...ys].sort().reverse()
}

/** Through January, last year's review if there's anything in it and it hasn't been seen in this browser. */
export function yearToShow(s: Snapshot, today: string, seen: string | null): string | null {
  if (today.slice(5, 7) !== '01') return null
  const y = String(Number(today.slice(0, 4)) - 1)
  return seen !== y && yearsOf(s).includes(y) ? y : null
}
