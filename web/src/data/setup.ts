/**
 * Quick setup: from payday, income and the big bills, a suggested plan. Savings are a tenth of what's left after
 * bills; four everyday limits share most of the rest, and a fifth stays free (it still counts towards Safe to spend).
 * The Android app has the same rules (Planning.suggest); both are tested with the same numbers.
 */
export interface SetupBill {
  name: string
  amount: number
  loan: boolean
  /** Names the line's id: the common bill's place ("c0") or the typed name, the same in either language. */
  key?: string
}

/**
 * The id of a plan line made by copying a month or by the quick setup: one per month and purpose. Doing it twice (a
 * double tap, or two devices planning the same month before they sync) updates the same lines instead of adding
 * copies. Android's Planning.lineId is the same rule, so the two apps agree. Fits the server's id rule (64 chars).
 */
export function lineId(ym: string, key: string): string {
  const slug = key.toLowerCase().replace(/[^a-z0-9_.-]+/g, '-').replace(/^-+|-+$/g, '') || 'x'
  return `${ym}:${slug}`.slice(0, 64)
}

/** A copied line keeps the key of the line it came from (without that month), so copying January then February still lines up. */
export const copyKey = (id: string): string => id.replace(/^\d{4}-\d{2}:/, '')

/** Quick setup keys: two bills given the same name in one setup stay two lines. */
export function setupKeys(bills: SetupBill[]): string[] {
  const used = new Set<string>()
  return bills.map((b) => {
    const base = `bill-${b.key ?? b.name}`
    let k = base
    for (let n = 2; used.has(lineId('', k)); n++) k = `${base}-${n}`
    used.add(lineId('', k))
    return k
  })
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
