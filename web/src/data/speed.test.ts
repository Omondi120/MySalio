/*
 * Speed: the work behind each screen, timed on the full sample year (about 400 purchases) and on five times that
 * (about 2,000, years of heavy use). Each figure is the median of several runs on this computer; a phone is slower,
 * so the limits leave plenty of room. The timings are printed for the audit report.
 */
import { describe, expect, it } from 'vitest'
import { compute } from './budget'
import { coach } from './coach'
import { scopeOf, txOf } from './insights'
import { sample } from './sample'
import type { Rec, Snapshot } from './store'
import { year } from './year'

const TODAY = '2026-12-16'
const MONTHS = Array.from({ length: 12 }, (_, i) => `2026-${String(i + 1).padStart(2, '0')}`)
const names = { kes: (v: number) => `KES ${v}`, cat: (id: string) => id, date: (d: string) => d }

/** The sample with every purchase repeated [n] times (new ids), as if someone logged far more. */
function heavier(n: number): Snapshot {
  const s = sample(TODAY, 1)
  const tx: Record<string, Rec> = {}
  for (const r of Object.values(s.data.transactions ?? {})) for (let k = 0; k < n; k++) tx[`${r.id}-${k}`] = { ...r, id: `${r.id}-${k}` }
  return { ...s, data: { ...s.data, transactions: tx } }
}

function median(f: () => unknown, runs = 9): number {
  f() // warm up
  const t: number[] = []
  for (let i = 0; i < runs; i++) {
    const a = performance.now()
    f()
    t.push(performance.now() - a)
  }
  return t.sort((x, y) => x - y)[Math.floor(runs / 2)]
}

function time(s: Snapshot) {
  const view = compute(s, TODAY, MONTHS)
  const all = txOf(s)
  return {
    purchases: all.length,
    home: median(() => compute(s, TODAY)), // Home and Budget: this month
    records: median(() => compute(s, TODAY, MONTHS)), // every month of the year
    insights: median(() => scopeOf(view, txOf(s), '2026-01', ['2026-01-01', TODAY], TODAY)),
    year: median(() => year(s, TODAY, '2026')),
    coach: median(() => coach(s, TODAY, names)),
  }
}

describe('speed with a full year of data', () => {
  it('works out every screen fast with the sample year and with five times as much', () => {
    const one = time(sample(TODAY, 1))
    const five = time(heavier(5))
    console.log('speed (ms, median)', JSON.stringify({ year: one, fiveTimes: five }, (_, v) => (typeof v === 'number' ? Math.round(v * 10) / 10 : v)))
    expect(one.purchases).toBe(393)
    expect(five.purchases).toBe(393 * 5)
    // Alone, each piece takes a few to ~25 ms here; with the other test files running at once, up to ~4x that. The
    // limits catch a real slowdown (work growing faster than the data), not a busy computer.
    for (const k of ['home', 'records', 'insights', 'year', 'coach'] as const) {
      expect(one[k]).toBeLessThan(250)
      expect(five[k]).toBeLessThan(600)
    }
  }, 30_000) // many repeats: the default 5 s runs out on a busy computer. The limits above are the check
})
