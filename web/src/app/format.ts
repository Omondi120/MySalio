/* Money and dates the way every MySalio app shows them (android/.../ui/Format.kt). */
import { L, count, locale } from './lang'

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

// Day and month names follow the app's language ("Wed 16 Dec" / "Jumatano 16 Des"); one formatter per language
const cache = new Map<string, Intl.DateTimeFormat>()
function fmt(kind: string, opts: Intl.DateTimeFormatOptions): Intl.DateTimeFormat {
  const key = `${locale()}|${kind}`
  let f = cache.get(key)
  if (!f) cache.set(key, (f = new Intl.DateTimeFormat(locale(), { ...opts, timeZone: 'UTC' })))
  return f
}

export const shortDate = (iso: string): string => fmt('short', { day: 'numeric', month: 'short' }).format(utc(iso))
/** The day's short name in the app's language ("Mon"). */
export const weekdayShort = (iso: string): string => fmt('wd', { weekday: 'short' }).format(utc(iso))
export const monthLabel = (ym: string): string => fmt('month', { month: 'long', year: 'numeric' }).format(utc(`${ym}-01`))
/** Just the month's name: "December" / "Desemba". */
export const monthName = (ym: string): string => fmt('name', { month: 'long' }).format(utc(`${ym}-01`))

export function dayLabel(iso: string, today: string, yesterday: string): string {
  if (iso === today) return L('Today', 'Leo')
  if (iso === yesterday) return L('Yesterday', 'Jana')
  return fmt('day', { weekday: 'short', day: 'numeric', month: 'short' }).format(utc(iso)).replace(',', '')
}

export function ordinal(n: number): string {
  const t = n % 100
  if (t >= 11 && t <= 13) return `${n}th`
  return n + (['th', 'st', 'nd', 'rd'][n % 10] ?? 'th')
}

/** "Month starts on the 25th" / "Mwezi unaanza tarehe 25". */
export const monthStarts = (day: number) => L(`Month starts on the ${ordinal(day)}`, `Mwezi unaanza tarehe ${day}`)

/** Digits only, as a whole number of shillings (null when empty). */
export function parseKes(text: string): number | null {
  // Shillings only: anything after a decimal point is cents, dropped ("1500.50" is 1,500, not 150,050)
  const d = text.split('.')[0].replace(/\D/g, '').slice(0, 12)
  return d ? Number(d) : null
}

/** "2 minutes ago" for the last sync time. */
export function ago(ms: number, now: number): string {
  const s = Math.max(0, Math.round((now - ms) / 1000))
  if (s < 60) return L('just now', 'sasa hivi')
  const m = Math.round(s / 60)
  if (m < 60) return L(`${count(m, 'minute', 'minutes', 'dakika')} ago`, `${count(m, '', '', 'dakika')} zilizopita`)
  const h = Math.round(m / 60)
  if (h < 24) return L(`${count(h, 'hour', 'hours', 'saa')} ago`, `${count(h, '', '', 'saa')} zilizopita`)
  const d = Math.round(h / 24)
  return L(`${count(d, 'day', 'days', 'siku')} ago`, `${count(d, '', '', 'siku')} zilizopita`)
}

/**
 * Home's greeting, by the hour on this device: "Good morning, Isaya" / "Habari za asubuhi, Isaya". Morning 5–11,
 * afternoon 12–16, evening 17–21, then night (still "Good evening" in English). Without a name, just the greeting.
 */
export function greeting(hour: number, name?: string | null): string {
  const [en, sw] =
    hour >= 5 && hour < 12 ? ['Good morning', 'Habari za asubuhi']
    : hour >= 12 && hour < 17 ? ['Good afternoon', 'Habari za mchana']
    : hour >= 17 && hour < 22 ? ['Good evening', 'Habari za jioni']
    : ['Good evening', 'Habari za usiku']
  const n = name?.trim()
  return L(n ? `${en}, ${n}` : en, n ? `${sw}, ${n}` : sw)
}