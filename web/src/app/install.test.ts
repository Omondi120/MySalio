import { describe, expect, it } from 'vitest'
import { isIOS } from './install'

const nav = (userAgent: string, platform = '', maxTouchPoints = 0) => ({ userAgent, platform, maxTouchPoints })

describe('isIOS', () => {
  it('spots iPhones', () => {
    expect(isIOS(nav('Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 Safari/604.1', 'iPhone', 5))).toBe(true)
  })
  it('spots iPads that call themselves a Mac', () => {
    expect(isIOS(nav('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Safari/605.1.15', 'MacIntel', 5))).toBe(true)
  })
  it('leaves Macs, Android and Windows alone', () => {
    expect(isIOS(nav('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Safari/605.1.15', 'MacIntel', 0))).toBe(false)
    expect(isIOS(nav('Mozilla/5.0 (Linux; Android 15; Pixel 9) Chrome/131 Mobile', 'Linux armv8l', 5))).toBe(false)
    expect(isIOS(nav('Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131', 'Win32', 0))).toBe(false)
  })
})
