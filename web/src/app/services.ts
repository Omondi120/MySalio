/* The one store, API client and sync engine the screens share, and the hooks that read them. */
import { useEffect, useMemo, useState, useSyncExternalStore } from 'react'
import { compute, dateAdd, localToday, type BudgetView } from '../data/budget'
import { seed } from '../data/defaults'
import { snapshotFromJson, snapshotToJson } from '../data/json'
import { Store, type Snapshot } from '../data/store'
import { Api } from '../sync/api'
import { SyncEngine } from '../sync/engine'

/** Kept apart from the old one-file app's storage, which this app never reads or changes. */
const KEY = 'mysalio.v2'

function load(): Snapshot {
  try {
    const text = localStorage.getItem(KEY)
    if (text) return snapshotFromJson(text)
  } catch {
    // unreadable copy: start fresh rather than fail to open
  }
  return seed()
}

export const store = new Store(load(), (s) => {
  try {
    localStorage.setItem(KEY, snapshotToJson(s))
  } catch {
    // storage full or blocked: the change still shows, and sync keeps a copy in the account
  }
})

export const api = new Api(import.meta.env.VITE_API_BASE ?? '/api/')
export const engine = new SyncEngine(store, api)

// Another tab changed the budget: take its copy
window.addEventListener('storage', (e) => {
  if (e.key === KEY && e.newValue) store.wipe(snapshotFromJson(e.newValue))
})

export const useSnapshot = (): Snapshot => useSyncExternalStore(store.subscribe, store.getSnapshot)

/** Today's date, updated when the day changes. */
export function useToday(): { today: string; yesterday: string } {
  const [today, setToday] = useState(localToday)
  useEffect(() => {
    const id = setInterval(() => setToday(localToday()), 30_000)
    return () => clearInterval(id)
  }, [])
  return useMemo(() => ({ today, yesterday: dateAdd(today, -1) }), [today])
}

export function useBudget(snap: Snapshot, today: string, months: string[] = []): BudgetView {
  const key = months.join(',')
  // eslint-disable-next-line react-hooks/exhaustive-deps
  return useMemo(() => compute(snap, today, months), [snap, today, key])
}

export const newId = (): string => crypto.randomUUID()
