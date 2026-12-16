import { describe, expect, it } from 'vitest'
import { snapshotFromJson, snapshotToJson } from './json'
import { seed } from './defaults'
import { belongsToOther, emptyMeta, get, live, ownerName, setting, Store, unsynced, type Rec } from './store'

function storeAt(times: number[]) {
  let i = 0
  const saved: string[] = []
  const store = new Store(seed(), (s) => saved.push(snapshotToJson(s)), () => times[Math.min(i++, times.length - 1)])
  return { store, saved }
}

const remote = (id: string, updatedAt: number, fields: Rec['fields'] = {}, deleted = false): Rec => ({
  id, updatedAt, deleted, fields, dirty: false,
})

describe('Store', () => {
  it('starts with the nine default categories, waiting to sync', () => {
    const { store } = storeAt([1000])
    expect(live(store.snap, 'categories').map((r) => r.id)).toEqual([
      'food', 'transport', 'airtime', 'household', 'personal', 'entertainment', 'family', 'health', 'other',
    ])
    expect(unsynced(store.snap)).toBe(9)
  })

  it('saves every change and stamps it later than the last one, even if the clock goes back', () => {
    const { store, saved } = storeAt([5000, 4000])
    store.put('transactions', 't1', { date: '2026-12-01', amount: 100, cat_id: 'food' })
    store.patch('transactions', 't1', { amount: 150 })
    const r = store.snap.data.transactions!.t1
    expect(r.updatedAt).toBe(5001)
    expect(r.fields).toEqual({ date: '2026-12-01', amount: 150, cat_id: 'food' })
    expect(saved).toHaveLength(2)
  })

  it('keeps a deletion as a marker so other devices remove it too', () => {
    const { store } = storeAt([100, 200])
    store.put('transactions', 't1', { amount: 1 })
    store.delete('transactions', 't1')
    expect(get(store.snap, 'transactions', 't1')).toBeUndefined()
    expect(store.snap.data.transactions!.t1).toMatchObject({ deleted: true, dirty: true, updatedAt: 200 })
  })

  it('sends oldest changes first and clears only what was not changed again', () => {
    const { store } = storeAt([10, 20, 30])
    store.put('transactions', 'a', { amount: 1 })
    store.put('transactions', 'b', { amount: 2 })
    const batch = store.dirtyBatch(2)
    expect(batch.map(([, r]) => r.id)).toEqual(['food', 'transport']) // the seed categories are older still
    const txBatch = store.dirtyBatch(100).filter(([c]) => c === 'transactions')
    store.patch('transactions', 'b', { amount: 3 })
    store.markSent(txBatch)
    expect(store.snap.data.transactions!.a.dirty).toBe(false)
    expect(store.snap.data.transactions!.b.dirty).toBe(true)
  })

  it('takes remote changes unless this browser has a newer unsynced one', () => {
    const { store } = storeAt([500])
    store.put('transactions', 'mine', { amount: 1 })
    store.applyRemote(
      [
        ['transactions', remote('mine', 400, { amount: 9 })],
        ['transactions', remote('theirs', 300, { amount: 7 })],
        ['categories', remote('food', 2, { name: 'Chakula' })],
      ],
      42,
      999,
    )
    expect(get(store.snap, 'transactions', 'mine')!.fields.amount).toBe(1)
    expect(get(store.snap, 'transactions', 'theirs')!.fields.amount).toBe(7)
    expect(get(store.snap, 'categories', 'food')!.fields.name).toBe('Chakula')
    expect(store.snap.meta.cursor).toBe(42)
    expect(store.snap.meta.lastSyncAt).toBe(999)
  })

  it('round-trips through the saved JSON, sign-in and settings included', () => {
    const { store } = storeAt([700])
    store.setSetting('start_day', 25)
    store.signedIn('tok', { username: 'Isaya', phone: null }, seed)
    const back = snapshotFromJson(snapshotToJson(store.snap))
    expect(back).toEqual(store.snap)
    expect(setting(back, 'start_day')).toBe(25)
  })

  it('drops the token but keeps the data when the server signs this browser out', () => {
    const { store } = storeAt([1])
    store.signedIn('tok', { username: 'isaya', phone: null }, seed)
    store.tokenRevoked()
    expect(store.snap.meta.token).toBeNull()
    expect(store.snap.meta.username).toBe('isaya')
    expect(live(store.snap, 'categories')).toHaveLength(9)
  })

  it('keeps the data when the same account signs in again, and replaces it for a different one', () => {
    const { store } = storeAt([10, 20, 30])
    store.signedIn('tok1', { username: 'isaya', phone: null }, seed)
    store.put('transactions', 't1', { amount: 100 })
    store.tokenRevoked()
    store.signedIn('tok2', { username: 'ISAYA', phone: null }, seed)
    expect(get(store.snap, 'transactions', 't1')).toBeDefined()
    expect(store.snap.meta).toMatchObject({ token: 'tok2', username: 'isaya' })
    store.tokenRevoked()
    store.signedIn('tok3', { username: 'neema', phone: null }, seed)
    expect(get(store.snap, 'transactions', 't1')).toBeUndefined()
    expect(store.snap.meta).toMatchObject({ token: 'tok3', username: 'neema', cursor: 0 })
  })

  it('reads a saved copy from the phone sign-in days (no username) and still knows whose it is', () => {
    const old = JSON.stringify({ v: 1, meta: { token: 't', phone: '+254700000001', cursor: 5, last_sync_at: null }, data: {} })
    const s = snapshotFromJson(old)
    expect(s.meta).toMatchObject({ token: 't', username: null, phone: '+254700000001', cursor: 5 })
    expect(ownerName(s.meta)).toBe('+254700000001')
    expect(belongsToOther(s.meta, { username: null, phone: '+254700000001' })).toBe(false)
    expect(belongsToOther(s.meta, { username: 'isaya', phone: null })).toBe(true)
  })

  it('lets data that belongs to no one yet go into whichever account signs in', () => {
    expect(belongsToOther(emptyMeta, { username: 'isaya', phone: null })).toBe(false)
    expect(belongsToOther({ ...emptyMeta, username: 'isaya' }, { username: 'Isaya', phone: null })).toBe(false)
    expect(belongsToOther({ ...emptyMeta, username: 'isaya' }, { username: 'juma', phone: null })).toBe(true)
  })
})
