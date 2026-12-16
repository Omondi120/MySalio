/* Money and dates the way every MySalio app shows them (android/.../ui/Format.kt). */

/** Rounds half up, like Android's roundKes, so the same budget shows the same shillings everywhere. */
export const roundKes = (v: number): number => Math.floor(v + 0.5)

const grouped = new Intl.NumberFormat('en-US', { maximumFractionDigits: 0 })

export const num = (v: number): string => {
  const r = roundKes(v)
  return r < 0 ? `−${grouped.format(-r)}` : grouped.format(r)
}

export const kes = (v: number): string => {
  const r = roundKes(v)
  return r < 0 ? `−KES ${grouped.format(-r)}` : `KES ${grouped.format(r)}`
}

const utc = (iso: string) => new Date(`${iso}T00:00:00Z`)
const DAY = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' })
const SHORT = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' })
const MONTH = new Intl.DateTimeFormat('en-GB', { month: 'long', year: 'numeric', timeZone: 'UTC' })

export const shortDate = (iso: string): string => SHORT.format(utc(iso))
export const monthLabel = (ym: string): string => MONTH.format(utc(`${ym}-01`))

export function dayLabel(iso: string, today: string, yesterday: string): string {
  if (iso === today) return 'Today'
  if (iso === yesterday) return 'Yesterday'
  return DAY.format(utc(iso)).replace(',', '')
}

export function ordinal(n: number): string {
  const t = n % 100
  if (t >= 11 && t <= 13) return `${n}th`
  return n + (['th', 'st', 'nd', 'rd'][n % 10] ?? 'th')
}

/** Digits only, as a whole number of shillings (null when empty). */
export function parseKes(text: string): number | null {
  const d = text.replace(/\D/g, '').slice(0, 12)
  return d ? Number(d) : null
}

export const plural = (n: number, one: string, many = `${one}s`) => `${n} ${n === 1 ? one : many}`

/** "2 minutes ago" for the last sync time. */
export function ago(ms: number, now: number): string {
  const s = Math.max(0, Math.round((now - ms) / 1000))
  if (s < 60) return 'just now'
  const m = Math.round(s / 60)
  if (m < 60) return `${plural(m, 'minute')} ago`
  const h = Math.round(m / 60)
  if (h < 24) return `${plural(h, 'hour')} ago`
  return `${plural(Math.round(h / 24), 'day')} ago`
}
