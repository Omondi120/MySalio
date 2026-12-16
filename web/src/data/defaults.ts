import { emptyMeta, type Rec, type Snapshot } from './store'

/** The starting categories: the same ids, names, icons and colours as the web app and Android. */
export const CATEGORIES: [id: string, name: string, icon: string, color: string][] = [
  ['food', 'Food', '🍲', '#c2410c'],
  ['transport', 'Transport', '🚌', '#1f5fa8'],
  ['airtime', 'Airtime & data', '📱', '#6d3fc0'],
  ['household', 'Household', '🧺', '#0e7468'],
  ['personal', 'Personal', '🧴', '#a8285f'],
  ['entertainment', 'Entertainment', '🎬', '#a16207'],
  ['family', 'Family support', '👪', '#3f7a1e'],
  ['health', 'Health', '💊', '#b42318'],
  ['other', 'Other', '📦', '#56655d'],
]

export const METHODS = ['M-Pesa', 'Cash', 'Bank'] as const

/** A fresh browser: the default categories, dated at the very start of time so a copy already in the account wins. */
export function seed(): Snapshot {
  const categories: Record<string, Rec> = {}
  CATEGORIES.forEach(([id, name, icon, color], i) => {
    categories[id] = { id, updatedAt: 1, deleted: false, fields: { name, icon, color, position: i }, dirty: true }
  })
  return { data: { categories }, meta: { ...emptyMeta } }
}
