import { useState } from 'react'
import { METHODS } from '../data/defaults'
import { byPosition, bool, live, setting, str, type Snapshot } from '../data/store'
import { kes, parseKes } from '../app/format'
import { newId, store } from '../app/services'
import { Chip, KesField, Sheet, TextField } from '../app/ui'

/** Add spending in a few taps: amount, category, how it was paid, and an optional note. */
export function AddSpending({ snap, today, yesterday, onDone, onClose }: {
  snap: Snapshot
  today: string
  yesterday: string
  onDone: (msg: string) => void
  onClose: () => void
}) {
  const cats = live(snap, 'categories').filter((c) => !bool(c, 'hidden')).sort(byPosition)
  const last = setting(snap, 'last_method')
  const [amount, setAmount] = useState('')
  const [catId, setCatId] = useState<string | null>(null)
  const [method, setMethod] = useState<string>(typeof last === 'string' && (METHODS as readonly string[]).includes(last) ? last : 'M-Pesa')
  const [date, setDate] = useState(today)
  const [note, setNote] = useState('')
  const value = parseKes(amount) ?? 0
  const ok = value > 0 && catId != null

  const add = () => {
    if (!ok) return
    store.put('transactions', newId(), { date, amount: value, cat_id: catId, method, note: note.trim() || null })
    if (last !== method) store.setSetting('last_method', method)
    onDone(`Added ${kes(value)}`)
  }

  return (
    <Sheet title="Add spending" onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          add()
        }}
      >
        <KesField label="Amount" value={amount} onChange={setAmount} autoFocus big />
        <fieldset>
          <legend>Category</legend>
          <div className="chips">
            {cats.map((c) => (
              <Chip key={c.id} selected={catId === c.id} onClick={() => setCatId(c.id)}>
                {str(c, 'icon')} {str(c, 'name')}
              </Chip>
            ))}
          </div>
        </fieldset>
        <fieldset>
          <legend>Paid with</legend>
          <div className="chips">
            {METHODS.map((m) => (
              <Chip key={m} selected={method === m} onClick={() => setMethod(m)}>
                {m}
              </Chip>
            ))}
          </div>
        </fieldset>
        <fieldset>
          <legend>When</legend>
          <div className="chips">
            <Chip selected={date === today} onClick={() => setDate(today)}>
              Today
            </Chip>
            <Chip selected={date === yesterday} onClick={() => setDate(yesterday)}>
              Yesterday
            </Chip>
          </div>
        </fieldset>
        <TextField label="Note (optional)" value={note} onChange={setNote} maxLength={120} />
        <button type="submit" className="btn wide" disabled={!ok}>
          {value > 0 ? `Add ${kes(value)}` : 'Add'}
        </button>
      </form>
    </Sheet>
  )
}
