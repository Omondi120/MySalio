import { useState } from 'react'
import { ymAdd } from '../data/budget'
import { copyKey, lineId } from '../data/setup'
import { bool, byPosition, get, live, num, str, type Fields, type Rec, type Snapshot } from '../data/store'
import { kes, monthLabel, monthStarts, ordinal, parseKes, shortDate } from '../app/format'
import { L, catLabel } from '../app/lang'
import { newId, store, useBudget } from '../app/services'
import { usePlan } from '../app/premium'
import { Card, Chip, FormSheet, KesField, Muted, Row, SectionTitle, TextField } from '../app/ui'

type Editing =
  | { kind: 'income' }
  | { kind: 'bill'; rec: Rec | null }
  | { kind: 'save'; rec: Rec | null }
  | { kind: 'limit'; rec: Rec | null }

const linesOf = (snap: Snapshot, ym: string) => live(snap, 'budget_lines').filter((r) => str(r, 'ym') === ym).sort(byPosition)

/** This month's plan: income, then bills, savings and spending limits. What's left is spent day by day. */
export function Budget({ snap, today, onGoals }: { snap: Snapshot; today: string; onGoals: () => void }) {
  const { premium } = usePlan()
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
  const add = L('Add', 'Ongeza')

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>
          {L('Budget', 'Bajeti')} · {monthLabel(ym)}
        </h1>
        <Muted>
          {shortDate(c.start)} – {shortDate(c.end)} · {monthStarts(v.startDay)}
        </Muted>
      </header>

      {canCopy && (
        <Card>
          <SectionTitle>{L(`Start from ${monthLabel(prev)}’s plan?`, `Anza na mpango wa ${monthLabel(prev)}?`)}</SectionTitle>
          <Muted>
            {L('Copies its income, bills, savings and limits. Bills start unpaid.', 'Inanakili mapato, bili, akiba na vikomo vyake. Bili zinaanza kama hazijalipwa.')}
          </Muted>
          <button
            type="button"
            className="btn"
            onClick={() => {
              store.put('months', ym, { ym, income: num(get(snap, 'months', prev), 'income') ?? 0 })
              // Each copy's id comes from the line it copies: copying twice (or on two devices) can't double the plan
              prevLines.forEach((l, i) => store.put('budget_lines', lineId(ym, copyKey(l.id)), { ...l.fields, ym, paid: false, paid_amt: null, position: i }))
            }}
          >
            {L('Copy the plan', 'Nakili mpango')}
          </button>
        </Card>
      )}

      <Card>
        <Row
          label={
            <>
              <b>{L('Income', 'Mapato')}</b>
              <small>{c.extra > 0 ? L(`Includes ${kes(c.extra)} extra`, `Pamoja na ${kes(c.extra)} ya ziada`) : L('Tap to change', 'Gusa kubadilisha')}</small>
            </>
          }
          value={<b>{kes(c.income)}</b>}
          onClick={() => setEditing({ kind: 'income' })}
        />
        {c.hasPlan && (
          <Muted>
            {c.unallocated > 0
              ? L(
                  `${kes(c.unallocated)} not given a job yet: it still counts towards Safe to spend.`,
                  `${kes(c.unallocated)} bado haijagawiwa: bado inahesabiwa kwenye Salama kutumia.`,
                )
              : c.unallocated < 0
                ? L(`Your plan is ${kes(-c.unallocated)} more than your income.`, `Mpango wako umezidi mapato kwa ${kes(-c.unallocated)}.`)
                : L('Every shilling has a job.', 'Kila shilingi imepangwa.')}
          </Muted>
        )}
      </Card>

      <Card>
        <SectionTitle action={add} actionLabel={L('Add a bill, loan or contribution', 'Ongeza bili, mkopo au mchango')} onAction={() => setEditing({ kind: 'bill', rec: null })}>
          {L('Bills, loans & contributions', 'Bili, mikopo na michango')}
        </SectionTitle>
        {bills.length === 0 && <Muted>{L('Rent, electricity, Fuliza, SACCO, chama…', 'Kodi, stima, Fuliza, SACCO, chama…')}</Muted>}
        <ul className="lines">
          {bills.map((b) => {
            const due = num(b, 'due')
            const parts = [
              str(b, 'kind') === 'loan' ? L('Loan/contribution', 'Mkopo/mchango') : null,
              due ? L(`Due the ${ordinal(due)}`, `Tarehe ${due}`) : null,
              bool(b, 'paid') ? L('Paid', 'Imelipwa') : null,
            ].filter(Boolean)
            const name = str(b, 'name') ?? L('Bill', 'Bili')
            return (
              <li key={b.id} className={bool(b, 'paid') ? 'paid' : ''}>
                <input
                  type="checkbox"
                  checked={bool(b, 'paid')}
                  aria-label={L(`${name} paid`, `${name} imelipwa`)}
                  onChange={(e) => store.patch('budget_lines', b.id, { paid: e.target.checked })}
                />
                <button type="button" className="line" onClick={() => setEditing({ kind: 'bill', rec: b })}>
                  <span>
                    {name}
                    {parts.length > 0 && <small>{parts.join(' · ')}</small>}
                  </span>
                  <span>{kes(num(b, 'amount') ?? 0)}</span>
                </button>
              </li>
            )
          })}
        </ul>
        {bills.length > 0 && <Row label={L('Total', 'Jumla')} value={kes(c.fixedTotal)} strong />}
      </Card>

      <Card>
        <SectionTitle action={add} actionLabel={L('Add savings', 'Ongeza akiba')} onAction={() => setEditing({ kind: 'save', rec: null })}>
          {L('Savings', 'Akiba')}
        </SectionTitle>
        {saves.length === 0 && <Muted>{L('Money you set aside first, before spending.', 'Pesa unayotenga kwanza, kabla ya matumizi.')}</Muted>}
        {saves.map((s) => (
          <Row
            key={s.id}
            label={(() => {
              const goal = str(s, 'goal_id') ? get(snap, 'goals', str(s, 'goal_id')!) : undefined
              return goal ? (<>{str(s, 'name') ?? L('Savings', 'Akiba')}<small>{L(`Goes to ${str(goal, 'name')}`, `Inaenda kwa ${str(goal, 'name')}`)}</small></>) : (str(s, 'name') ?? L('Savings', 'Akiba'))
            })()}
            value={kes(num(s, 'amount') ?? 0)}
            onClick={() => setEditing({ kind: 'save', rec: s })}
          />
        ))}
        <button type="button" className="btn ghost wide" onClick={onGoals}>
          {L('Savings goals', 'Malengo ya akiba') + (live(snap, 'goals').length > 0 ? ` (${live(snap, 'goals').length})` : '') + (premium ? '' : ' · ★ Premium')}
        </button>
      </Card>

      <Card>
        <SectionTitle action={add} actionLabel={L('Add a spending limit', 'Ongeza kikomo cha matumizi')} onAction={() => setEditing({ kind: 'limit', rec: null })}>
          {L('Spending limits', 'Vikomo vya matumizi')}
        </SectionTitle>
        {c.cats.length === 0 && <Muted>{L('How much for food, transport, airtime… in this month.', 'Kiasi gani kwa chakula, usafiri, vocha… mwezi huu.')}</Muted>}
        {c.cats.map((x) => {
          const cat = get(snap, 'categories', x.catId)
          return (
            <Row
              key={x.lineId}
              label={`${str(cat, 'icon') ?? ''} ${catLabel(x.catId, str(cat, 'name'))}`}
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
    <FormSheet
      title={L(`Income for ${monthLabel(ym)}`, `Mapato ya ${monthLabel(ym)}`)}
      canSave={parseKes(v) != null}
      onSave={() => store.put('months', ym, { ym, income: parseKes(v) ?? 0 })}
      onClose={onClose}
    >
      <KesField label={L('Salary and other money you expect', 'Mshahara na pesa nyingine unazotarajia')} value={v} onChange={setV} autoFocus />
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
      {L('Remove from plan', 'Ondoa kwenye mpango')}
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
      title={rec ? L('Bill', 'Bili') : L('Add a bill', 'Ongeza bili')}
      canSave={name.trim() !== '' && parseKes(amount) != null && dueOk}
      onSave={() => {
        const f = { name: name.trim(), amount: parseKes(amount), due: dueDay, kind: loan ? 'loan' : null }
        if (rec) store.patch('budget_lines', rec.id, f)
        else onAdd(f)
      }}
      onClose={onClose}
    >
      <TextField label={L('Name, e.g. Rent', 'Jina, mf. Kodi')} value={name} onChange={setName} autoFocus />
      <KesField label={L('Amount', 'Kiasi')} value={amount} onChange={setAmount} />
      <TextField
        label={L('Due day (optional)', 'Tarehe ya kulipa (si lazima)')}
        value={due}
        onChange={(t) => setDue(t.replace(/\D/g, '').slice(0, 2))}
        inputMode="numeric"
        hint={L('Day of the month, 1–31', 'Siku ya mwezi, 1–31')}
        error={!dueOk}
      />
      <label className="check">
        <input type="checkbox" checked={loan} onChange={(e) => setLoan(e.target.checked)} />
        {L('Loan or contribution (Fuliza, SACCO, chama…)', 'Mkopo au mchango (Fuliza, SACCO, chama…)')}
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
      title={rec ? L('Savings', 'Akiba') : L('Add savings', 'Ongeza akiba')}
      canSave={name.trim() !== '' && parseKes(amount) != null}
      onSave={() => {
        const f = { name: name.trim(), amount: parseKes(amount) }
        if (rec) store.patch('budget_lines', rec.id, f)
        else onAdd(f)
      }}
      onClose={onClose}
    >
      <TextField label={L('Name, e.g. Emergency fund', 'Jina, mf. Akiba ya dharura')} value={name} onChange={setName} autoFocus />
      <KesField label={L('Amount', 'Kiasi')} value={amount} onChange={setAmount} />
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
      title={rec ? L('Spending limit', 'Kikomo cha matumizi') : L('Add a spending limit', 'Weka kikomo cha matumizi')}
      canSave={catId != null && parseKes(amount) != null}
      onSave={() => {
        const f = { cat_id: catId, amount: parseKes(amount) }
        if (rec) store.patch('budget_lines', rec.id, f)
        else onAdd(f)
      }}
      onClose={onClose}
    >
      {cats.length === 0 && <Muted>{L('Every category already has a limit this month.', 'Kila kategoria tayari ina kikomo mwezi huu.')}</Muted>}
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
      <KesField label={L('Limit for the month', 'Kikomo cha mwezi')} value={amount} onChange={setAmount} />
      <RemoveButton rec={rec} onClose={onClose} />
    </FormSheet>
  )
}
