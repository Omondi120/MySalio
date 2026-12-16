import { useState } from 'react'
import { ymAdd } from '../data/budget'
import { bool, byPosition, get, live, num, str, type Fields, type Rec, type Snapshot } from '../data/store'
import { kes, monthLabel, ordinal, parseKes, shortDate } from '../app/format'
import { newId, store, useBudget } from '../app/services'
import { Card, Chip, FormSheet, KesField, Muted, Row, SectionTitle, TextField } from '../app/ui'

type Editing =
  | { kind: 'income' }
  | { kind: 'bill'; rec: Rec | null }
  | { kind: 'save'; rec: Rec | null }
  | { kind: 'limit'; rec: Rec | null }

const linesOf = (snap: Snapshot, ym: string) => live(snap, 'budget_lines').filter((r) => str(r, 'ym') === ym).sort(byPosition)

/** This month's plan: income, then bills, savings and spending limits. What's left is spent day by day. */
export function Budget({ snap, today }: { snap: Snapshot; today: string }) {
  const v = useBudget(snap, today)
  const ym = v.currentMonth
  const c = v.months[ym]
  const lines = linesOf(snap, ym)
  const [editing, setEditing] = useState<Editing | null>(null)
  const close = () => setEditing(null)

  const ensureMonth = () => {
    if (!get(snap, 'months', ym)) store.put('months', ym, { ym, income: 0 })
  }
  const addLine = (type: string, f: Fields) => {
    ensureMonth()
    store.put('budget_lines', newId(), { ...f, ym, type, position: lines.length })
  }

  const prev = ymAdd(ym, -1)
  const prevLines = linesOf(snap, prev)
  const canCopy = !c.hasPlan && (prevLines.length > 0 || get(snap, 'months', prev) != null)

  const bills = lines.filter((l) => str(l, 'type') === 'fixed')
  const saves = lines.filter((l) => str(l, 'type') === 'save')

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>Budget · {monthLabel(ym)}</h1>
        <Muted>
          {shortDate(c.start)} – {shortDate(c.end)} · Month starts on the {ordinal(v.startDay)}
        </Muted>
      </header>

      {canCopy && (
        <Card>
          <SectionTitle>Start from {monthLabel(prev)}’s plan?</SectionTitle>
          <Muted>Copies its income, bills, savings and limits. Bills start unpaid.</Muted>
          <button
            type="button"
            className="btn"
            onClick={() => {
              store.put('months', ym, { ym, income: num(get(snap, 'months', prev), 'income') ?? 0 })
              prevLines.forEach((l, i) => store.put('budget_lines', newId(), { ...l.fields, ym, paid: false, paid_amt: null, position: i }))
            }}
          >
            Copy the plan
          </button>
        </Card>
      )}

      <Card>
        <Row
          label={
            <>
              <b>Income</b>
              <small>{c.extra > 0 ? `Includes ${kes(c.extra)} extra` : 'Tap to change'}</small>
            </>
          }
          value={<b>{kes(c.income)}</b>}
          onClick={() => setEditing({ kind: 'income' })}
        />
        {c.hasPlan && (
          <Muted>
            {c.unallocated > 0
              ? `${kes(c.unallocated)} not given a job yet: it still counts towards Safe to spend.`
              : c.unallocated < 0
                ? `Your plan is ${kes(-c.unallocated)} more than your income.`
                : 'Every shilling has a job.'}
          </Muted>
        )}
      </Card>

      <Card>
        <SectionTitle action="Add" onAction={() => setEditing({ kind: 'bill', rec: null })}>
          Bills, loans &amp; contributions
        </SectionTitle>
        {bills.length === 0 && <Muted>Rent, electricity, Fuliza, SACCO, chama…</Muted>}
        <ul className="lines">
          {bills.map((b) => {
            const due = num(b, 'due')
            const parts = [str(b, 'kind') === 'loan' ? 'Loan/contribution' : null, due ? `Due the ${ordinal(due)}` : null, bool(b, 'paid') ? 'Paid' : null].filter(Boolean)
            return (
              <li key={b.id} className={bool(b, 'paid') ? 'paid' : ''}>
                <input
                  type="checkbox"
                  checked={bool(b, 'paid')}
                  aria-label={`${str(b, 'name') ?? 'Bill'} paid`}
                  onChange={(e) => store.patch('budget_lines', b.id, { paid: e.target.checked })}
                />
                <button type="button" className="line" onClick={() => setEditing({ kind: 'bill', rec: b })}>
                  <span>
                    {str(b, 'name') ?? 'Bill'}
                    {parts.length > 0 && <small>{parts.join(' · ')}</small>}
                  </span>
                  <span>{kes(num(b, 'amount') ?? 0)}</span>
                </button>
              </li>
            )
          })}
        </ul>
        {bills.length > 0 && <Row label="Total" value={kes(c.fixedTotal)} strong />}
      </Card>

      <Card>
        <SectionTitle action="Add" onAction={() => setEditing({ kind: 'save', rec: null })}>
          Savings
        </SectionTitle>
        {saves.length === 0 && <Muted>Money you set aside first, before spending.</Muted>}
        {saves.map((s) => (
          <Row key={s.id} label={str(s, 'name') ?? 'Savings'} value={kes(num(s, 'amount') ?? 0)} onClick={() => setEditing({ kind: 'save', rec: s })} />
        ))}
      </Card>

      <Card>
        <SectionTitle action="Add" onAction={() => setEditing({ kind: 'limit', rec: null })}>
          Spending limits
        </SectionTitle>
        {c.cats.length === 0 && <Muted>How much for food, transport, airtime… in this month.</Muted>}
        {c.cats.map((x) => {
          const cat = get(snap, 'categories', x.catId)
          return (
            <Row
              key={x.lineId}
              label={`${str(cat, 'icon') ?? ''} ${str(cat, 'name') ?? x.catId}`}
              value={kes(x.planned)}
              onClick={() => setEditing({ kind: 'limit', rec: get(snap, 'budget_lines', x.lineId) ?? null })}
            />
          )
        })}
      </Card>

      {editing?.kind === 'income' && (
        <IncomeSheet ym={ym} current={num(get(snap, 'months', ym), 'income')} onClose={close} />
      )}
      {editing?.kind === 'bill' && (
        <BillSheet rec={editing.rec} onAdd={(f) => addLine('fixed', { ...f, paid: false })} onClose={close} />
      )}
      {editing?.kind === 'save' && <SaveSheet rec={editing.rec} onAdd={(f) => addLine('save', f)} onClose={close} />}
      {editing?.kind === 'limit' && (
        <LimitSheet snap={snap} rec={editing.rec} taken={new Set(c.cats.map((x) => x.catId))} onAdd={(f) => addLine('spend', f)} onClose={close} />
      )}
    </div>
  )
}

