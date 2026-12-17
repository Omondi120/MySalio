/* The week in review, worked out as in the Android app's Reviews.week / weekToShow. */
import { budgetMonthOf, compute, dateAdd, type MonthView } from './budget'
import { sum, txOf, weekStart, type Tx } from './insights'
import { setting, type Snapshot } from './store'

export interface Day {
  date: string
  spent: number
  /** That month's money for spending shared evenly over its days (0 without a plan). */
  plan: number
  /** The day's guide, as Home showed it that morning. */
  guide: number
  over: boolean
}

export interface Week {
  mon: string
  end: string
  days: Day[]
  plan: number
  spent: number
  byCat: Record<string, number>
  unplanned: number
  /** Days within that day's guide, of the days with a plan. */
  within: number
  planned: number
  prev: number
  hasPrev: boolean
  over: boolean
}

const pool = (c: MonthView) => Math.max(0, c.income - c.fixedTotal - c.saveTotal)

export function week(s: Snapshot, today: string, mon: string): Week {
  const sd = setting(s, 'start_day')
  const startDay = typeof sd === 'number' ? sd : 1
  const dates = Array.from({ length: 7 }, (_, i) => dateAdd(mon, i))
  const end = dates[6]
  const yms = [...new Set(dates.map((d) => budgetMonthOf(d, startDay)))]
  const v = compute(s, today, yms)
  const all = txOf(s)
  const tx = all.filter((t) => t.date >= mon && t.date <= end)
  const unplannedIds = new Set(yms.flatMap((ym) => v.months[ym]?.unplannedTx ?? []))
  const days: Day[] = dates.map((d) => {
    const c = v.months[budgetMonthOf(d, startDay)]
    const plan = c?.hasPlan ? pool(c) / c.days : 0
    const guide = c?.guides[d] ?? 0
    const spent = sum(tx.filter((t) => t.date === d))
    return { date: d, spent, plan, guide, over: plan > 0 && spent > guide }
  })
  const byCat: Record<string, number> = {}
  for (const t of tx) byCat[t.catId] = (byCat[t.catId] ?? 0) + t.amount
  const prevTx = all.filter((t) => t.date >= dateAdd(mon, -7) && t.date < mon)
  const plan = days.reduce((a, d) => a + d.plan, 0)
  const spent = sum(tx)
  return {
    mon, end, days, plan, spent, byCat,
    unplanned: sum(tx.filter((t: Tx) => unplannedIds.has(t.id))),
    within: days.filter((d) => d.plan > 0 && d.spent <= d.guide).length,
    planned: days.filter((d) => d.plan > 0).length,
    prev: sum(prevTx),
    hasPrev: prevTx.length > 0,
    over: plan > 0 && spent > plan,
  }
}

/** The Monday of last week (Mon–Sun): what "Last week" opens. */
export const lastWeek = (today: string): string => dateAdd(weekStart(today), -7)

/** Monday to Wednesday, last week's review if it had spending and hasn't been seen in this browser. */
export function weekToShow(s: Snapshot, today: string, seen: string | null): string | null {
  const mon = weekStart(today)
  if (today > dateAdd(mon, 2)) return null
  const last = dateAdd(mon, -7)
  if (seen === last) return null
  return txOf(s).some((t) => t.date >= last && t.date < mon) ? last : null
}
