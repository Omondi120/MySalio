import { recFromJson, recToJson, type RecJson } from '../data/json'
import { COLS, type Col, type Rec, type Store } from '../data/store'
import { ApiError, type Api } from './api'
import { L } from '../app/lang'

/** What one sync did. [problem] is a message to show, or null when all went well. */
export interface SyncResult {
  sent: number
  received: number
  rejected: number
  problem: string | null
}

const BATCH = 500
const MAX_ROUNDS = 20

/**
 * Sends this browser's unsynced changes and takes everyone else's, in rounds of at most BATCH records, until nothing
 * is left either way. One sync runs at a time. The same steps as Android's SyncEngine.
 */
export class SyncEngine {
  private running: Promise<SyncResult> | null = null

  constructor(
    private store: Store,
    private api: Api,
    private clock: () => number = Date.now,
  ) {}

  sync(): Promise<SyncResult> {
    // A second call while one is running waits for it, then runs again to pick up anything changed meanwhile
    const next = (this.running ?? Promise.resolve(null)).then(() => this.runRounds())
    this.running = next.finally(() => {
      if (this.running === tracked) this.running = null
    })
    const tracked = this.running
    return next
  }

  private async runRounds(): Promise<SyncResult> {
    let sent = 0
    let received = 0
    let rejected = 0
    for (let round = 0; round < MAX_ROUNDS; round++) {
      const token = this.store.snap.meta.token
      if (!token) return { sent, received, rejected, problem: L('Not signed in.', 'Hujaingia.') }
      const batch = this.store.dirtyBatch(BATCH)
      const changes: Record<string, RecJson[]> = {}
      for (const [col, rec] of batch) (changes[col] ??= []).push(recToJson(rec))
      let res: Record<string, unknown>
      try {
        res = await this.api.sync(token, { since: this.store.snap.meta.cursor, changes })
      } catch (e) {
        if (e instanceof ApiError) {
          if (e.status === 401) this.store.tokenRevoked()
          return { sent, received, rejected, problem: e.message }
        }
        throw e
      }
      // Signed out (or into another account) while the request was out: its answer belongs to nobody here now
      if (this.store.snap.meta.token !== token) return { sent, received, rejected, problem: null }
      // A captive Wi-Fi page or a misrouted URL can answer 200 with something else: nothing is marked sent
      if (typeof res.cursor !== 'number' || typeof res.changes !== 'object' || res.changes === null)
        return { sent, received, rejected, problem: L("MySalio didn't answer properly. Your changes are kept and will be sent again.", 'MySalio haikujibu ipasavyo. Mabadiliko yako yamehifadhiwa na yatatumwa tena.') }
      this.store.markSent(batch) // rejected records leave the queue too, so they can't block every sync
      sent += Number(res.applied ?? 0) + Number(res.stale ?? 0)
      rejected += Array.isArray(res.rejected) ? res.rejected.length : 0

      const incoming: [Col, Rec][] = []
      const got = res.changes as Record<string, unknown>
      for (const col of COLS) {
        const list = got[col]
        if (!Array.isArray(list)) continue
        // A malformed record is skipped rather than stopping every sync after it
        for (const o of list) if (o && typeof o === 'object' && typeof (o as RecJson).id === 'string') incoming.push([col, recFromJson(o as RecJson)])
      }
      this.store.applyRemote(incoming, res.cursor, this.clock())
      received += incoming.length

      if (res.has_more !== true && this.store.dirtyBatch(1).length === 0) {
        const problem = rejected > 0 ? `${rejected} change${rejected === 1 ? '' : 's'} couldn't be saved to your account.` : null
        return { sent, received, rejected, problem }
      }
    }
    return { sent, received, rejected, problem: L("Still syncing: there's more to send. Try again.", 'Bado inasawazisha: kuna zaidi ya kutuma. Jaribu tena.') }
  }
}
