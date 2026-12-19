import { describe, expect, it } from 'vitest'
import { readSpoken } from './SayIt'

/* The rules themselves are tested in the core (SpokenTest.kt); this checks they reach the web app whole. */
const cats = [{ id: 'food', name: 'Chakula' }, { id: 'transport', name: 'Usafiri' }, { id: 'c1', name: 'Dog food' }]
const today = '2026-12-19'

describe('readSpoken', () => {
  it('reads an English purchase', () =>
    expect(readSpoken('Chapati 150, M-Pesa', cats, today)).toEqual({ amount: 150, catId: 'food', method: 'M-Pesa', date: null, note: 'Chapati' }))
  it('reads a Kiswahili purchase', () =>
    expect(readSpoken('Jana nilitumia mia tatu kwa matatu', cats, today)).toEqual({ amount: 300, catId: 'transport', method: null, date: '2026-12-18', note: 'Matatu' }))
  it('knows the categories by the names on screen', () => {
    expect(readSpoken('dog food 900', cats, today).catId).toBe('c1')
    expect(readSpoken('usafiri elfu moja', cats, today)).toMatchObject({ amount: 1000, catId: 'transport' })
  })
  it('gives nulls when nothing is understood', () =>
    expect(readSpoken('', cats, today)).toEqual({ amount: null, catId: null, method: null, date: null, note: null }))
})
