import { describe, expect, it } from 'vitest'
import { seed } from './defaults'
import { snapshotFromJson, snapshotToJson } from './json'
import { sample } from './sample'
import { emptyMeta, isEmptyBudget, live, Store, unsynced } from './store'

/** "Try it with test data" in the browser: the same rules as Android's SampleTest. */
describe('loading test data', () => {
  const fresh = () => new Store(seed(), () => {}, () => 1_800_000_000_000)

  it('loads the year, marks it as test data, and nothing waits to sync', () => {
    const s = fresh()
    expect(isEmptyBudget(s.snap)).toBe(true)
    s.loadSample(sample('2026-12-16', 1, s.snap))
    expect(s.snap.meta.sample).toBe(true)
    expect(isEmptyBudget(s.snap)).toBe(false)
    expect(live(s.snap, 'transactions')).toHaveLength(393)
    expect(unsynced(s.snap)).toBe(0)
    // Survives a reload of the page
    expect(snapshotFromJson(snapshotToJson(s.snap)).meta.sample).toBe(true)
    expect(snapshotFromJson(snapshotToJson(seed())).meta.sample).toBe(false)
  })

  it('never goes into an account: no sign-in while it is loaded, and not offered once signed in', () => {
    const s = fresh()
    s.loadSample(sample('2026-12-16', 1, s.snap))
    s.signedIn('token', { username: 'isaya', phone: null }, seed)
    expect(s.snap.meta.token).toBeNull()

    const t = fresh()
    t.signedIn('token', { username: 'isaya', phone: null }, seed)
    t.loadSample(sample('2026-12-16', 1, t.snap))
    expect(t.snap.meta.sample).toBe(false)
    expect(live(t.snap, 'transactions')).toHaveLength(0)
  })

  it('keeps the language, and erasing brings back an empty budget that can sign in', () => {
    const s = fresh()
    s.setSetting('lang', 'sw')
    s.loadSample(sample('2026-12-16', 1, s.snap))
    expect(s.snap.data.settings?.lang?.fields.value).toBe('sw')
    s.wipe({ ...seed(), meta: { ...emptyMeta } })
    expect(s.snap.meta.sample).toBe(false)
    expect(isEmptyBudget(s.snap)).toBe(true)
    s.signedIn('token', { username: 'isaya', phone: null }, seed)
    expect(s.snap.meta.token).toBe('token')
  })

  it('start again empties a real budget, keeps the language, and never touches a signed-in one', () => {
    const s = fresh()
    s.setSetting('lang', 'sw')
    s.setSetting('name', 'Isaya')
    s.put('transactions', 't1', { date: '2026-12-16', amount: 100 })
    expect(isEmptyBudget(s.snap)).toBe(false)
    expect(s.startAgain(seed())).toBe(true)
    expect(isEmptyBudget(s.snap)).toBe(true)
    expect(s.snap.data.settings?.name).toBeUndefined()
    expect(s.snap.data.settings?.lang?.fields.value).toBe('sw')

    s.put('transactions', 't2', { date: '2026-12-16', amount: 100 })
    s.signedIn('token', { username: 'isaya', phone: null }, seed)
    expect(s.startAgain(seed())).toBe(false)
    expect(isEmptyBudget(s.snap)).toBe(false)
  })
})
