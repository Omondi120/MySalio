import { ApiError, type Api } from './api'

/** Where queued sign-outs are kept: the browser's localStorage, or a stand-in in tests. */
export interface KeyValue {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
  removeItem(key: string): void
}

const KEY = 'mysalio.logoutQueue'

/**
 * Signing out while offline: the budget leaves this browser straight away, but the server still accepts the old
 * sign-in until it hears about it. The sign-in waits in a short queue and is sent again when the browser is back
 * online or the app opens, until the server confirms (or says it had already ended). Android does the same
 * (MySalioApplication.logoutLater).
 */
export class LogoutQueue {
  private retrying = false

  constructor(
    private api: Pick<Api, 'logout'>,
    private kv: KeyValue | null,
  ) {}

  pending(): string[] {
    try {
      const v = JSON.parse(this.kv?.getItem(KEY) ?? '[]')
      return Array.isArray(v) ? v.filter((t): t is string => typeof t === 'string') : []
    } catch {
      return []
    }
  }

  private save(tokens: string[]) {
    try {
      if (tokens.length) this.kv?.setItem(KEY, JSON.stringify(tokens.slice(-5)))
      else this.kv?.removeItem(KEY)
    } catch {
      /* storage blocked: the sign-in still expires on the server in time */
    }
  }

  /** Ends [token]'s sign-in on the server; if it can't be reached now, queues it. True when done now. */
  async logout(token: string): Promise<boolean> {
    try {
      await this.api.logout(token)
      return true
    } catch (e) {
      // No connection or a server problem: later. Anything else (401: it had already ended) is final.
      if (e instanceof ApiError && (e.status === 0 || e.status >= 500)) {
        this.save([...this.pending().filter((t) => t !== token), token])
        return false
      }
      return true
    }
  }

  /** Sends the sign-outs that couldn't be sent before. */
  async retry(): Promise<void> {
    if (this.retrying) return
    this.retrying = true
    try {
      for (const token of this.pending()) {
        this.save(this.pending().filter((t) => t !== token))
        await this.logout(token) // queues it again if it still can't be sent
      }
    } finally {
      this.retrying = false
    }
  }
}
