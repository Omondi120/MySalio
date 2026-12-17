import { describe, expect, it } from 'vitest'
import { lineAmount, perMonth, ymDiff } from './goals'
import { year, yearToShow, yearsOf } from './year'
import { emptyMeta, type Fields, type Rec, type Snapshot } from './store'

function build(f: (put: (col: string, id: string, fields: Fields) => void) => void): Snapshot {
  const data: Record<string, Record<string, Rec>> = {}
  f((col, id, fields) => {
    ;(data[col] ??= {})[id] = { id, updatedAt: 1, deleted: false, fields, dirty: false }
  })
  return { data, meta: { ...emptyMeta } } as Snapshot
}

describe('savings goal sums (same as Android Planning)', () => {
  it('counts months between two', () => {
    expect(ymDiff('2026-12', '2027-02')).toBe(2)
    expect(ymDiff('2026-12', '2026-12')).toBe(0)
  })

  it('works out the monthly amount, rounded up to KES 50', () => {
    // KES 50,000, 15,000 already saved, by Dec 2027 from Dec 2026: 35,000 over 13 months = 2,692 → 2,700
    expect(perMonth(50_000, 15_000, '2027-12', '2026-12')).toBe(2700)
    expect(perMonth(50_000, 15_000, null, '2026-12')).toBe(0) // no date, no monthly amount
    expect(perMonth(10_000, 12_000, '2027-06', '2026-12')).toBe(0) // already there
  })

  it('never plans more than the month has free', () => {
    expect(lineAmount(2700, 10_000)).toBe(2700)
    expect(lineAmount(2700, 1_234)).toBe(1200)
    expect(lineAmount(2700, -500)).toBe(0)
  })
})

describe('year in review (same as Android Reviews.year)', () => {
  // Oct and Nov planned (income 30,000, rent 10,000, savings 2,000 → 18,000 to spend); Dec running; Sep only purchases
  const s = build((put) => {
    for (const ym of ['2026-10', '2026-11', '2026-12']) {
      put('months', ym, { ym, income: 30_000 })
      put('budget_lines', `r${ym}`, { ym, type: 'fixed', name: 'Rent', amount: 10_000, paid: true, position: 0 })
      put('budget_lines', `s${ym}`, { ym, type: 'save', name: 'Savings', amount: 2_000, position: 1 })
    }
    put('transactions', 'a', { date: '2026-09-15', amount: 4_000, cat_id: 'food' })
    put('transactions', 'b', { date: '2026-10-05', amount: 20_000, cat_id: 'food' }) // over by 2,000
    put('transactions', 'c', { date: '2026-11-05', amount: 15_000, cat_id: 'transport' }) // 3,000 left
    put('transactions', 'd', { date: '2026-12-05', amount: 5_000, cat_id: 'food' })
    put('transactions', 'e', { date: '2025-06-01', amount: 100, cat_id: 'food' })
  })

  it('adds up the year, judging only finished months', () => {
    const y = year(s, '2026-12-17', '2026')
    expect(y.rows.map((r) => r.ym)).toEqual(['2026-09', '2026-10', '2026-11', '2026-12'])
    expect(y.spent).toBe(44_000)
    expect(y.income).toBe(90_000)
    expect(y.saved).toBe(6_000)
    expect(y.bills).toBe(30_000)
    expect(y.planned.map((r) => r.ym)).toEqual(['2026-10', '2026-11'])
    expect(y.leftOver).toBe(1_000) // −2,000 + 3,000
    expect(y.within).toBe(1)
    expect(y.running).toBe(true)
    expect(y.partial).toBe(true)
    expect(y.txCount).toBe(4)
    expect(y.byCat).toEqual({ food: 29_000, transport: 15_000 })
    expect(y.rows[1].plan).toBe(18_000)
  })

  it('offers last year only in January, once', () => {
    expect(yearsOf(s)).toEqual(['2026', '2025'])
    expect(yearToShow(s, '2027-01-04', null)).toBe('2026')
    expect(yearToShow(s, '2027-01-04', '2026')).toBeNull()
    expect(yearToShow(s, '2027-02-01', null)).toBeNull()
    expect(yearToShow(s, '2025-01-04', null)).toBeNull() // nothing in 2024
  })
})
