import { TERMS_VERSION } from '../app/legal'
import { describe, expect, it } from 'vitest'
import { Api, ApiError } from './api'

type Sent = { url: string; method: string; headers: Record<string, string>; body: unknown }

/** An Api whose server answers [status] with [body] (and [headers]), recording what was sent. */
function apiAnswering(status: number, body: unknown, headers: Record<string, string> = {}) {
  const sent: Sent[] = []
  const fetcher = (async (input: RequestInfo | URL, init?: RequestInit) => {
    sent.push({
      url: String(input),
      method: init?.method ?? 'GET',
      headers: (init?.headers ?? {}) as Record<string, string>,
      body: init?.body ? JSON.parse(String(init.body)) : null,
    })
    return new Response(body == null ? null : JSON.stringify(body), { status, headers })
  }) as typeof fetch
  return { api: new Api('/api/', fetcher), sent }
}

const user = { id: 7, username: 'isaya', phone: null, created_at: '2026-12-16T08:00:00Z' }

async function failure(p: Promise<unknown>): Promise<ApiError> {
  try {
    await p
  } catch (e) {
    if (e instanceof ApiError) return e
    throw e
  }
  throw new Error('expected the call to fail')
}

describe('Api (docs/auth-password.md)', () => {
  it('registers with username, password and the device name, and returns the recovery code', async () => {
    const { api, sent } = apiAnswering(201, { token: 'T1', recovery_code: 'ABCD-EFGH-JKLM-NPQR', user })
    const r = await api.register('isaya', 'mango-tree-42')
    expect(sent[0]).toMatchObject({
      url: '/api/auth/register',
      method: 'POST',
      body: { username: 'isaya', password: 'mango-tree-42', device_name: 'MySalio web', terms_version: TERMS_VERSION },
    })
    expect(sent[0].headers.Authorization).toBeUndefined()
    expect(r).toEqual({ token: 'T1', user: { id: 7, username: 'isaya', phone: null }, recoveryCode: 'ABCD-EFGH-JKLM-NPQR' })
  })

  it('logs in; there is no recovery code then', async () => {
    const { api, sent } = apiAnswering(200, { token: 'T2', user })
    const r = await api.login('isaya', 'mango-tree-42')
    expect(sent[0]).toMatchObject({ url: '/api/auth/login', body: { username: 'isaya', password: 'mango-tree-42', device_name: 'MySalio web' } })
    expect(r.recoveryCode).toBeNull()
    expect(r.token).toBe('T2')
  })

  it('asks for a reset code and passes on the server message', async () => {
    const { api, sent } = apiAnswering(200, { sent: true, message: 'Check the notification on your phone.' })
    expect(await api.forgot('isaya')).toBe('Check the notification on your phone.')
    expect(sent[0]).toMatchObject({ url: '/api/auth/forgot', body: { username: 'isaya' } })
  })

  it('resets with the phone code or with the recovery code', async () => {
    const a = apiAnswering(200, { token: 'T3', recovery_code: null, user })
    const r1 = await a.api.reset('isaya', { code: '123456' }, 'new-pass-123')
    expect(a.sent[0]).toMatchObject({ url: '/api/auth/reset', body: { username: 'isaya', code: '123456', new_password: 'new-pass-123', device_name: 'MySalio web' } })
    expect(a.sent[0].body).not.toHaveProperty('recovery_code')
    expect(r1.recoveryCode).toBeNull()

    const b = apiAnswering(200, { token: 'T4', recovery_code: 'WXYZ-2345-6789-ABCD', user })
    const r2 = await b.api.reset('isaya', { recoveryCode: 'ABCD-EFGH-JKLM-NPQR' }, 'new-pass-123')
    expect(b.sent[0].body).toMatchObject({ recovery_code: 'ABCD-EFGH-JKLM-NPQR' })
    expect(b.sent[0].body).not.toHaveProperty('code')
    expect(r2.recoveryCode).toBe('WXYZ-2345-6789-ABCD')
  })

  it('changes the password, makes a new recovery code and deletes the account with the token', async () => {
    const a = apiAnswering(200, { changed: true })
    await a.api.changePassword('T', 'old-pass-123', 'new-pass-123')
    expect(a.sent[0]).toMatchObject({ url: '/api/auth/password', body: { current_password: 'old-pass-123', new_password: 'new-pass-123' } })
    expect(a.sent[0].headers.Authorization).toBe('Bearer T')

    const b = apiAnswering(200, { recovery_code: 'WXYZ-2345-6789-ABCD' })
    expect(await b.api.newRecoveryCode('T', 'old-pass-123')).toBe('WXYZ-2345-6789-ABCD')
    expect(b.sent[0]).toMatchObject({ url: '/api/auth/recovery-code', body: { current_password: 'old-pass-123' } })

    const c = apiAnswering(204, null)
    await c.api.deleteAccount('T', 'isaya')
    expect(c.sent[0]).toMatchObject({ url: '/api/me', method: 'DELETE', body: { confirm: 'isaya' } })
  })

  it('keeps each field error of a 422', async () => {
    const { api } = apiAnswering(422, { message: 'The given data was invalid.', errors: { password: ['Wrong username or password.'] } })
    const e = await failure(api.login('isaya', 'nope-nope'))
    expect(e.status).toBe(422)
    expect(e.fields).toEqual({ password: 'Wrong username or password.' })
    expect(e.message).toBe('Wrong username or password.')
  })

  it('reads how long to wait after a 429, from the body or else the Retry-After header', async () => {
    const a = apiAnswering(429, { message: 'Too many tries.', retry_after: 600 })
    expect((await failure(a.api.login('isaya', 'x'))).retryAfter).toBe(600)
    const b = apiAnswering(429, { message: 'Too many tries.' }, { 'Retry-After': '120' })
    expect((await failure(b.api.forgot('isaya'))).retryAfter).toBe(120)
  })

  it('says so when there is no connection', async () => {
    const api = new Api('/api/', (async () => {
      throw new TypeError('Failed to fetch')
    }) as typeof fetch)
    const e = await failure(api.login('isaya', 'mango-tree-42'))
    expect(e.status).toBe(0)
    expect(e.message).toMatch(/connection/)
  })

  it('fails rather than sign in when the answer has no token', async () => {
    const { api } = apiAnswering(200, { user })
    expect((await failure(api.login('isaya', 'mango-tree-42'))).status).toBe(500)
  })
})
