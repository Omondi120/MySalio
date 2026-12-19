import { COLS, live, type Snapshot } from './store'

/** Everything in this browser's budget as one JSON file, in the same layout as the server's /me/export. No sign-in token. */
export function dataFile(s: Snapshot, now: Date): string {
  const data = Object.fromEntries(COLS.map((c) => [c, live(s, c).map((r) => ({ id: r.id, updated_at: r.updatedAt, ...r.fields }))]))
  return JSON.stringify({ app: 'MySalio', exported_at: now.toISOString(), username: s.meta.username, phone: s.meta.phone, data }, null, 2)
}
