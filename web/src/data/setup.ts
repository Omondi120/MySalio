/**
 * Quick setup: from payday, income and the big bills, a suggested plan. Savings are a tenth of what's left after
 * bills; four everyday limits share most of the rest, and a fifth stays free (it still counts towards Safe to spend).
 * The Android app has the same rules (Planning.suggest); both are tested with the same numbers.
 */
export interface SetupBill {
  name: string
  amount: number
  loan: boolean
}

export interface Suggested {
  /** What's left after bills (negative when the bills are more than the income). */
  left: number
  save: number
  limits: { catId: string; amount: number }[]
  /** Not given to any limit: day-to-day money beyond the limits. */
  free: number
}

/** Share of what's left after bills and savings, per category (the rest stays free). */
export const LIMIT_SHARES: [catId: string, share: number][] = [
  ['food', 0.4],
  ['transport', 0.2],
  ['household', 0.12],
  ['airtime', 0.08],
]
export const SAVE_SHARE = 0.1

const down100 = (n: number) => Math.floor(n / 100) * 100
const near100 = (n: number) => Math.round(n / 100) * 100

export function suggest(income: number, bills: SetupBill[], cats: Set<string>): Suggested {
  const left = income - bills.reduce((s, b) => s + b.amount, 0)
  if (left <= 0) return { left, save: 0, limits: [], free: 0 }
  const save = near100(left * SAVE_SHARE)
  const pool = left - save
  const limits = LIMIT_SHARES.filter(([id]) => cats.has(id))
    .map(([catId, share]) => ({ catId, amount: down100(pool * share) }))
    .filter((l) => l.amount > 0)
  return { left, save, limits, free: pool - limits.reduce((s, l) => s + l.amount, 0) }
}

/** The bills offered with a box each, Kenyan everyday ones first. Loans and contributions are marked as such. */
export const COMMON_BILLS: { en: string; sw: string; loan: boolean }[] = [
  { en: 'Rent', sw: 'Kodi', loan: false },
  { en: 'Electricity & water', sw: 'Stima na maji', loan: false },
  { en: 'School fees', sw: 'Karo', loan: false },
  { en: 'Fuliza / loan repayment', sw: 'Fuliza / kulipa mkopo', loan: true },
  { en: 'Chama / SACCO', sw: 'Chama / SACCO', loan: true },
]
