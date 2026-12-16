/*
 * English or Kiswahili, the same choice as the Android app (android/.../data/Lang.kt): the "lang" setting, so it
 * follows the person to their other devices. L('English', 'Kiswahili') picks the text; dates and month names follow
 * the same choice. The wording is the Android app's, which came from the one-file web app.
 */
let sw = false

/** App sets this from the setting on every render, before any screen draws. */
export function setLang(kiswahili: boolean) {
  sw = kiswahili
  if (typeof document !== 'undefined') document.documentElement.lang = kiswahili ? 'sw' : 'en'
}

export const isSw = () => sw

export const L = (en: string, kiswahili: string): string => (sw ? kiswahili : en)

/** For dates: Kiswahili, or British English (16 Dec 2026). */
export const locale = () => (sw ? 'sw' : 'en-GB')

/** "3 days" / "siku 3": in Kiswahili the noun comes first. */
export const count = (n: number, en: string, enMany: string, swOne: string, swMany = swOne): string =>
  sw ? `${n === 1 ? swOne : swMany} ${n}` : `${n} ${n === 1 ? en : enMany}`

export const days = (n: number) => count(n, 'day', 'days', 'siku')
export const purchases = (n: number) => count(n, 'purchase', 'purchases', 'ununuzi', 'manunuzi')
export const categories = (n: number) => count(n, 'category', 'categories', 'kategoria')

/** Built-in categories the person hasn't renamed show their Kiswahili name. Display only: the stored name stays. */
const SW_CATS: Record<string, [string, string]> = {
  food: ['Food', 'Chakula'], transport: ['Transport', 'Usafiri'], airtime: ['Airtime & data', 'Vocha na data'],
  household: ['Household', 'Vya nyumbani'], personal: ['Personal', 'Binafsi'], entertainment: ['Entertainment', 'Burudani'],
  family: ['Family support', 'Msaada wa familia'], health: ['Health', 'Afya'], other: ['Other', 'Mengineyo'],
}

export function catLabel(id: string, name: string | null | undefined): string {
  const n = name ?? L('Removed category', 'Kategoria iliyoondolewa')
  const t = SW_CATS[id]
  return sw && t && t[0] === n ? t[1] : n
}

/** How it was paid, for display ("Cash" is stored, "Taslimu" is shown). */
export function methodLabel(m: string): string
export function methodLabel(m: string | null | undefined): string | null
export function methodLabel(m: string | null | undefined): string | null {
  if (m === 'Cash') return L('Cash', 'Taslimu')
  if (m === 'Bank') return L('Bank', 'Benki')
  return m ?? null
}