function IncomeSheet({ ym, current, onClose }: { ym: string; current?: number; onClose: () => void }) {
  const [v, setV] = useState(current ? String(current) : '')
  return (
    <FormSheet title={`Income for ${monthLabel(ym)}`} canSave={parseKes(v) != null} onSave={() => store.put('months', ym, { ym, income: parseKes(v) ?? 0 })} onClose={onClose}>
      <KesField label="Salary and other money you expect" value={v} onChange={setV} autoFocus />
    </FormSheet>
  )
}

function RemoveButton({ rec, onClose }: { rec: Rec | null; onClose: () => void }) {
  if (!rec) return null
  return (
    <button
      type="button"
      className="link danger"
      onClick={() => {
        store.delete('budget_lines', rec.id)
        onClose()
      }}
    >
      Remove from plan
    </button>
  )
}

function BillSheet({ rec, onAdd, onClose }: { rec: Rec | null; onAdd: (f: Fields) => void; onClose: () => void }) {
  const [name, setName] = useState(str(rec, 'name') ?? '')
  const [amount, setAmount] = useState(String(num(rec, 'amount') ?? ''))
  const [due, setDue] = useState(String(num(rec, 'due') ?? ''))
  const [loan, setLoan] = useState(str(rec, 'kind') === 'loan')
  const dueDay = due ? Number(due) : null
  const dueOk = dueDay == null || (dueDay >= 1 && dueDay <= 31)
  return (
    <FormSheet
      title={rec ? 'Bill' : 'Add a bill'}
      canSave={name.trim() !== '' && parseKes(amount) != null && dueOk}
      onSave={() => {
        const f = { name: name.trim(), amount: parseKes(amount), due: dueDay, kind: loan ? 'loan' : null }
        if (rec) store.patch('budget_lines', rec.id, f)
        else onAdd(f)
      }}
      onClose={onClose}
    >
      <TextField label="Name, e.g. Rent" value={name} onChange={setName} autoFocus />
      <KesField label="Amount" value={amount} onChange={setAmount} />
      <TextField label="Due day (optional)" value={due} onChange={(t) => setDue(t.replace(/\D/g, '').slice(0, 2))} inputMode="numeric" hint="Day of the month, 1–31" error={!dueOk} />
      <label className="check">
        <input type="checkbox" checked={loan} onChange={(e) => setLoan(e.target.checked)} />
        Loan or contribution (Fuliza, SACCO, chama…)
      </label>
      <RemoveButton rec={rec} onClose={onClose} />
    </FormSheet>
  )
}

function SaveSheet({ rec, onAdd, onClose }: { rec: Rec | null; onAdd: (f: Fields) => void; onClose: () => void }) {
  const [name, setName] = useState(str(rec, 'name') ?? '')
  const [amount, setAmount] = useState(String(num(rec, 'amount') ?? ''))
  return (
    <FormSheet
      title={rec ? 'Savings' : 'Add savings'}
      canSave={name.trim() !== '' && parseKes(amount) != null}
      onSave={() => {
        const f = { name: name.trim(), amount: parseKes(amount) }
        if (rec) store.patch('budget_lines', rec.id, f)
        else onAdd(f)
      }}
      onClose={onClose}
    >
      <TextField label="Name, e.g. Emergency fund" value={name} onChange={setName} autoFocus />
      <KesField label="Amount" value={amount} onChange={setAmount} />
      <RemoveButton rec={rec} onClose={onClose} />
    </FormSheet>
  )
}

function LimitSheet({ snap, rec, taken, onAdd, onClose }: { snap: Snapshot; rec: Rec | null; taken: Set<string>; onAdd: (f: Fields) => void; onClose: () => void }) {
  const [catId, setCatId] = useState<string | null>(str(rec, 'cat_id') ?? null)
  const [amount, setAmount] = useState(String(num(rec, 'amount') ?? ''))
  const cats = live(snap, 'categories')
    .filter((c) => !bool(c, 'hidden') && (!taken.has(c.id) || c.id === str(rec, 'cat_id')))
    .sort(byPosition)
  return (
    <FormSheet
      title={rec ? 'Spending limit' : 'Add a spending limit'}
      canSave={catId != null && parseKes(amount) != null}
      onSave={() => {
        const f = { cat_id: catId, amount: parseKes(amount) }
        if (rec) store.patch('budget_lines', rec.id, f)
        else onAdd(f)
      }}
      onClose={onClose}
    >
      {cats.length === 0 && <Muted>Every category already has a limit this month.</Muted>}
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
      <KesField label="Limit for the month" value={amount} onChange={setAmount} />
      <RemoveButton rec={rec} onClose={onClose} />
    </FormSheet>
  )
}
