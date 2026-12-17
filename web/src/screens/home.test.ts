import { describe, expect, it } from 'vitest'
import { tomorrowGuide } from '../data/budget'

describe("tomorrow's guide (Home, when over today's)", () => {
  it('is what is left for the month over the days after today', () => {
    // Sample December, 16 Dec: KES 6,550 left with 16 days to go (today included)
    expect(tomorrowGuide(6550, 16)).toBeCloseTo(436.67, 2)
  })
  it('matches the daily guide formula one day on, with nothing spent', () => {
    // dailyGuide = max(0, spendable + spentToday) / daysLeft, tomorrow: spentToday = 0, one day fewer
    const spendable = 9000
    const daysLeft = 10
    expect(tomorrowGuide(spendable, daysLeft)).toBe(Math.max(0, spendable + 0) / (daysLeft - 1))
  })
  it('is never negative, and nothing on the last day', () => {
    expect(tomorrowGuide(-500, 5)).toBe(0)
    expect(tomorrowGuide(1200, 1)).toBe(0)
  })
})
