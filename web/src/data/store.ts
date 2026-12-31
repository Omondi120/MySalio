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

/**
 * [username] is who this browser's data belongs to; [phone] is kept for accounts made with the old phone + SMS
 * sign-in (they have no username), so people already signed in still see who they are.
 */
export interface Meta {
  token: string | null
  username: string | null
  phone: string | null
  cursor: number
  lastSyncAt: number | null
  /** This browser holds "Try it with test data" (data/sample.ts), not a real budget: never synced, no sign-in until erased. */
  sample: boolean
}

export interface Snapshot {
  data: Partial<Record<Col, Record<string, Rec>>>
  meta: Meta
}

export const emptyMeta: Meta = { token: null, username: null, phone: null, cursor: 0, lastSyncAt: null, sample: false }

/** Nothing planned or spent yet: the only time test data is offered (besides reloading it). */
export const isEmptyBudget = (s: Snapshot): boolean =>
  live(s, 'months').length === 0 && live(s, 'transactions').length === 0 && live(s, 'budget_lines').length === 0

/** Who an account is: the server's `user` ({ username, phone }, either may be null). */
export interface Owner {
  username: string | null
  phone: string | null
}

/** The name to show for the signed-in account: the username, or the phone for old phone accounts. */
export const ownerName = (m: Meta): string | null => m.username ?? m.phone

/**
 * Whether this browser's data belongs to a different account than [user]. Data that belongs to no one yet (never
 * signed in) goes into whichever account signs in; data of another account must not be mixed into this one.
 */
export function belongsToOther(m: Meta, user: Owner): boolean {
  if (m.username == null && m.phone == null) return false
  if (m.username != null && user.username != null) return m.username.toLowerCase() !== user.username.toLowerCase()
  if (m.phone != null && user.phone != null) return m.phone !== user.phone
  return true
}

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

  /**
   * Changes some fields of an existing record (or creates it with just those). A record deleted meanwhile (by another
   * device, say) stays deleted: bringing back only the edited fields would leave a broken half of it.
   */
  patch(col: Col, id: string, changes: Fields): void {
    this.update((s) => {
      if (s.data[col]?.[id]?.deleted) return s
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

  /**
   * Signed in as [user]. If this browser holds another account's budget (e.g. left after that account was signed out
   * elsewhere), it is replaced with [fresh] first, so the two accounts' data never mix.
   */
  signedIn(token: string, user: Owner, fresh: () => Snapshot): void {
    this.update((s) => {
      // Test data never goes into an account: sign-in waits until it is erased
      if (s.meta.sample) return s
      const base = belongsToOther(s.meta, user) ? fresh() : s
      const username = user.username ? user.username.toLowerCase() : null
      return { ...base, meta: { ...base.meta, token, username, phone: user.phone } }
    })
  }

  /** The server no longer accepts this sign-in: keep the data, drop the token. */
  tokenRevoked(): void {
    this.update((s) => ({ ...s, meta: { ...s.meta, token: null } }))
  }

  /** Replaces what's here with [sample] (the test data). Only while signed out; the language choice is kept by the caller. */
  loadSample(sample: Snapshot): void {
    this.update((s) => (s.meta.token != null ? s : { ...sample, meta: { ...emptyMeta, sample: true } }))
  }

  /**
   * "Start again": erases this browser's own budget for the empty [seed], keeping the language choice. Only while
   * signed out: a signed-in budget also lives in the account (sign out or delete the account to clear it).
   */
  startAgain(seed: Snapshot): boolean {
    let ok = false
    this.update((s) => {
      if (s.meta.token != null) return s
      ok = true
      const lang = s.data.settings?.lang
      if (!lang || lang.deleted) return seed
      return { ...seed, data: { ...seed.data, settings: { ...(seed.data.settings ?? {}), lang } } }
    })
    return ok
  }

  /** Signs out and removes this person's budget from this browser (it stays in their account). */
  wipe(seed: Snapshot): void {
    this.update(() => seed)
  }
}
