import { describe, expect, it } from 'vitest'
import { copyKey, lineId, setupKeys, suggest } from './setup'
import { seed } from './defaults'
import { live, Store } from './store'

const ALL = new Set(['food', 'transport', 'household', 'airtime', 'personal'])

describe('quick setup suggestion (same numbers as Android PlanningTest)', () => {
  it('sizes savings and limits from what is left after bills', () => {
    // Sample December: KES 30,000 income, KES 10,500 of bills
    const s = suggest(30000, [{ name: 'Rent', amount: 9000, loan: false }, { name: 'Electricity & water', amount: 1500, loan: false }], ALL)
    expect(s.left).toBe(19500)
    expect(s.save).toBe(2000)
    expect(s.limits).toEqual([
      { catId: 'food', amount: 7000 },
      { catId: 'transport', amount: 3500 },
      { catId: 'household', amount: 2100 },
      { catId: 'airtime', amount: 1400 },
    ])
    expect(s.free).toBe(3500)
    expect(s.save + s.limits.reduce((a, l) => a + l.amount, 0) + s.free).toBe(s.left)
  })

  it('suggests nothing when bills take all the income', () => {
    expect(suggest(10000, [{ name: 'Rent', amount: 12000, loan: false }], ALL)).toEqual({ left: -2000, save: 0, limits: [], free: 0 })
  })

  it('gives copied and set-up lines one id per month and purpose (same ids as Android), so doing it twice adds nothing', () => {
    expect(lineId('2026-12', copyKey('2026-11:rent'))).toBe('2026-12:rent')
    expect(lineId('2027-01', copyKey('abc-123'))).toBe('2027-01:abc-123')
    const bill = (name: string, key?: string) => ({ name, amount: 1, loan: false, key })
    expect(setupKeys([bill('Kodi', 'c0'), bill('School van'), bill('school van')])).toEqual(['bill-c0', 'bill-School van', 'bill-school van-2'])
    expect(setupKeys([bill('School van'), bill('school van')]).map((k) => lineId('2026-12', k))).toEqual(['2026-12:bill-school-van', '2026-12:bill-school-van-2'])
    expect(lineId('2026-12', "bill-Mama's chama")).toBe('2026-12:bill-mama-s-chama')
    expect(lineId('2026-12', 'bill-' + 'x'.repeat(100))).toHaveLength(64)

    // A double tap on "Copy the plan"
    const store = new Store(seed(), () => {})
    store.put('budget_lines', 'rent', { ym: '2026-11', type: 'fixed', name: 'Rent', amount: 9000 })
    store.put('budget_lines', 'food', { ym: '2026-11', type: 'spend', cat_id: 'food', amount: 7000 })
    const nov = live(store.snap, 'budget_lines')
    for (let tap = 0; tap < 2; tap++) for (const l of nov) store.put('budget_lines', lineId('2026-12', copyKey(l.id)), { ...l.fields, ym: '2026-12' })
    expect(live(store.snap, 'budget_lines').filter((l) => l.fields.ym === '2026-12')).toHaveLength(2)
  })

  it('skips categories that were removed, and limits that round to nothing', () => {
    const s = suggest(1000, [], new Set(['food', 'transport']))
    expect(s.save).toBe(100)
    expect(s.limits).toEqual([{ catId: 'food', amount: 300 }, { catId: 'transport', amount: 100 }])
    expect(s.free).toBe(500)
  })
})
