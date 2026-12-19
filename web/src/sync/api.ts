import { L } from '../app/lang'
import { TERMS_VERSION } from '../app/legal'

/**
 * A failed call: [status] is the HTTP status (0 = no connection); the message is ready to show. [fields] holds the
 * first error for each field of a 422 (Laravel's {"errors": {"field": ["…"]}}), so a form can show it under the field.
 * [retryAfter] is how many seconds to wait after a 429.
 */
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public retryAfter?: number,
    public fields: Record<string, string> = {},
  ) {
    super(message)
  }
}

type Json = Record<string, unknown>

/** The account, as the server sends it. Either name may be null (old phone accounts have no username). */
export interface User {
  id?: number
  username: string | null
  phone: string | null
}

/** A sign-in that worked. [recoveryCode] is set after register, and after a reset that used the old recovery code. */
export interface SignedIn {
  token: string
  user: User
  recoveryCode: string | null
}

const DEVICE = 'MySalio web'

/** The MySalio backend (see docs/auth-password.md). [base] ends with "/", e.g. "/api/". */
export class Api {
  constructor(
    private base: string,
    private fetcher: typeof fetch = (input, init) => fetch(input, init),
  ) {}

  get configured(): boolean {
    return this.base.trim() !== ''
  }

  /** Only after the person has ticked both boxes: the server records the version they accepted. */
  async register(username: string, password: string): Promise<SignedIn> {
    return signedIn(await this.call('POST', 'auth/register', null, { username, password, device_name: DEVICE, terms_version: TERMS_VERSION }))
  }

  async login(username: string, password: string): Promise<SignedIn> {
    return signedIn(await this.call('POST', 'auth/login', null, { username, password, device_name: DEVICE }))
  }

  /** Sends a reset code to the account's phones. The answer is the same whether or not the account exists. */
  async forgot(username: string): Promise<string | null> {
    const res = await this.call('POST', 'auth/forgot', null, { username })
    return typeof res.message === 'string' && res.message ? res.message : null
  }

  /** A new password, with either the 6-digit code from the phone notification or the recovery code. */
  async reset(username: string, proof: { code: string } | { recoveryCode: string }, newPassword: string): Promise<SignedIn> {
    const body: Json = { username, new_password: newPassword, device_name: DEVICE }
    if ('code' in proof) body.code = proof.code
    else body.recovery_code = proof.recoveryCode
    return signedIn(await this.call('POST', 'auth/reset', null, body))
  }

  async changePassword(token: string, currentPassword: string, newPassword: string): Promise<void> {
    await this.call('POST', 'auth/password', token, { current_password: currentPassword, new_password: newPassword })
  }

  /** A new recovery code; the old one stops working. */
  async newRecoveryCode(token: string, currentPassword: string): Promise<string> {
    const res = await this.call('POST', 'auth/recovery-code', token, { current_password: currentPassword })
    if (typeof res.recovery_code !== 'string' || !res.recovery_code) throw unexpected()
    return res.recovery_code
  }

  logout(token: string): Promise<Json> {
    return this.call('POST', 'auth/logout', token, null)
  }

  sync(token: string, body: Json): Promise<Json> {
    return this.call('POST', 'sync', token, body)
  }

  /** [confirm] is the account's username, or its phone number for phone accounts. */
  deleteAccount(token: string, confirm: string): Promise<Json> {
    return this.call('DELETE', 'me', token, { confirm })
  }

  private async call(method: string, path: string, token: string | null, body: Json | null): Promise<Json> {
    if (!this.configured) throw new ApiError(0, L("Cloud sync isn't set up in this version of the app.", 'Usawazishaji haujawekwa kwenye toleo hili la programu.'))
    const headers: Record<string, string> = { Accept: 'application/json' }
    if (token) headers.Authorization = `Bearer ${token}`
    if (body) headers['Content-Type'] = 'application/json'
    let res: Response
    try {
      res = await this.fetcher(this.base + path, { method, headers, body: body ? JSON.stringify(body) : undefined })
    } catch {
      throw new ApiError(0, L("Can't reach MySalio. Check your connection.", 'Haiwezi kufikia MySalio. Angalia mtandao wako.'))
    }
    const text = await res.text().catch(() => '')
    let json: Json = {}
    try {
      json = text ? (JSON.parse(text) as Json) : {}
    } catch {
      json = {}
    }
    if (!res.ok) {
      const header = Number(res.headers.get('Retry-After'))
      const retry =
        typeof json.retry_after === 'number' && json.retry_after > 0 ? json.retry_after : header > 0 ? header : undefined
      throw new ApiError(res.status, messageOf(json, res.status), retry, fieldsOf(json))
    }
    return json
  }
}

function unexpected(): ApiError {
  return new ApiError(500, L('Something went wrong. Try again.', 'Kuna hitilafu. Jaribu tena.'))
}

function signedIn(res: Json): SignedIn {
  const u = (res.user ?? {}) as Record<string, unknown>
  if (typeof res.token !== 'string' || !res.token) throw unexpected()
  return {
    token: res.token,
    user: {
      id: typeof u.id === 'number' ? u.id : undefined,
      username: typeof u.username === 'string' && u.username ? u.username : null,
      phone: typeof u.phone === 'string' && u.phone ? u.phone : null,
    },
    recoveryCode: typeof res.recovery_code === 'string' && res.recovery_code ? res.recovery_code : null,
  }
}

/** The first message for each field of Laravel's {"errors": {"field": ["…"]}}. */
function fieldsOf(json: Json): Record<string, string> {
  const out: Record<string, string> = {}
  const errors = json.errors as Record<string, unknown> | undefined
  if (errors && typeof errors === 'object') {
    for (const [k, v] of Object.entries(errors)) if (Array.isArray(v) && typeof v[0] === 'string' && v[0]) out[k] = v[0]
  }
  return out
}

/** The first field error if there is one, else the message. */
function messageOf(json: Json, status: number): string {
  const first = Object.values(fieldsOf(json))[0]
  if (first) return first
  if (typeof json.message === 'string' && json.message) return json.message
  if (status === 401) return L('Please sign in again.', 'Tafadhali ingia tena.')
  if (status === 429) return L('Too many tries. Wait a moment and try again.', 'Majaribio mengi mno. Subiri kidogo kisha ujaribu tena.')
  return L(`Something went wrong (${status}). Try again.`, `Kuna hitilafu (${status}). Jaribu tena.`)
}
