/*
 * The figures behind Insights: which purchases a period covers, the spending trend, the headline finding and the
 * month summary. Plain functions over the core's month figures (budget.ts), so they're easy to test. Same rules as the
 * old one-file app's Insights.
 */
import { budgetMonthOf, dateAdd, ymAdd, type BudgetView, type MonthView } from './budget'
import { bool, live, num, str, type Snapshot } from './store'
import { L } from '../app/lang'

export type Period = 'today' | 'yesterday' | 'week' | 'month' | 'custom'
export type Range = [from: string, to: string]

export interface Tx {
  id: string
  date: string
  amount: number
  catId: string
  method: string | null
  note: string | null
}

export function txOf(snap: Snapshot): Tx[] {
  return live(snap, 'transactions')
    .filter((r) => str(r, 'date') != null)
    .map((r) => ({
      id: r.id,
      date: str(r, 'date')!,
      amount: num(r, 'amount') ?? 0,
      catId: str(r, 'cat_id') ?? 'other',
      method: str(r, 'method') ?? null,
      note: str(r, 'note') ?? null,
    }))
}

const utc = (d: string) => Date.UTC(Number(d.slice(0, 4)), Number(d.slice(5, 7)) - 1, Number(d.slice(8, 10)))
/** Days from a to b, both included ("2026-12-01".."2026-12-03" = 3). */
export const daysBetween = (a: string, b: string): number => Math.round((utc(b) - utc(a)) / 864e5) + 1
/** Weeks run Monday to Sunday. */
export const weekStart = (d: string): string => dateAdd(d, -((new Date(utc(d)).getUTCDay() + 6) % 7))
export const sum = (tx: Tx[]): number => tx.reduce((s, t) => s + t.amount, 0)

/**
 * The dates a period covers, or null when it's the whole viewed month. Today, Yesterday and This week only apply to
 * the current month; a custom range applies from any month.
 */
export function periodRange(period: Period, custom: Range | null, ym: string, cur: string, today: string): Range | null {
  if (period === 'custom' && custom) return custom
  if (period === 'month' || period === 'custom' || ym !== cur) return null
  if (period === 'today') return [today, today]
  if (period === 'yesterday') return [dateAdd(today, -1), dateAdd(today, -1)]
  return [weekStart(today), today]
}

/** Every budget month a range touches (the core needs each one to judge which purchases were unplanned). */
export function monthsIn(range: Range | null, startDay: number): string[] {
  if (!range) return []
  const out: string[] = []
  const last = budgetMonthOf(range[1], startDay)
  for (let ym = budgetMonthOf(range[0], startDay); ym <= last && out.length < 60; ym = ymAdd(ym, 1)) out.push(ym)
  return out
}

/** How far into a month we are: today's day number in the current month, all of a past month, none of a future one. */
export const daysGone = (m: MonthView, cur: string, today: string): number =>
  m.ym === cur ? daysBetween(m.start, today) : m.ym < cur ? m.days : 0

/** The spending a period covers. Unplanned is judged by each purchase's own month plan. */
export interface Scope {
  monthly: boolean
  range: Range | null
  tx: Tx[]
  spent: number
  unplanned: number
  byCat: Record<string, number>
  isUnplanned: (t: Tx) => boolean
  /** Days counted for per-day figures (only up to today). */
  days: number
}

export function scopeOf(view: BudgetView, all: Tx[], ym: string, range: Range | null, today: string): Scope {
  const unplannedIds = new Set<string>()
  for (const m of Object.values(view.months)) m.unplannedTx.forEach((id) => unplannedIds.add(id))
  const isUnplanned = (t: Tx) => unplannedIds.has(t.id)
  const tx = range
    ? all.filter((t) => t.date >= range[0] && t.date <= range[1])
    : all.filter((t) => budgetMonthOf(t.date, view.startDay) === ym)
  const byCat: Record<string, number> = {}
  for (const t of tx) byCat[t.catId] = (byCat[t.catId] ?? 0) + t.amount
  const m = view.months[ym]
  const days = range ? Math.max(1, daysBetween(range[0], range[1] < today ? range[1] : today)) : daysGone(m, view.currentMonth, today)
  return {
    monthly: !range,
    range,
    tx,
    spent: sum(tx),
    unplanned: sum(tx.filter(isUnplanned)),
    byCat,
    isUnplanned,
    days,
  }
}

/** The month's spending day by day against its plan, for the trend chart. Index 1 = the month's first day. */
export interface Trend {
  ym: string
  D: number
  dayN: number
  /** Money for day-to-day spending: income − bills − savings. */
  pot: number
  hasPlan: boolean
  dates: string[]
  byDay: number[]
  cum: number[]
  guide: number[]
}

