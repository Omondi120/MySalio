import { describe, expect, it } from 'vitest'
import { suggest } from './setup'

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

  it('skips categories that were removed, and limits that round to nothing', () => {
    const s = suggest(1000, [], new Set(['food', 'transport']))
    expect(s.save).toBe(100)
    expect(s.limits).toEqual([{ catId: 'food', amount: 300 }, { catId: 'transport', amount: 100 }])
    expect(s.free).toBe(500)
  })
})
