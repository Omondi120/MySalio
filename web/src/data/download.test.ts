import { expect, it } from 'vitest'
import { dataFile } from './download'
import { emptyMeta, type Snapshot } from './store'

it('the download has every live record, and never the sign-in or deleted records', () => {
  const rec = (id: string, deleted: boolean) => ({ id, updatedAt: 5, deleted, dirty: false, fields: { amount: 150, note: 'Chapati' } })
  const s: Snapshot = { data: { transactions: { t1: rec('t1', false), t2: rec('t2', true) } }, meta: { ...emptyMeta, token: 'SECRET', username: 'isaya' } }
  const text = dataFile(s, new Date(0))
  expect(text).not.toContain('SECRET')
  const out = JSON.parse(text)
  expect(out.username).toBe('isaya')
  expect(out.data.transactions).toEqual([{ id: 't1', updated_at: 5, amount: 150, note: 'Chapati' }])
  expect(out.data.goals).toEqual([])
})
