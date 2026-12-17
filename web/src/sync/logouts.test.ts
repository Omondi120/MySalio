import { describe, expect, it } from 'vitest'
import { ApiError } from './api'
import { LogoutQueue, type KeyValue } from './logouts'

function memory(): KeyValue & { map: Map<string, string> } {
  const map = new Map<string, string>()
  return { map, getItem: (k) => map.get(k) ?? null, setItem: (k, v) => void map.set(k, v), removeItem: (k) => void map.delete(k) }
}

/** A server that is offline until [online] is set; it records each sign-out it receives. */
function server() {
  const s = { online: false, ended: [] as string[], status: 0 }
  const api = {
    logout: async (token: string) => {
      if (!s.online) throw new ApiError(s.status, "Can't reach MySalio.")
      s.ended.push(token)
      return {}
    },
  }
  return { s, api }
}

describe('signing out while offline', () => {
  it('queues the sign-out and sends it once back online', async () => {
    const { s, api } = server()
    const kv = memory()
    const q = new LogoutQueue(api, kv)
    expect(await q.logout('tok-a')).toBe(false)
    expect(q.pending()).toEqual(['tok-a'])

    await q.retry() // still offline: stays queued
    expect(q.pending()).toEqual(['tok-a'])

    s.online = true
    await q.retry()
    expect(s.ended).toEqual(['tok-a'])
    expect(q.pending()).toEqual([])
    expect(kv.map.size).toBe(0)
  })

  it('keeps it across a reload, retries server errors, and drops one the server says is already gone', async () => {
    const { s, api } = server()
    const kv = memory()
    await new LogoutQueue(api, kv).logout('tok-b')
    s.status = 503
    await new LogoutQueue(api, kv).logout('tok-c')
    const reopened = new LogoutQueue(api, kv) // the app opened again later
    expect(reopened.pending()).toEqual(['tok-b', 'tok-c'])

    const gone = new LogoutQueue({ logout: async () => { throw new ApiError(401, 'Signed out') } }, kv)
    await gone.retry()
    expect(gone.pending()).toEqual([])
  })

  it('signs out at once when online, and never breaks when storage is unavailable', async () => {
    const { s, api } = server()
    s.online = true
    expect(await new LogoutQueue(api, memory()).logout('tok-d')).toBe(true)
    s.online = false
    expect(await new LogoutQueue(api, null).logout('tok-e')).toBe(false)
  })
})
