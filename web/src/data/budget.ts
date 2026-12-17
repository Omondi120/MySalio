/*
 * The budget maths, from the shared Kotlin core (core/src/jsMain/.../Web.kt, built into src/core by
 * tools/build-core.ps1). The same code Android runs, so every app shows the same numbers.
 */
import { addDays, addMonths, monthOf, mysalio } from '../core/mysalio-core.mjs'
import { COLS, live, type Snapshot } from './store'

export type Tone = 'OK' | 'AMBER' | 'LIMIT_REACHED' | 'OVER'

export interface CatLimit {
  lineId: string
  catId: string
  spent: number
  /** This month's limit including anything carried in. */
  limit: number
  planned: number
  carried: number
  left: number
  pct: number
  tone: Tone
}

/** Every number shown for one budget month. */
export interface MonthView {
  ym: string
  start: string
  end: string
  days: number
  hasPlan: boolean
  income: number
  extra: number
  fixedTotal: number
  paidFixed: number
  unpaidFixed: number
  loanTotal: number
  unpaidLoans: number
  billsTotal: number
  unpaidBills: number
  unpaidCount: number
  saveTotal: number
  limitTotal: number
  spent: number
  unplanned: number
  spendable: number
  unallocated: number
  daysLeft: number
  spentToday: number
  dailyGuide: number
  safeToday: number
  byCat: Record<string, number>
  cats: CatLimit[]
  unplannedTx: string[]
  dueDates: Record<string, string>
  /** Each day's guide by date, as Home shows it ("a day"); empty without a plan. */
  guides: Record<string, number>
}

export type Forecast =
  | { kind: 'too_early'; payday: string; needDays: number }
  | {
      kind: 'ready'
      pace: number
      payday: string
      lastDay: string
      end: number
      guide: number
      ok: boolean
      over: boolean
      runOut: string | null
      daysShort: number | null
    }

export interface GoalView {
  saved: number
  left: number
  pct: number
  monthly: number
  monthsLeft: number | null
  need: number
  eta: string | null
  state: 'REACHED' | 'SHORT' | 'ON_TRACK' | 'BEHIND' | 'ETA' | 'NOTHING'
}

export interface BudgetView {
  today: string
  startDay: number
  currentMonth: string
  months: Record<string, MonthView>
  forecast: Forecast | null
  goals: Record<string, GoalView>
}

/** The live records in the backend's format, as the core reads them. */
export function recordsOf(s: Snapshot): Record<string, unknown[]> {
  const out: Record<string, unknown[]> = {}
  for (const col of COLS) out[col] = live(s, col).map((r) => ({ id: r.id, updated_at: r.updatedAt, ...r.fields }))
  return out
}

/** Every number for the current month (and any of [months]) as of [today]. */
export function compute(s: Snapshot, today: string, months: string[] = []): BudgetView {
  return mysalio(recordsOf(s), today, months) as BudgetView
}

export const budgetMonthOf = (date: string, startDay: number): string => monthOf(date, startDay)
export const ymAdd = (ym: string, n: number): string => addMonths(ym, n)
export const dateAdd = (date: string, n: number): string => addDays(date, n)

/** Today in this browser's time zone, as "YYYY-MM-DD". */
export function localToday(now: Date = new Date()): string {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${p(now.getMonth() + 1)}-${p(now.getDate())}`
}

/** Tomorrow's guide if nothing more is spent today: the same formula as Safe to spend, one day on. */
export const tomorrowGuide = (spendable: number, daysLeft: number): number => (daysLeft > 1 ? Math.max(0, spendable) / (daysLeft - 1) : 0)