export function trendOf(m: MonthView, all: Tx[], cur: string, today: string): Trend {
  const D = m.days
  const dates = [''], byDay = [0], cum = [0], guide = [0]
  for (let d = 1; d <= D; d++) {
    dates[d] = dateAdd(m.start, d - 1)
    byDay[d] = 0
    guide[d] = m.guides[dates[d]] ?? 0
  }
  for (const t of all) if (t.date >= m.start && t.date <= m.end) byDay[daysBetween(m.start, t.date)] += t.amount
  for (let d = 1; d <= D; d++) cum[d] = cum[d - 1] + byDay[d]
  const pot = Math.max(0, m.income - m.fixedTotal - m.saveTotal)
  return { ym: m.ym, D, dayN: daysGone(m, cur, today), pot, hasPlan: m.hasPlan && pot > 0, dates, byDay, cum, guide }
}

/** Where the plan says spending should be by day d. */
export const paceBy = (t: Trend, d: number): number => (t.pot * d) / t.D

/** Days within that day's guide, and days over it, up to today. */
export function guideDays(t: Trend): { within: number; over: number; spentDays: number } {
  let over = 0, spentDays = 0
  for (let d = 1; d <= t.dayN; d++) {
    if (t.byDay[d] > 0) spentDays++
    if (t.byDay[d] > t.guide[d]) over++
  }
  return { within: t.dayN - over, over, spentDays }
}

/** The average daily guide over a period's days up to today (what Home showed each of those days). */
export function averageGuide(view: BudgetView, range: Range, today: string): number {
  let total = 0, n = 0
  for (let d = range[0]; d <= range[1] && d <= today; d = dateAdd(d, 1)) {
    const m = view.months[budgetMonthOf(d, view.startDay)]
    total += m?.guides[d] ?? 0
    n++
  }
  return n ? total / n : 0
}

/** A month summary finding: what it says, how it reads, and where tapping it goes. */
export type Tone = 'red' | 'amber' | 'green' | 'info'
export type Go =
  | { to: 'cat'; catId: string }
  | { to: 'unplanned' }
  | { to: 'trend' }
  | { to: 'budget' }
  | { to: 'day'; date: string }
  | { to: 'all' }
export interface Finding {
  tone: Tone
  title: string
  detail: string
  go?: Go
}

type Money = (v: number) => string

