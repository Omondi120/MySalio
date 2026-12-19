import { useState } from 'react'
import { METHODS } from '../data/defaults'
import { byPosition, bool, live, setting, str, type Snapshot } from '../data/store'
import { dayLabel, kes, parseKes } from '../app/format'
import { L, catLabel, methodLabel } from '../app/lang'
import { newId, store } from '../app/services'
import { Chip, KesField, Sheet, TextField } from '../app/ui'
import { SayIt, type SpokenSpending } from './SayIt'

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

  // Fills in what was heard and leaves the rest; saving is still a tap on Add
  const heard = (s: SpokenSpending) => {
    if (s.amount != null) setAmount(String(s.amount))
    if (s.catId != null) setCatId(s.catId)
    if (s.method != null) setMethod(s.method)
    if (s.date != null) setDate(s.date)
    if (s.note != null) setNote(s.note)
  }

  const add = () => {
    if (!ok) return
    store.put('transactions', newId(), { date, amount: value, cat_id: catId, method, note: note.trim() || null })
    if (last !== method) store.setSetting('last_method', method)
    onDone(L(`Added ${kes(value)}`, `${kes(value)} imerekodiwa`))
  }

  return (
    <Sheet title={L('Add spending', 'Ongeza matumizi')} onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          add()
        }}
      >
        <SayIt categories={cats.map((c) => ({ id: c.id, name: catLabel(c.id, str(c, 'name')) }))} today={today} onHeard={heard} />
        <KesField label={L('Amount', 'Kiasi')} value={amount} onChange={setAmount} autoFocus big />
        <fieldset>
          <legend>{L('Category', 'Kategoria')}</legend>
          <div className="chips">
            {cats.map((c) => (
              <Chip key={c.id} selected={catId === c.id} onClick={() => setCatId(c.id)}>
                {str(c, 'icon')} {catLabel(c.id, str(c, 'name'))}
              </Chip>
            ))}
          </div>
        </fieldset>
        <fieldset>
          <legend>{L('Paid with', 'Umelipa kwa')}</legend>
          <div className="chips">
            {METHODS.map((m) => (
              <Chip key={m} selected={method === m} onClick={() => setMethod(m)}>
                {methodLabel(m)}
              </Chip>
            ))}
          </div>
        </fieldset>
        <fieldset>
          <legend>{L('When', 'Lini')}</legend>
          <div className="chips">
            <Chip selected={date === today} onClick={() => setDate(today)}>
              {L('Today', 'Leo')}
            </Chip>
            <Chip selected={date === yesterday} onClick={() => setDate(yesterday)}>
              {L('Yesterday', 'Jana')}
            </Chip>
            {/* An earlier day, when one was said ("on Monday") */}
            {date !== today && date !== yesterday && (
              <Chip selected onClick={() => {}}>
                {dayLabel(date, today, yesterday)}
              </Chip>
            )}
          </div>
        </fieldset>
        <TextField label={L('Note (optional)', 'Maelezo (si lazima)')} value={note} onChange={setNote} maxLength={120} />
        <button type="submit" className="btn wide" disabled={!ok}>
          {value > 0 ? L(`Add ${kes(value)}`, `Rekodi ${kes(value)}`) : L('Add', 'Ongeza')}
        </button>
      </form>
    </Sheet>
  )
}
