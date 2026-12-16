import { describe, expect, it } from 'vitest'
import { compute } from './budget'
import {
  averageGuide, daysBetween, monthFindings, monthsIn, paceBy, periodRange, scopeOf, trendOf, txOf, weekStart,
} from './insights'
import { emptyMeta, type Col, type Fields, type Snapshot } from './store'

/** A made-up December: income 30,000, rent 9,000, a food limit of 6,000; food and transport spending. */
function sample(): Snapshot {
  const data: Snapshot['data'] = {}
  const add = (col: Col, id: string, fields: Fields) => {
    ;(data[col] ??= {})[id] = { id, updatedAt: 1, deleted: false, fields, dirty: false }
  }
  add('categories', 'food', { name: 'Food', position: 0 })
  add('categories', 'transport', { name: 'Transport', position: 1 })
  add('months', '2026-12', { ym: '2026-12', income: 30000 })
  add('budget_lines', 'rent', { ym: '2026-12', type: 'fixed', name: 'Rent', amount: 9000, paid: true, paid_amt: 9500, position: 0 })
  add('budget_lines', 'food', { ym: '2026-12', type: 'spend', cat_id: 'food', amount: 6000, position: 1 })
  add('transactions', 'a', { date: '2026-12-02', amount: 1200, cat_id: 'food', method: 'M-Pesa' })
  add('transactions', 'b', { date: '2026-12-10', amount: 500, cat_id: 'transport', method: 'Cash' })
  add('transactions', 'c', { date: '2026-11-28', amount: 300, cat_id: 'food', method: 'M-Pesa' })
  return { data, meta: { ...emptyMeta } }
}
const TODAY = '2026-12-16'
const kes = (v: number) => `KES ${Math.round(v)}`

describe('Insights figures', () => {
  it('counts days and starts weeks on Monday', () => {
    expect(daysBetween('2026-12-01', '2026-12-03')).toBe(3)
    expect(daysBetween('2026-11-30', '2026-12-01')).toBe(2)
    expect(weekStart('2026-12-16')).toBe('2026-12-14') // a Wednesday
    expect(weekStart('2026-12-14')).toBe('2026-12-14')
    expect(weekStart('2026-12-20')).toBe('2026-12-14') // Sunday ends the week
  })

  it('turns a period into dates, only in the current month', () => {
    expect(periodRange('today', null, '2026-12', '2026-12', TODAY)).toEqual([TODAY, TODAY])
    expect(periodRange('yesterday', null, '2026-12', '2026-12', TODAY)).toEqual(['2026-12-15', '2026-12-15'])
    expect(periodRange('week', null, '2026-12', '2026-12', TODAY)).toEqual(['2026-12-14', TODAY])
    expect(periodRange('month', null, '2026-12', '2026-12', TODAY)).toBeNull()
    expect(periodRange('week', null, '2026-11', '2026-12', TODAY)).toBeNull()
    expect(periodRange('custom', ['2026-11-20', '2026-12-05'], '2026-11', '2026-12', TODAY)).toEqual(['2026-11-20', '2026-12-05'])
    expect(monthsIn(['2026-11-20', '2026-12-05'], 1)).toEqual(['2026-11', '2026-12'])
    expect(monthsIn(['2026-12-20', '2027-01-05'], 25)).toEqual(['2026-12', '2027-01'])
  })

  it('builds the trend against plan pace and each day’s guide', () => {
    const s = sample()
    const v = compute(s, TODAY)
    const t = trendOf(v.months['2026-12'], txOf(s), v.currentMonth, TODAY)
    expect(t.D).toBe(31)
    expect(t.dayN).toBe(16)
    expect(t.pot).toBe(20500) // rent counts at what was paid: 9,500
    expect(t.byDay[2]).toBe(1200)
    expect(t.cum[16]).toBe(1700)
    expect(paceBy(t, 31)).toBe(20500)
    expect(t.guide[1]).toBeCloseTo(20500 / 31, 6) // nothing spent before the 1st
    expect(t.guide[3]).toBeCloseTo((20500 - 1200) / 29, 6)
  })

  it('judges unplanned spending by each purchase’s own month across a custom range', () => {
    const s = sample()
    s.data.months!['2026-11'] = { id: '2026-11', updatedAt: 1, deleted: false, fields: { ym: '2026-11', income: 1000 }, dirty: false }
    const range: [string, string] = ['2026-11-20', '2026-12-05']
    const v = compute(s, TODAY, monthsIn(range, 1))
    const P = scopeOf(v, txOf(s), '2026-12', range, TODAY)
    expect(P.tx.map((t) => t.id).sort()).toEqual(['a', 'c'])
    expect(P.spent).toBe(1500)
    expect(P.unplanned).toBe(300) // November's plan had no food limit, so its food purchase was unplanned
    expect(P.days).toBe(16)
    expect(averageGuide(v, ['2026-12-01', '2026-12-01'], TODAY)).toBeCloseTo(20500 / 31, 6)
  })

  it('covers the whole month when no period is picked', () => {
    const s = sample()
    const v = compute(s, TODAY)
    const P = scopeOf(v, txOf(s), '2026-12', null, TODAY)
    expect(P.monthly).toBe(true)
    expect(P.spent).toBe(1700)
    expect(P.unplanned).toBe(500)
    expect(P.byCat).toEqual({ food: 1200, transport: 500 })
    expect(P.days).toBe(16)
  })

  it('lists what stands out in the month, worst first', () => {
    const s = sample()
    // By day 16 of November only this one counts (the 28 November purchase is later in the month)
    s.data.transactions!.d = { id: 'd', updatedAt: 1, deleted: false, fields: { date: '2026-11-08', amount: 300, cat_id: 'food' }, dirty: false }
    const v = compute(s, TODAY, ['2026-11'])
    const F = monthFindings({
      view: v, ym: '2026-12', snap: s, all: txOf(s), today: TODAY,
      catName: (id) => (id === 'food' ? 'Food' : 'Transport'), monthName: (m) => m, dayName: (d) => d, kes,
    })
    const titles = F.map((f) => f.title)
    expect(titles).toContain('29% of spending was unplanned')
    expect(titles).toContain('Rent came in KES 500 over plan')
    expect(titles).toContain('KES 8881 under plan pace') // 20,500 × 16/31 = 10,581 by now; 1,700 spent
    expect(titles).toContain('Food is your biggest category')
    expect(titles).toContain('Biggest day: 2026-12-02')
    expect(titles).toContain('KES 1400 more than 2026-11 by day 16')
    expect(F[0].tone).toBe('amber')
    expect(F.at(-1)!.tone).toBe('info')
  })
})
