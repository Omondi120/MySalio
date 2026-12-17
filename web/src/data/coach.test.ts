import { describe, expect, it } from 'vitest'
import { coach } from './coach'
import { emptyMeta, type Fields, type Rec, type Snapshot } from './store'
import { dateAdd } from './budget'

/** Made-up records; the Android app's CoachTest.kt uses the same ones. Today: Thursday 17 Dec 2026, payday on the 1st. */
const TODAY = '2026-12-17'
const names = { kes: (v: number) => `KES ${Math.round(v).toLocaleString('en-US')}`, cat: (id: string) => id, date: (d: string) => d }

function build(f: (put: (col: string, id: string, fields: Fields) => void) => void): Snapshot {
  const data: Record<string, Record<string, Rec>> = {}
  f((col, id, fields) => {
    ;(data[col] ??= {})[id] = { id, updatedAt: 1, deleted: false, fields, dirty: false }
  })
  return { data, meta: { ...emptyMeta } } as Snapshot
}
let n = 0
const tx = (put: (c: string, i: string, f: Fields) => void, date: string, amount: number, cat: string) =>
  put('transactions', `t${n++}`, { date, amount, cat_id: cat })

describe('Money Coach (same as Android CoachTest)', () => {
  it('waits for two weeks of records', () => {
    const s = build((put) => tx(put, '2026-12-10', 500, 'food'))
    const r = coach(s, TODAY, names)
    expect(r.dataDays).toBe(8)
    expect(r.tips.map((t) => t.id)).toEqual(['record', 'learning']) // last purchase a week ago
  })

  it('notices weekends that cost more', () => {
    // 20 Nov – 17 Dec: KES 600 on each weekend day, KES 200 on each weekday
    const s = build((put) => {
      for (let d = '2026-11-20'; d <= TODAY; d = dateAdd(d, 1)) {
        const day = new Date(`${d}T00:00:00Z`).getUTCDay()
        tx(put, d, day === 0 || day === 6 ? 600 : 200, 'food')
      }
    })
    const r = coach(s, TODAY, names)
    const w = r.tips.find((t) => t.id === 'weekend')!
    expect(w.why).toBe('You spend about KES 600 a day on weekends, against KES 200 on weekdays.')
    expect(w.saving).toBe(1700) // (600 − 200) ÷ 2 × 8.67 weekend days a month
    expect(r.tips.find((t) => t.id === 'nospend')!.kind).toBe('tip') // something spent every day
    expect(r.canFree).toBe(1700)
  })

  it('adds up small buys', () => {
    // KES 150 of airtime every day for 4 weeks
    const s = build((put) => {
      for (let d = '2026-11-20'; d <= TODAY; d = dateAdd(d, 1)) tx(put, d, 150, 'airtime')
    })
    const t = coach(s, TODAY, names).tips.find((x) => x.id === 'small')!
    expect(t.why).toBe('28 purchases under KES 200 in the last 4 weeks: about KES 4,600 a month, mostly airtime.')
    expect(t.saving).toBe(1100)
  })

  it('reads limits, payday week, savings and loans from the plan', () => {
    const s = build((put) => {
      for (const [ym, food] of [['2026-09', 6000], ['2026-10', 8000], ['2026-11', 8000]] as const) {
        put('months', ym, { ym, income: 30000 })
        put('budget_lines', `f${ym}`, { ym, type: 'spend', cat_id: 'food', amount: 7000, position: 0 })
        put('budget_lines', `t${ym}`, { ym, type: 'spend', cat_id: 'transport', amount: 3500, position: 1 })
        tx(put, `${ym}-02`, food, 'food')
        tx(put, `${ym}-20`, 2000, 'transport')
      }
      put('months', '2026-12', { ym: '2026-12', income: 30000 })
      put('budget_lines', 'rent', { ym: '2026-12', type: 'fixed', name: 'Rent', amount: 9000, paid: false, position: 0 })
      put('budget_lines', 'fuliza', { ym: '2026-12', type: 'fixed', name: 'Fuliza', kind: 'loan', amount: 7000, paid: false, position: 1 })
    })
    const r = coach(s, TODAY, names)
    expect(r.tips.map((t) => t.id)).toEqual(['record', 'room-transport', 'payday', 'over-food', 'save', 'loans', 'nospend'])
    const by = (id: string) => r.tips.find((t) => t.id === id)!
    expect(by('over-food').why).toBe('Over its limit in 2 of the last 3 months, by about KES 1,000 each time.')
    expect(by('over-food').action).toContain('set food to KES 7,300')
    expect(by('room-transport').saving).toBe(1500)
    expect(by('room-transport').why).toBe("You've used about 57% of its limit in each of the last 3 months.")
    expect(by('payday').why).toContain('In 3 of your last 3 months')
    expect(by('save').action).toContain('Set KES 1,400 aside first') // (30,000 − 16,000) ÷ 10
    expect(by('loans').title).toBe('Loans take 23% of your income')
    expect(by('nospend').kind).toBe('strength')
    expect(r.canFree).toBe(1500)
  })
})
