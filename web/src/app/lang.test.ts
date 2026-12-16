import { afterEach, describe, expect, it } from 'vitest'
import { dayLabel, monthLabel, monthStarts, shortDate } from './format'
import { L, catLabel, categories, days, methodLabel, purchases, setLang } from './lang'

describe('English or Kiswahili (same wording as android/.../LangTest.kt)', () => {
  afterEach(() => setLang(false))

  it('picks the text for the chosen language', () => {
    expect(L('Budget', 'Bajeti')).toBe('Budget')
    setLang(true)
    expect(L('Budget', 'Bajeti')).toBe('Bajeti')
  })

  it('counts with the noun first in Kiswahili', () => {
    expect(days(1)).toBe('1 day')
    expect(days(3)).toBe('3 days')
    expect(purchases(2)).toBe('2 purchases')
    setLang(true)
    expect(days(3)).toBe('siku 3')
    expect(purchases(1)).toBe('ununuzi 1')
    expect(purchases(4)).toBe('manunuzi 4')
    expect(categories(2)).toBe('kategoria 2')
  })

  it('names built-in categories in Kiswahili only while the name is unchanged', () => {
    setLang(true)
    expect(catLabel('food', 'Food')).toBe('Chakula')
    expect(catLabel('airtime', 'Airtime & data')).toBe('Vocha na data')
    expect(catLabel('food', 'Groceries')).toBe('Groceries')
    expect(catLabel('x1', 'Rent')).toBe('Rent')
    expect(catLabel('gone', null)).toBe('Kategoria iliyoondolewa')
    setLang(false)
    expect(catLabel('food', 'Food')).toBe('Food')
  })

  it('shows payment methods in Kiswahili but stores them as they are', () => {
    setLang(true)
    expect(methodLabel('Cash')).toBe('Taslimu')
    expect(methodLabel('Bank')).toBe('Benki')
    expect(methodLabel('M-Pesa')).toBe('M-Pesa')
    expect(methodLabel(null)).toBeNull()
  })

  it('writes dates in the chosen language', () => {
    expect(dayLabel('2026-12-16', '2026-12-16', '2026-12-15')).toBe('Today')
    expect(monthStarts(25)).toBe('Month starts on the 25th')
    expect(monthLabel('2026-12')).toBe('December 2026')
    setLang(true)
    expect(dayLabel('2026-12-16', '2026-12-16', '2026-12-15')).toBe('Leo')
    expect(dayLabel('2026-12-15', '2026-12-16', '2026-12-15')).toBe('Jana')
    expect(monthStarts(25)).toBe('Mwezi unaanza tarehe 25')
    expect(monthLabel('2026-12')).toBe('Desemba 2026')
    expect(shortDate('2026-12-13')).toBe('13 Des')
  })
})
