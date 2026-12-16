import { afterEach, describe, expect, it } from 'vitest'
import { setLang } from '../app/lang'
import { ApiError } from './api'
import {
  formErrors, formatRecoveryCode, isRecoveryCode, normaliseRecoveryCode, normaliseUsername, passwordProblems, resetCode,
  usernameProblem, waitText,
} from './auth'

describe('sign-in rules (docs/auth-password.md)', () => {
  afterEach(() => setLang(false))

  it('compares usernames in lower case and checks new ones', () => {
    expect(normaliseUsername('  Isaya ')).toBe('isaya')
    expect(usernameProblem('isaya')).toBeNull()
    expect(usernameProblem('isaya.k_2')).toBeNull()
    expect(usernameProblem('is')).toMatch(/3 to 30/)
    expect(usernameProblem('a'.repeat(31))).toMatch(/3 to 30/)
    expect(usernameProblem('isaya k')).toMatch(/letters/)
    expect(usernameProblem('isaya@home')).toMatch(/letters/)
  })

  it('wants passwords of 8+ characters, typed the same twice', () => {
    expect(passwordProblems('mango-tree-42', 'mango-tree-42')).toEqual({})
    expect(passwordProblems('short', 'short').password).toMatch(/at least 8/)
    expect(passwordProblems('x'.repeat(129), 'x'.repeat(129)).password).toMatch(/at most 128/)
    expect(passwordProblems('mango-tree-42', 'mango-tree-43')).toEqual({ again: 'The two passwords are not the same.' })
    setLang(true)
    expect(passwordProblems('mango-tree-42', '').again).toBe('Manenosiri mawili hayafanani.')
  })

  it('ignores dashes, spaces and case in a typed recovery code', () => {
    expect(normaliseRecoveryCode('abcd-efgh jklm-npqr')).toBe('ABCDEFGHJKLMNPQR')
    expect(formatRecoveryCode(' abcdefgh-JKLM npqr ')).toBe('ABCD-EFGH-JKLM-NPQR')
    expect(isRecoveryCode('abcd efgh jklm npqr')).toBe(true)
    expect(isRecoveryCode('ABCD-EFGH-JKLM-NPQ')).toBe(false) // 15
    expect(isRecoveryCode('ABCD-EFGH-JKLM-NPQ1')).toBe(false) // 1 is a look-alike, never used
  })

  it('keeps only the 6 digits of a reset code', () => {
    expect(resetCode('123 456')).toBe('123456')
    expect(resetCode('1234567')).toBe('123456')
  })

  it('says how long to wait, rounded up to minutes or hours', () => {
    expect(waitText(30)).toBe('Try again in 1 minute.')
    expect(waitText(600)).toBe('Try again in 10 minutes.')
    expect(waitText(3599)).toBe('Try again in 1 hour.')
    expect(waitText(7200)).toBe('Try again in 2 hours.')
    setLang(true)
    expect(waitText(600)).toBe('Jaribu tena baada ya dakika 10.')
    expect(waitText(86400)).toBe('Jaribu tena baada ya saa 24.')
  })

  it('puts server errors under the fields the form has, and the rest in one line', () => {
    const e = new ApiError(422, 'x', undefined, { code: 'Wrong code.', username: 'Unknown.' })
    expect(formErrors(e, ['code', 'new_password'])).toEqual({ fields: { code: 'Wrong code.' }, problem: 'Unknown.' })
    expect(formErrors(new ApiError(0, 'No connection.'), ['code'])).toEqual({ fields: {}, problem: 'No connection.' })
    expect(formErrors(new ApiError(429, 'Too many.', 900), ['code']).problem).toBe('Too many tries. Try again in 15 minutes.')
    expect(formErrors(new ApiError(429, 'Too many.'), ['code']).problem).toBe('Too many.')
  })
})
