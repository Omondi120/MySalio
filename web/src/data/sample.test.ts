import { describe, expect, it } from 'vitest'
import { compute } from './budget'
import { sample, vary } from './sample'
import { live, str, unsynced, type Snapshot } from './store'

const tx = (s: Snapshot) => live(s, 'transactions')

describe('test data: a made-up 2026 up to today (same records as Android SampleTest)', () => {
  it('covers every month from January, never future-dated, nothing waiting to sync', () => {
    const s = sample('2026-12-16', 1)
    expect(live(s, 'months').map((m) => m.id).sort()).toEqual(Array.from({ length: 12 }, (_, i) => `2026-${String(i + 1).padStart(2, '0')}`))
    expect(live(s, 'budget_lines')).toHaveLength(12 * 8)
    expect(tx(s)).toHaveLength(393)
    expect(tx(s).every((t) => str(t, 'date')! <= '2026-12-16')).toBe(true)
    expect(tx(s).filter((t) => str(t, 'date')!.startsWith('2026-12'))).toHaveLength(21)
    expect(unsynced(s)).toBe(0)
  })

  it('keeps the December figures the app is tested with: 9,950 spent, 6,550 left', () => {
    const m = compute(sample('2026-12-16', 1), '2026-12-16').months['2026-12']
    expect(m.spent).toBe(9950)
    expect(Math.round(m.spendable)).toBe(6550)
  })

  it('mid-year it stops at today, with the same amounts as Android', () => {
    const s = sample('2026-03-09', 1)
    expect(live(s, 'months').map((m) => m.id).sort()).toEqual(['2026-01', '2026-02', '2026-03'])
    expect(live(s, 'extra_incomes')).toHaveLength(0) // March's side gig is on the 10th
    expect(tx(s).some((t) => ['2026-02-29', '2026-02-30'].includes(str(t, 'date')!))).toBe(false)
    expect(vary(1000, 12, 2)).toBe(1000)
    expect(vary(1000, 1, 2)).toBe(850)
    expect(vary(50, 4, 0)).toBe(50)
    const jan = tx(s).filter((t) => str(t, 'date')!.startsWith('2026-01')).reduce((a, t) => a + (t.fields.amount as number), 0)
    expect(jan).toBe(16750)
  })
})
