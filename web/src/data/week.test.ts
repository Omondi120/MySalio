import { describe, expect, it } from 'vitest'
import { seed } from './defaults'
import { sample } from './sample'
import { txOf } from './insights'
import { lastWeek, week, weekToShow } from './week'

/** The week in review, as Android's Reviews.week / weekToShow. */
describe('week in review', () => {
  const today = '2026-12-17' // a Thursday
  const s = sample(today, 1, seed())

  it('last week runs Monday to Sunday', () => {
    expect(lastWeek(today)).toBe('2026-12-07')
    expect(lastWeek('2026-12-14')).toBe('2026-12-07')
    const w = week(s, today, '2026-12-07')
    expect(w.end).toBe('2026-12-13')
    expect(w.days.map((d) => d.date)).toEqual(['2026-12-07', '2026-12-08', '2026-12-09', '2026-12-10', '2026-12-11', '2026-12-12', '2026-12-13'])
  })

  it('adds up the week from the purchases, and compares with the week before', () => {
    const w = week(s, today, '2026-12-07')
    const all = txOf(s)
    const inWeek = all.filter((t) => t.date >= '2026-12-07' && t.date <= '2026-12-13')
    const before = all.filter((t) => t.date >= '2026-11-30' && t.date < '2026-12-07')
    expect(w.spent).toBe(inWeek.reduce((a, t) => a + t.amount, 0))
    expect(w.days.reduce((a, d) => a + d.spent, 0)).toBe(w.spent)
    expect(Object.values(w.byCat).reduce((a, v) => a + v, 0)).toBe(w.spent)
    expect(w.prev).toBe(before.reduce((a, t) => a + t.amount, 0))
    expect(w.hasPrev).toBe(before.length > 0)
    // December has a plan, so every day has a share of it and a guide
    expect(w.planned).toBe(7)
    expect(w.plan).toBeGreaterThan(0)
    expect(w.days.every((d) => d.guide > 0)).toBe(true)
    expect(w.within).toBeLessThanOrEqual(7)
    expect(w.unplanned).toBeLessThanOrEqual(w.spent)
  })

  it('Home shows last week Monday to Wednesday, once', () => {
    expect(weekToShow(s, '2026-12-14', null)).toBe('2026-12-07')
    expect(weekToShow(s, '2026-12-16', null)).toBe('2026-12-07')
    expect(weekToShow(s, '2026-12-17', null)).toBeNull()
    expect(weekToShow(s, '2026-12-14', '2026-12-07')).toBeNull()
    expect(weekToShow(seed(), '2026-12-14', null)).toBeNull() // nothing spent
  })
})
