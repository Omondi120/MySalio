/*
 * The browser's copy of the budget: the same records, rules and file format as the Android app (android/.../data).
 * Every change is saved straight away, marked unsynced and timestamped, so the latest change wins when devices sync.
 */

export const COLS = [
  'categories', 'months', 'extra_incomes', 'budget_lines', 'transactions', 'goals', 'goal_moves', 'settings',
] as const
export type Col = (typeof COLS)[number]

export type Value = string | number | boolean | null
export type Fields = Record<string, Value>

/** One record. [fields] uses the backend's names (snake_case); [dirty] = changed here, not yet synced. */
export interface Rec {
  id: string
  updatedAt: number
  deleted: boolean
  fields: Fields
  dirty: boolean
}

export interface Meta {
  token: string | null
  phone: string | null
  cursor: number
  lastSyncAt: number | null
}

export interface Snapshot {
  data: Partial<Record<Col, Record<string, Rec>>>
  meta: Meta
}

export const emptyMeta: Meta = { token: null, phone: null, cursor: 0, lastSyncAt: null }

export const all = (s: Snapshot, col: Col): Rec[] => Object.values(s.data[col] ?? {})
export const live = (s: Snapshot, col: Col): Rec[] => all(s, col).filter((r) => !r.deleted)
export const get = (s: Snapshot, col: Col, id: string): Rec | undefined => {
  const r = s.data[col]?.[id]
  return r && !r.deleted ? r : undefined
}
export const setting = (s: Snapshot, key: string): Value | undefined => get(s, 'settings', key)?.fields.value
export const isSignedIn = (s: Snapshot): boolean => s.meta.token != null
export const unsynced = (s: Snapshot): number =>
  COLS.reduce((n, c) => n + all(s, c).filter((r) => r.dirty).length, 0)

export const str = (r: Rec | null | undefined, k: string): string | undefined => {
  const v = r?.fields[k]
  return typeof v === 'string' ? v : undefined
}
export const num = (r: Rec | null | undefined, k: string): number | undefined => {
  const v = r?.fields[k]
  return typeof v === 'number' ? v : undefined
}
export const bool = (r: Rec | null | undefined, k: string): boolean => r?.fields[k] === true

/** A month's plan lines (or any records with a position) in the order they're shown. */
export const byPosition = (a: Rec, b: Rec): number =>
  (num(a, 'position') ?? Number.MAX_SAFE_INTEGER) - (num(b, 'position') ?? Number.MAX_SAFE_INTEGER) || a.updatedAt - b.updatedAt

export class Store {
  private state: Snapshot
  private listeners = new Set<() => void>()

  constructor(
    initial: Snapshot,
    private persist: (s: Snapshot) => void,
    private clock: () => number = Date.now,
  ) {
    this.state = initial
  }

  get snap(): Snapshot {
    return this.state
  }

  /** For React's useSyncExternalStore. */
  subscribe = (fn: () => void): (() => void) => {
    this.listeners.add(fn)
    return () => this.listeners.delete(fn)
  }

  getSnapshot = (): Snapshot => this.state

  private update(f: (s: Snapshot) => Snapshot): void {
    const next = f(this.state)
    if (next === this.state) return
    this.persist(next)
    this.state = next
    this.listeners.forEach((fn) => fn())
  }

  private static with(s: Snapshot, col: Col, rec: Rec): Snapshot {
    return { ...s, data: { ...s.data, [col]: { ...(s.data[col] ?? {}), [rec.id]: rec } } }
  }

  /** A change time later than both the clock and the record's last change, so edits always move forward. */
  private stamp(s: Snapshot, col: Col, id: string): number {
    return Math.max(this.clock(), (s.data[col]?.[id]?.updatedAt ?? 0) + 1)
  }

  /** Creates or replaces a record. */
  put(col: Col, id: string, fields: Fields): void {
    this.update((s) => Store.with(s, col, { id, updatedAt: this.stamp(s, col, id), deleted: false, fields, dirty: true }))
  }

  /** Changes some fields of an existing record (or creates it with just those). */
  patch(col: Col, id: string, changes: Fields): void {
    this.update((s) => {
      const old = get(s, col, id)?.fields ?? {}
      return Store.with(s, col, { id, updatedAt: this.stamp(s, col, id), deleted: false, fields: { ...old, ...changes }, dirty: true })
    })
  }

  delete(col: Col, id: string): void {
    this.update((s) =>
      s.data[col]?.[id] == null ? s : Store.with(s, col, { id, updatedAt: this.stamp(s, col, id), deleted: true, fields: {}, dirty: true }),
    )
  }

  setSetting(key: string, value: Value): void {
    this.put('settings', key, { value })
  }

  /** Records to send, oldest change first. */
  dirtyBatch(max: number): [Col, Rec][] {
    const out: [Col, Rec][] = []
    for (const col of COLS) for (const r of all(this.state, col)) if (r.dirty) out.push([col, r])
    return out.sort((a, b) => a[1].updatedAt - b[1].updatedAt).slice(0, max)
  }

  /** After a push: records unchanged since they were sent are now in sync. */
  markSent(sent: [Col, Rec][]): void {
    this.update((s) => {
      let out = s
      for (const [col, rec] of sent) {
        const now = out.data[col]?.[rec.id]
        if (now && now.dirty && now.updatedAt === rec.updatedAt) out = Store.with(out, col, { ...now, dirty: false })
      }
      return out
    })
  }

  /** Takes records from the server unless this device has a newer unsynced change to them. */
  applyRemote(changes: [Col, Rec][], cursor: number, syncedAt: number): void {
    this.update((s) => {
      let out = s
      for (const [col, rec] of changes) {
        const local = out.data[col]?.[rec.id]
        if (local && local.dirty && local.updatedAt > rec.updatedAt) continue
        out = Store.with(out, col, { ...rec, dirty: false })
      }
      return { ...out, meta: { ...out.meta, cursor, lastSyncAt: syncedAt } }
    })
  }

  signedIn(token: string, phone: string): void {
    this.update((s) => ({ ...s, meta: { ...s.meta, token, phone } }))
  }

  /** The server no longer accepts this sign-in: keep the data, drop the token. */
  tokenRevoked(): void {
    this.update((s) => ({ ...s, meta: { ...s.meta, token: null } }))
  }

  /** Signs out and removes this person's budget from this browser (it stays in their account). */
  wipe(seed: Snapshot): void {
    this.update(() => seed)
  }
}
