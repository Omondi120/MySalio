/* Records and snapshots to and from JSON: the backend's record format, and the saved copy (same as Android's file). */
import { COLS, emptyMeta, type Col, type Fields, type Rec, type Snapshot, type Value } from './store'

export type RecJson = { id: string; updated_at: number; deleted?: boolean } & Record<string, unknown>

const RESERVED = new Set(['id', 'updated_at', 'deleted', 'version', 'dirty'])

/** A record as the backend expects it: {id, updated_at, deleted, ...fields}. */
export function recToJson(r: Rec): RecJson {
  return r.deleted ? { id: r.id, updated_at: r.updatedAt, deleted: true } : { id: r.id, updated_at: r.updatedAt, ...r.fields }
}

function plain(v: unknown): Value {
  if (v == null) return null
  if (typeof v === 'number') return Math.trunc(v)
  if (typeof v === 'string' || typeof v === 'boolean') return v
  return String(v)
}

export function recFromJson(o: RecJson, dirty = false): Rec {
  const fields: Fields = {}
  for (const [k, v] of Object.entries(o)) if (!RESERVED.has(k)) fields[k] = plain(v)
  // A missing or odd timestamp counts as the oldest possible, so it can't break "latest change wins" (NaN never compares)
  const at = Number(o.updated_at)
  return { id: String(o.id), updatedAt: Number.isFinite(at) ? at : 0, deleted: o.deleted === true, fields, dirty }
}

export function snapshotToJson(s: Snapshot): string {
  const data: Record<string, unknown[]> = {}
  for (const col of COLS) {
    const m = s.data[col]
    if (m) data[col] = Object.values(m).map((r) => (r.dirty ? { ...recToJson(r), dirty: true } : recToJson(r)))
  }
  const { token, username, phone, cursor, lastSyncAt, sample } = s.meta
  return JSON.stringify({ v: 1, meta: { token, username, phone, cursor, last_sync_at: lastSyncAt, ...(sample ? { sample: true } : {}) }, data })
}

export function snapshotFromJson(text: string): Snapshot {
  const o = JSON.parse(text) as { meta?: Record<string, unknown>; data?: Record<string, RecJson[]> }
  const m = o.meta ?? {}
  const data: Snapshot['data'] = {}
  for (const [col, arr] of Object.entries(o.data ?? {})) {
    if (!(COLS as readonly string[]).includes(col)) continue
    const recs: Record<string, Rec> = {}
    for (const ro of arr) {
      const r = recFromJson(ro, ro.dirty === true)
      recs[r.id] = r
    }
    data[col as Col] = recs
  }
  return {
    data,
    meta: {
      ...emptyMeta,
      token: typeof m.token === 'string' && m.token ? m.token : null,
      username: typeof m.username === 'string' && m.username ? m.username : null,
      phone: typeof m.phone === 'string' && m.phone ? m.phone : null,
      cursor: typeof m.cursor === 'number' ? m.cursor : 0,
      lastSyncAt: typeof m.last_sync_at === 'number' ? m.last_sync_at : null,
      sample: m.sample === true,
    },
  }
}
