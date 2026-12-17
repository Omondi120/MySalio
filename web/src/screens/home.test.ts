import { describe, expect, it } from 'vitest'
import { tomorrowGuide } from '../data/budget'
import { greeting } from '../app/format'
import { setLang } from '../app/lang'
import { homeLine, type Day } from '../data/homeLine'

describe('the line under the greeting (same as Android LangTest)', () => {
  // Thursday 17 Dec 2026, morning, a planned month going fine
  const day: Day = { hour: 8, today: '2026-12-17', hasPlan: true, firstDay: false, daysLeft: 15, spentToday: 0, safeToday: 437, spendable: 6550, billsToday: [] }
  it('says what matters most today, first rule wins', () => {
    expect(homeLine(day)).toBe("Here's what you can spend today.")
    expect(homeLine({ ...day, hour: 14 })).toBe("Here's how today is going.")
    expect(homeLine({ ...day, today: '2026-12-19' })).toBe('Enjoy your weekend.')
    expect(homeLine({ ...day, hour: 20 })).toBe('Nothing spent today. Well done.')
    expect(homeLine({ ...day, hour: 20, spentToday: 300, safeToday: 137 })).toBe("You stayed within today's amount. Well done.")
    expect(homeLine({ ...day, spentToday: 600, safeToday: -163 })).toBe("Today's gone over. Tomorrow is a fresh start.")
    expect(homeLine({ ...day, spendable: -3500 })).toBe('A tight month. Every shilling you hold back helps.')
    expect(homeLine({ ...day, billsToday: ['Rent'] })).toBe('Rent is due today.')
    expect(homeLine({ ...day, billsToday: ['Rent', 'Water'] })).toBe('2 bills are due today.')
    expect(homeLine({ ...day, daysLeft: 1, billsToday: ['Rent'] })).toBe('Last day of the month: payday is tomorrow.')
    expect(homeLine({ ...day, firstDay: true })).toBe('Payday! A fresh month starts today.')
    expect(homeLine({ ...day, hasPlan: false, firstDay: true })).toBe("Let's plan this month together. It takes a minute.")
    setLang(true)
    expect(homeLine(day)).toBe('Hiki ndicho unachoweza kutumia leo.')
    setLang(false)
  })
})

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
