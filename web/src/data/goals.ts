/* Savings goals: the sums behind a new goal's monthly amount. Same as the Android app's Planning.perMonth / lineAmount. */

/** Months from [a] to [b] ("2026-12" → "2027-02" = 2). */
export function ymDiff(a: string, b: string): number {
  const [ay, am] = a.split('-').map(Number)
  const [by, bm] = b.split('-').map(Number)
  return (by - ay) * 12 + (bm - am)
}

/** What to save each month, from [cur] through [by] inclusive, to reach [target] from [start]; rounded up to KES 50. 0 without a date. */
export function perMonth(target: number, start: number, by: string | null, cur: string): number {
  const left = Math.max(0, target - start)
  const n = by != null && by > cur ? ymDiff(cur, by) + 1 : 0
  return left > 0 && n > 0 ? Math.ceil(left / n / 50) * 50 : 0
}

/** A new goal's savings line never pushes the plan over income: at most what's still free, in KES 50 steps. */
export const lineAmount = (per: number, free: number): number => Math.min(per, Math.floor(Math.max(0, free) / 50) * 50)
