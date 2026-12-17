/* The one store, API client and sync engine the screens share, and the hooks that read them. */
import { useEffect, useMemo, useState, useSyncExternalStore } from 'react'
import { compute, dateAdd, localToday, type BudgetView } from '../data/budget'
import { seed } from '../data/defaults'
import { snapshotFromJson, snapshotToJson } from '../data/json'
import { Store, type Snapshot } from '../data/store'
import { Api } from '../sync/api'
import { LogoutQueue } from '../sync/logouts'
import { SyncEngine } from '../sync/engine'

/** Kept apart from the old one-file app's storage, which this app never reads or changes. */
const KEY = 'mysalio.v2'

function load(): Snapshot {
  let text: string | null = null
  try {
    text = localStorage.getItem(KEY)
    if (text) return snapshotFromJson(text)
  } catch {
    // Unreadable copy: keep it aside (never overwritten) and start fresh rather than fail to open
    try {
      if (text) localStorage.setItem(`${KEY}.unreadable-${Date.now()}`, text)
    } catch {
      /* no room to keep it */
    }
  }
  return seed()
}

/** The last save to this browser failed (storage full or blocked): Home says so until a save works again. */
let saveFailed = false
const saveListeners = new Set<() => void>()
export const useSaveFailed = (): boolean =>
  useSyncExternalStore((l) => (saveListeners.add(l), () => saveListeners.delete(l)), () => saveFailed)

export const store = new Store(load(), (s) => {
  let ok = true
  try {
    localStorage.setItem(KEY, snapshotToJson(s))
  } catch {
    ok = false // storage full or blocked: the change still shows, and sync keeps a copy in the account
  }
  if (ok !== !saveFailed) {
    saveFailed = !ok
    saveListeners.forEach((l) => l())
  }
})

export const api = new Api(import.meta.env.VITE_API_BASE ?? '/api/')
export const engine = new SyncEngine(store, api)

/* Sign-outs that couldn't reach the server (offline) are sent again when back online and when the app opens. */
export const logouts = new LogoutQueue(api, typeof localStorage === 'undefined' ? null : localStorage)
export const logout = (token: string): Promise<boolean> => logouts.logout(token)
window.addEventListener('online', () => void logouts.retry())
setTimeout(() => void logouts.retry(), 3000)

// Another tab changed the budget: take its copy
window.addEventListener('storage', (e) => {
  if (e.key !== KEY || !e.newValue) return
  try {
    store.wipe(snapshotFromJson(e.newValue))
  } catch {
    /* a half-written copy from the other tab: the next one will do */
  }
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
