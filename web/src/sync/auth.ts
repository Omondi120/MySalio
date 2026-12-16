/* The rules of docs/auth-password.md, checked here before anything is sent, so mistakes show at once. */
import { L } from '../app/lang'
import type { ApiError } from './api'

export const PASSWORD_MIN = 8
export const PASSWORD_MAX = 128

/** Usernames are stored and compared in lower case; spaces around it are a typing slip. */
export const normaliseUsername = (u: string): string => u.trim().toLowerCase()

/** What's wrong with a new username, or null. 3–30 letters, digits, "." and "_". */
export function usernameProblem(u: string): string | null {
  const v = normaliseUsername(u)
  if (v.length < 3 || v.length > 30) return L('Use 3 to 30 characters.', 'Tumia herufi 3 hadi 30.')
  if (!/^[a-z0-9._]+$/.test(v)) return L('Use only letters, numbers, . and _', 'Tumia herufi, namba, . na _ tu')
  return null
}

/** What's wrong with a new password and its second copy, per field ("password" / "again"); empty when all is well. */
export function passwordProblems(password: string, again: string): { password?: string; again?: string } {
  if (password.length < PASSWORD_MIN) return { password: L(`Use at least ${PASSWORD_MIN} characters.`, `Tumia angalau herufi ${PASSWORD_MIN}.`) }
  if (password.length > PASSWORD_MAX) return { password: L(`Use at most ${PASSWORD_MAX} characters.`, `Tumia herufi zisizozidi ${PASSWORD_MAX}.`) }
  if (password !== again) return { again: L('The two passwords are not the same.', 'Manenosiri mawili hayafanani.') }
  return {}
}

/** A recovery code as typed: dashes, spaces and case don't matter. "abcd-efgh ..." → "ABCDEFGH...". */
export const normaliseRecoveryCode = (s: string): string => s.toUpperCase().replace(/[^A-Z0-9]/g, '')

/** 16 characters, A–Z and 2–9. */
export const isRecoveryCode = (s: string): boolean => /^[A-Z2-9]{16}$/.test(normaliseRecoveryCode(s))

/** Shown and sent as XXXX-XXXX-XXXX-XXXX. */
export const formatRecoveryCode = (s: string): string => (normaliseRecoveryCode(s).match(/.{1,4}/g) ?? []).join('-')

/** The 6-digit reset code from the phone notification, digits only. */
export const resetCode = (s: string): string => s.replace(/\D/g, '').slice(0, 6)

/** "Try again in 5 minutes" / "in 2 hours", rounded up; a minute at least. */
export function waitText(seconds: number): string {
  const mins = Math.max(1, Math.ceil(seconds / 60))
  if (mins < 60) {
    return L(`Try again in ${mins} ${mins === 1 ? 'minute' : 'minutes'}.`, `Jaribu tena baada ya dakika ${mins}.`)
  }
  const hours = Math.ceil(mins / 60)
  return L(`Try again in ${hours} ${hours === 1 ? 'hour' : 'hours'}.`, `Jaribu tena baada ya saa ${hours}.`)
}

/**
 * How a form shows a failed call: errors for the fields it has go under them, and the rest in one line. 429 says how
 * long to wait; no connection says so.
 */
export function formErrors(e: ApiError, shown: readonly string[]): { fields: Record<string, string>; problem: string | null } {
  if (e.status === 429) {
    const tooMany = L('Too many tries.', 'Majaribio mengi mno.')
    return { fields: {}, problem: e.retryAfter ? `${tooMany} ${waitText(e.retryAfter)}` : e.message }
  }
  const fields: Record<string, string> = {}
  const rest: string[] = []
  for (const [k, v] of Object.entries(e.fields)) {
    if (shown.includes(k)) fields[k] = v
    else rest.push(v)
  }
  if (Object.keys(e.fields).length === 0) rest.push(e.message)
  return { fields, problem: rest.length ? rest.join(' ') : null }
}
