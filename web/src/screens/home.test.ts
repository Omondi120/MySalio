import { describe, expect, it } from 'vitest'
import { tomorrowGuide } from '../data/budget'
import { greeting } from '../app/format'
import { setLang } from '../app/lang'

describe('Home greeting (same as Android LangTest)', () => {
  it('follows the time of day, with the name when there is one', () => {
    expect(greeting(5, 'Isaya')).toBe('Good morning, Isaya')
    expect(greeting(11, 'Isaya')).toBe('Good morning, Isaya')
    expect(greeting(12, 'Isaya')).toBe('Good afternoon, Isaya')
    expect(greeting(17, ' Isaya ')).toBe('Good evening, Isaya')
    expect(greeting(23, null)).toBe('Good evening')
    setLang(true)
    expect(greeting(8, 'Isaya')).toBe('Habari za asubuhi, Isaya')
    expect(greeting(14, null)).toBe('Habari za mchana')
    expect(greeting(19, 'Isaya')).toBe('Habari za jioni, Isaya')
    expect(greeting(2, 'Isaya')).toBe('Habari za usiku, Isaya')
    setLang(false)
  })
})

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
