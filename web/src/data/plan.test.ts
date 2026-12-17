import { describe, expect, it } from 'vitest'
import { tier, trialDaysLeft, trialEnds, yearlyPerMonth, yearlySaving } from './plan'

const DAY = 86_400_000
const start = Date.UTC(2026, 11, 1, 9) // trial started 1 Dec 2026, 09:00

describe('Premium plan rules (same as Android PlanRules)', () => {
  it('gives 30 days of trial, then Free, and Paid while paid up', () => {
    expect(trialEnds(start)).toBe(start + 30 * DAY)
    expect(tier(start, null, start + 29 * DAY)).toBe('TRIAL')
    expect(tier(start, null, start + 30 * DAY)).toBe('FREE')
    expect(tier(start, start + 400 * DAY, start + 60 * DAY)).toBe('PAID')
    expect(tier(start, start + 40 * DAY, start + 60 * DAY)).toBe('FREE') // Premium ran out
  })

  it('counts trial days left, a part day as one', () => {
    expect(trialDaysLeft(start, start)).toBe(30)
    expect(trialDaysLeft(start, start + 29.5 * DAY)).toBe(1)
    expect(trialDaysLeft(start, start + 31 * DAY)).toBe(0)
  })

  it('prices the yearly plan', () => {
    expect(yearlyPerMonth).toBe(166) // KES 1,990 ÷ 12
    expect(yearlySaving).toBe(17) // against 12 × KES 199
  })
})