/** Everything that stands out in a month, worst first: limits gone over, unplanned spending, pace, bills, highlights. */
export function monthFindings(args: {
  view: BudgetView
  ym: string
  snap: Snapshot
  all: Tx[]
  today: string
  catName: (id: string) => string
  monthName: (ym: string) => string
  dayName: (date: string) => string
  kes: Money
}): Finding[] {
  const { view, ym, snap, all, today, catName, monthName, dayName, kes } = args
  const cur = view.currentMonth
  const c = view.months[ym]
  const isCur = ym === cur
  const t = trendOf(c, all, cur, today)
  const dayN = t.dayN
  const F: Finding[] = []

  for (const x of c.cats.filter((x) => x.pct > 100)) {
    F.push({
      tone: 'red',
      title: L(`${catName(x.catId)} is ${kes(x.spent - x.limit)} over its limit`, `${catName(x.catId)} imezidi kikomo kwa ${kes(x.spent - x.limit)}`),
      detail: L(
        `${kes(x.spent)} spent against ${kes(x.limit)}. Two ways forward: raise the limit, or hold off ${isCur ? `until ${monthName(ymAdd(ym, 1))}` : 'next month'}.`,
        `Umetumia ${kes(x.spent)} dhidi ya kikomo cha ${kes(x.limit)}. Njia mbili: ongeza kikomo, au subiri hadi ${isCur ? monthName(ymAdd(ym, 1)) : 'mwezi ujao'}.`,
      ),
      go: { to: 'cat', catId: x.catId },
    })
  }
  const share = c.spent ? Math.round((c.unplanned / c.spent) * 100) : 0
  if (c.unplanned) {
    F.push({
      tone: share >= 25 ? 'amber' : 'green',
      title: L(`${share}% of spending was unplanned`, `${share}% ya matumizi hayakupangwa`),
      detail: L(
        `${kes(c.unplanned)} went to categories with no limit. Setting a limit for the regular ones makes your plan more accurate.`,
        `${kes(c.unplanned)} yalienda kwenye kategoria zisizo na kikomo. Ukiweka kikomo kwa zile za kawaida, mpango wako utakuwa sahihi zaidi.`,
      ),
      go: { to: 'unplanned' },
    })
  }
  if (c.hasPlan && t.pot > 0 && isCur && dayN) {
    const pace = paceBy(t, dayN), gap = c.spent - pace
    F.push({
      tone: gap > 0 ? 'amber' : 'green',
      title: gap > 0 ? L(`${kes(gap)} over plan pace`, `${kes(gap)} juu ya kasi ya mpango`) : L(`${kes(-gap)} under plan pace`, `${kes(-gap)} chini ya kasi ya mpango`),
      detail:
        L(
          `${kes(c.spent)} spent by ${dayName(t.dates[dayN])}; plan pace by now is ${kes(pace)}. `,
          `Umetumia ${kes(c.spent)} kufikia ${dayName(t.dates[dayN])}; kasi ya mpango hadi sasa ni ${kes(pace)}. `,
        ) +
        (gap > 0
          ? L('Ease off a little and you’re back on pace.', 'Punguza kidogo na utarudi kwenye mpango.')
          : L('Nicely paced so far.', 'Uko sawa hadi sasa.')),
      go: { to: 'trend' },
    })
  }
  const bills = live(snap, 'budget_lines').filter((l) => str(l, 'ym') === ym && str(l, 'type') === 'fixed')
  for (const b of bills) {
    const amount = num(b, 'amount') ?? 0, paidAmt = num(b, 'paid_amt'), name = str(b, 'name') ?? L('A bill', 'Bili')
    // This month's unpaid bills are already reserved and shown on Budget, so only past months list them
    if (!isCur && !bool(b, 'paid')) {
      F.push({
        tone: 'amber',
        title: paidAmt
          ? L(`${name} has ${kes(amount - paidAmt)} left to pay`, `${name}: ${kes(amount - paidAmt)} bado kulipa`)
          : L(`${name} (${kes(amount)}) isn’t marked paid`, `${name} (${kes(amount)}) haijawekwa kama imelipwa`),
        detail: L('It was reserved, so your spendable figure already accounted for it.', 'Ilitengwa, kwa hiyo kiasi chako cha kutumia tayari kiliihesabu.'),
        go: { to: 'budget' },
      })
    }
    if (bool(b, 'paid') && paidAmt != null && paidAmt > amount) {
      F.push({
        tone: 'amber',
        title: L(`${name} came in ${kes(paidAmt - amount)} over plan`, `${name} ilizidi mpango kwa ${kes(paidAmt - amount)}`),
        detail: L(
          `Paid ${kes(paidAmt)} against ${kes(amount)} planned. If it’ll stay at this level, raise it in next month’s plan.`,
          `Ulilipa ${kes(paidAmt)} dhidi ya ${kes(amount)} iliyopangwa. Ikiendelea hivi, iongeze kwenye mpango wa mwezi ujao.`,
        ),
        go: { to: 'budget' },
      })
    }
  }
  const top = Object.entries(c.byCat).sort((a, b) => b[1] - a[1])[0]
  if (top && c.spent) {
    F.push({
      tone: 'info',
      title: L(`${catName(top[0])} is your biggest category`, `${catName(top[0])} ndiyo kategoria yako kubwa zaidi`),
      detail: L(
        `${kes(top[1])}, ${Math.round((top[1] / c.spent) * 100)}% of everything you spent.`,
        `${kes(top[1])}, ${Math.round((top[1] / c.spent) * 100)}% ya yote uliyotumia.`,
      ),
      go: { to: 'cat', catId: top[0] },
    })
  }
  const bigDay = t.byDay.reduce((best, v, d) => (d > 0 && v > (t.byDay[best] ?? 0) ? d : best), 0)
  if (bigDay) {
    F.push({
      tone: 'info',
      title: L(`Biggest day: ${dayName(t.dates[bigDay])}`, `Siku ya matumizi makubwa: ${dayName(t.dates[bigDay])}`),
      detail: L(`${kes(t.byDay[bigDay])} spent that day.`, `Ulitumia ${kes(t.byDay[bigDay])} siku hiyo.`),
      go: { to: 'day', date: t.dates[bigDay] },
    })
  }

  // Compared with last month at the same point
  const prevYm = ymAdd(ym, -1)
  const prev = view.months[prevYm]
  if (prev && dayN) {
    const pTx = all.filter((x) => x.date >= prev.start && x.date <= prev.end && daysBetween(prev.start, x.date) <= dayN)
    if (pTx.length) {
      const p = sum(pTx), diff = c.spent - p
      F.push({
        tone: diff > 0 ? 'amber' : 'green',
        title: L(
          `${kes(Math.abs(diff))} ${diff > 0 ? 'more' : 'less'} than ${monthName(prevYm)} by day ${dayN}`,
          `${kes(Math.abs(diff))} ${diff > 0 ? 'zaidi' : 'pungufu'} ya ${monthName(prevYm)} kufikia siku ${dayN}`,
        ),
        detail: L(`${monthName(prevYm)} had ${kes(p)} spent by the same point.`, `${monthName(prevYm)} ilikuwa na matumizi ya ${kes(p)} kufikia wakati huo.`),
      })
    }
  }
  if (c.saveTotal) {
    F.push({
      tone: 'green',
      title: L(`${kes(c.saveTotal)} set aside for savings`, `${kes(c.saveTotal)} imetengwa kwa akiba`),
      detail: L('Reserved first, before any spending.', 'Imetengwa kwanza, kabla ya matumizi yoyote.'),
      go: { to: 'budget' },
    })
  }
  if (c.unallocated < 0) {
    F.push({
      tone: 'red',
      title: L(`Your plan is ${kes(-c.unallocated)} more than your income`, `Mpango wako umezidi mapato kwa ${kes(-c.unallocated)}`),
      detail: L('Lower a limit or add income on the Budget screen.', 'Punguza kikomo au ongeza mapato kwenye Bajeti.'),
      go: { to: 'budget' },
    })
  }
  const order: Record<Tone, number> = { red: 0, amber: 1, green: 2, info: 3 }
  return F.sort((a, b) => order[a.tone] - order[b.tone])
}
