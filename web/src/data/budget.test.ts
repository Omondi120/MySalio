/*
 * The web app stores records in the backend's format and hands them to the shared Kotlin core. These tests feed the
 * old web app's recorded scenarios (core/testdata/golden.json) through records → core and check the numbers match,
 * exactly as Android's BudgetMapperTest does.
 */
import { describe, expect, it } from 'vitest'
import goldenJson from '../../../core/testdata/golden.json'
import { compute } from './budget'
import { emptyMeta, type Col, type Fields, type Snapshot } from './store'

type Any = Record<string, any> // eslint-disable-line @typescript-eslint/no-explicit-any
const golden = goldenJson as unknown as { scenarios: Any[] }

/** A golden scenario's budget (old web app format) as the records this app would store. */
function recordsOf(st: Any): Snapshot {
  const data: Snapshot['data'] = {}
  const add = (col: Col, id: string, fields: Fields) => {
    ;(data[col] ??= {})[id] = { id, updatedAt: 1, deleted: false, fields, dirty: false }
  }
  st.cats.forEach((c: Any, i: number) => add('categories', c.id, { carry: c.carry, position: i }))
  for (const [ym, m] of Object.entries<Any>(st.months)) {
    add('months', ym, { ym, income: m.income })
    m.extra.forEach((x: Any, i: number) => add('extra_incomes', `${ym}-x${i}`, { ym, amount: x.amount, date: x.date }))
    m.lines.forEach((l: Any, i: number) =>
      add('budget_lines', `${ym}-${l.id}`, {
        ym,
        type: l.type,
        amount: l.amount,
        cat_id: l.catId ?? null,
        kind: l.loan ? 'loan' : null,
        paid: l.paid,
        paid_amt: l.paidAmt ?? null,
        due: l.due ?? null,
        goal_id: l.goalId ?? null,
        position: i,
      }),
    )
  }
  for (const t of st.tx) add('transactions', t.id, { date: t.date, amount: t.amount, cat_id: t.catId })
  for (const g of st.goals) {
    add('goals', g.id, { target: g.target, start: g.start, by_ym: g.by ?? null })
    g.moves.forEach((mv: Any, j: number) => add('goal_moves', `${g.id}-m${j}`, { goal_id: g.id, amount: mv.amount }))
  }
  add('settings', 'start_day', { value: st.startDay })
  return { data, meta: { ...emptyMeta } }
}

const near = (what: string, expected: number, actual: number) =>
  expect(Math.abs(expected - actual), `${what}: expected ${expected} but was ${actual}`).toBeLessThanOrEqual(
    1e-6 * Math.max(1, Math.abs(expected)),
  )

describe('the shared core in the browser', () => {
  it('gives every recorded web app scenario the same numbers', () => {
    expect(golden.scenarios.length).toBeGreaterThanOrEqual(10)
    for (const sc of golden.scenarios) {
      const name: string = sc.name
      const v = compute(recordsOf(sc.state), sc.today, sc.months.map((m: Any) => m.ym))
      expect(v.currentMonth, name).toBe(sc.cur)

      for (const m of sc.months) {
        const c = v.months[m.ym]
        const p = `${name} ${m.ym}`
        expect(c.hasPlan, `${p} hasPlan`).toBe(m.hasPlan)
        near(`${p} spendable`, m.spendable, c.spendable)
        near(`${p} dailyGuide`, m.dailyGuide, c.dailyGuide)
        near(`${p} safeToday`, m.safeToday, c.safeToday)
        near(`${p} unpaidFixed`, m.unpaidFixed, c.unpaidFixed)
        near(`${p} unallocated`, m.unallocated, c.unallocated)
        expect(c.cats.length, `${p} cats`).toBe(m.cats.length)
        m.cats.forEach((x: Any, k: number) => {
          near(`${p} cat ${k} left`, x.left, c.cats[k].left)
          near(`${p} cat ${k} carried`, x.carried, c.cats[k].carried)
        })
      }

      const f = sc.forecast
      if (f == null) expect(v.forecast, `${name} forecast`).toBeNull()
      else if (f.early) expect(v.forecast?.kind, `${name} early`).toBe('too_early')
      else {
        expect(v.forecast?.kind, `${name} forecast`).toBe('ready')
        if (v.forecast?.kind === 'ready') {
          near(`${name} forecast end`, f.end, v.forecast.end)
          expect(v.forecast.ok, `${name} forecast ok`).toBe(f.ok)
        }
      }

      for (const g of sc.goals) {
        near(`${name} goal ${g.id} saved`, g.saved, v.goals[g.id].saved)
        expect(v.goals[g.id].state, `${name} goal ${g.id} state`).toBe(g.kind)
      }
    }
  })

  it('shows the December test data headline numbers', () => {
    const sc = golden.scenarios[0]
    expect(sc.name).toBe('sample')
    const v = compute(recordsOf(sc.state), '2026-12-13')
    expect(v.forecast?.kind).toBe('ready')
    if (v.forecast?.kind === 'ready') {
      expect(Math.round(v.forecast.end)).toBe(-3908)
      expect(v.forecast.ok).toBe(false)
    }
  })

  it('leaves out deleted records and unknown line types', () => {
    const rec = (id: string, fields: Fields, deleted = false) => ({ id, updatedAt: 1, deleted, fields, dirty: false })
    const s: Snapshot = {
      data: {
        months: { '2026-12': rec('2026-12', { ym: '2026-12', income: 1000 }) },
        transactions: {
          a: rec('a', { date: '2026-12-02', amount: 100, cat_id: 'food' }),
          b: rec('b', { date: '2026-12-02', amount: 900, cat_id: 'food' }, true),
        },
        budget_lines: { x: rec('x', { ym: '2026-12', type: 'mystery', amount: 5 }) },
      },
      meta: { ...emptyMeta },
    }
    const v = compute(s, '2026-12-10')
    const m = v.months['2026-12']
    expect(m.spent).toBe(100)
    expect(m.fixedTotal + m.saveTotal + m.limitTotal).toBe(0) // the "mystery" line is ignored
    expect(v.startDay).toBe(1)
  })
})
