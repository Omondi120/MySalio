import { describe, expect, it } from 'vitest'
import { seed } from '../data/defaults'
import { Store, live, unsynced } from '../data/store'
import { parseKes } from '../app/format'
import { Api } from './api'
import { SyncEngine } from './engine'

/** A signed-in store with one unsynced purchase, and an engine whose server answers with [answer]. */
function setup(answer: (store: Store) => Response | Promise<Response>) {
  const store = new Store(seed(), () => {})
  store.signedIn('tok-1', { username: 'isaya', phone: null }, seed)
  store.put('transactions', 't1', { date: '2026-12-17', amount: 150, cat_id: 'food' })
  const api = new Api('/api/', (async () => answer(store)) as typeof fetch)
  return { store, engine: new SyncEngine(store, api) }
}

const ok = (body: unknown) => new Response(JSON.stringify(body), { status: 200 })

describe('sync engine: answers it must not trust', () => {
  it('keeps changes unsent when a 200 answer is not a sync reply (a Wi-Fi login page, say)', async () => {
    const { store, engine } = setup(() => new Response('<html>Log in to the Wi-Fi</html>', { status: 200 }))
    const before = unsynced(store.snap)
    const r = await engine.sync()
    expect(r.problem).toMatch(/didn't answer properly/)
    expect(unsynced(store.snap)).toBe(before)
  })

  it('drops the answer if the person signed out while it was on its way', async () => {
    const { store, engine } = setup((s) => {
      s.wipe(seed()) // signed out mid-request
      return ok({ applied: 1, stale: 0, rejected: [], cursor: 9, has_more: false, changes: { transactions: [{ id: 'other', updated_at: 5, date: '2026-12-01', amount: 99, cat_id: 'food' }] } })
    })
    await engine.sync()
    expect(live(store.snap, 'transactions')).toEqual([]) // nothing of the old account lands in the wiped browser
    expect(store.snap.meta.cursor).toBe(0)
  })

  it('skips malformed records instead of failing every sync after them', async () => {
    const { store, engine } = setup(() =>
      ok({ applied: 1, stale: 0, rejected: [], cursor: 3, has_more: false, changes: { transactions: [null, 'x', { id: 'good', updated_at: 5, date: '2026-12-02', amount: 10, cat_id: 'food' }], months: { not: 'a list' } } }),
    )
    const r = await engine.sync()
    expect(r.problem).toBeNull()
    expect(live(store.snap, 'transactions').map((t) => t.id).sort()).toEqual(['good', 't1'])
    expect(store.snap.meta.cursor).toBe(3)
  })
})

describe('edits and amounts', () => {
  it('does not bring back half of a record another device deleted', () => {
    const store = new Store(seed(), () => {})
    store.put('budget_lines', 'l1', { ym: '2026-12', type: 'spend', cat_id: 'food', amount: 5000 })
    store.applyRemote([['budget_lines', { id: 'l1', updatedAt: Date.now() + 10_000, deleted: true, fields: {}, dirty: false }]], 1, Date.now())
    store.patch('budget_lines', 'l1', { amount: 6000 })
    expect(store.snap.data.budget_lines!.l1.deleted).toBe(true)
  })

  it('reads shillings only: cents after a point are dropped', () => {
    expect(parseKes('1500.50')).toBe(1500)
    expect(parseKes('1,500')).toBe(1500)
    expect(parseKes('')).toBeNull()
  })
})
