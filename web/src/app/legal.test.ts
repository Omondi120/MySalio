// @ts-expect-error: this project has no Node types; vitest runs in Node
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { TERMS_VERSION } from './legal'

const read = (f: string): string => readFileSync(f, 'utf8')

describe('privacy policy and terms', () => {
  it.each(['privacy', 'privacy-sw', 'terms', 'terms-sw'])('%s shows the version people accept', (page) => {
    expect(read(`public/legal/${page}.html`)).toMatch(new RegExp(`(Version|Toleo) ${TERMS_VERSION}`))
  })

  it.each(['privacy', 'terms'])('%s has the same sections in both languages', (page) => {
    const sections = (f: string) => [...read(f).matchAll(/<h2>(\d+)\./g)].map((m) => m[1])
    const en = sections(`public/legal/${page}.html`)
    expect(en.length).toBeGreaterThan(8)
    expect(sections(`public/legal/${page}-sw.html`)).toEqual(en)
  })

  it('Android records the same version', () => {
    expect(read('../android/app/src/main/java/app/mysalio/android/ui/Legal.kt')).toContain(`TERMS_VERSION = "${TERMS_VERSION}"`)
  })
})
