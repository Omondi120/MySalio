import { describe, expect, it } from 'vitest'
import { billsNote, dailyNote } from './reminders'
import { emptyMeta, type Fields, type Snapshot } from './store'

/** Made-up numbers, the same as Android's RemindersTest (payday on the 1st). */
const rec = (id: string, fields: Fields) => ({ id, updatedAt: 1, deleted: false, fields, dirty: false })

function planned(rent = 9000): Snapshot {
  return {
    data: {
      months: { '2026-12': rec('2026-12', { ym: '2026-12', income: 30000 }) },
      budget_lines: {
        rent: rec('rent', { ym: '2026-12', type: 'fixed', name: 'Rent', amount: rent, due: 5, paid: false, position: 0 }),
        water: rec('water', { ym: '2026-12', type: 'fixed', name: 'Water', amount: 1500, due: 6, paid: false, position: 1 }),
        save: rec('save', { ym: '2026-12', type: 'save', name: 'Savings', amount: 2000, position: 2 }),
      },
    },
    meta: { ...emptyMeta },
  }
}

describe('morning reminders (same as Android RemindersTest)', () => {
  it("gives today's Safe to spend", () => {
    // 30,000 − 10,500 bills − 2,000 savings = 17,500 over 15 days (17–31 Dec)
    const n = dailyNote(planned(), '2026-12-17')!
    expect(n.title).toBe('Safe to spend today: KES 1,167')
    expect(n.body).toBe('Left for 15 days: KES 17,500.')
    expect(dailyNote(planned(30000), '2026-12-17')!.title).toBe('Over this month by KES 3,500')
  })

  it('nudges an unplanned month on payday only', () => {
    const empty: Snapshot = { data: {}, meta: { ...emptyMeta } }
    expect(dailyNote(empty, '2027-01-01')!.title).toBe('Payday: plan January')
    expect(dailyNote(empty, '2027-01-02')).toBeNull()
  })

  it('reminds of bills due today or tomorrow only', () => {
    expect(billsNote(planned(), '2026-12-03')).toBeNull()
    const one = billsNote(planned(), '2026-12-04')!
    expect(one.title).toBe('Rent is due tomorrow')
    expect(one.body).toBe('KES 9,000. Open MySalio to mark it paid.')
    const two = billsNote(planned(), '2026-12-05')!
    expect(two.title).toBe('2 bills due soon: KES 10,500')
    expect(two.body).toBe('Rent · KES 9,000 · today\nWater · KES 1,500 · tomorrow')
    const s = planned()
    s.data.budget_lines!.rent.fields.paid = true
    expect(billsNote(s, '2026-12-05')!.title).toBe('Water is due tomorrow')
  })
})
