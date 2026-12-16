/** A failed call: [status] is the HTTP status (0 = no connection); the message is ready to show. */
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public retryAfter?: number,
  ) {
    super(message)
  }
}

type Json = Record<string, unknown>

/** The MySalio backend (see backend/README.md). [base] ends with "/", e.g. "/api/". */
export class Api {
  constructor(private base: string) {}

  get configured(): boolean {
    return this.base.trim() !== ''
  }

  requestCode(phone: string): Promise<Json> {
    return this.call('POST', 'auth/request-code', null, { phone })
  }

  verify(phone: string, code: string, deviceName: string): Promise<Json> {
    return this.call('POST', 'auth/verify', null, { phone, code, device_name: deviceName })
  }

  logout(token: string): Promise<Json> {
    return this.call('POST', 'auth/logout', token, null)
  }

  sync(token: string, body: Json): Promise<Json> {
    return this.call('POST', 'sync', token, body)
  }

  deleteAccount(token: string, confirmPhone: string): Promise<Json> {
    return this.call('DELETE', 'me', token, { confirm_phone: confirmPhone })
  }

  private async call(method: string, path: string, token: string | null, body: Json | null): Promise<Json> {
    if (!this.configured) throw new ApiError(0, "Cloud sync isn't set up in this version of the app.")
    const headers: Record<string, string> = { Accept: 'application/json' }
    if (token) headers.Authorization = `Bearer ${token}`
    if (body) headers['Content-Type'] = 'application/json'
    let res: Response
    try {
      res = await fetch(this.base + path, { method, headers, body: body ? JSON.stringify(body) : undefined })
    } catch {
      throw new ApiError(0, "Can't reach MySalio. Check your connection.")
    }
    const text = await res.text().catch(() => '')
    let json: Json = {}
    try {
      json = text ? (JSON.parse(text) as Json) : {}
    } catch {
      json = {}
    }
    if (!res.ok) {
      const retry = typeof json.retry_after === 'number' && json.retry_after > 0 ? json.retry_after : undefined
      throw new ApiError(res.status, messageOf(json, res.status), retry)
    }
    return json
  }
}

/** The first field error if there is one (Laravel's {"errors": {"field": ["…"]}}), else the message. */
function messageOf(json: Json, status: number): string {
  const errors = json.errors as Record<string, unknown> | undefined
  if (errors) {
    for (const v of Object.values(errors)) if (Array.isArray(v) && typeof v[0] === 'string' && v[0]) return v[0]
  }
  if (typeof json.message === 'string' && json.message) return json.message
  if (status === 401) return 'Please sign in again.'
  if (status === 429) return 'Too many tries. Wait a moment and try again.'
  return `Something went wrong (${status}). Try again.`
}
