import { useState } from 'react'
import { ymAdd, type GoalView } from '../data/budget'
import { lineAmount, perMonth } from '../data/goals'
import { byPosition, get, live, num, str, type Rec, type Snapshot } from '../data/store'
import { kes, monthLabel, monthName, parseKes, shortDate } from '../app/format'
import { L, count } from '../app/lang'
import { newId, store, useBudget } from '../app/services'
import { Bar, Card, Chip, Confirm, FormSheet, KesField, Muted, Row, Sheet, TextField } from '../app/ui'

/* Savings goals (Premium), as in the Android app: a target, an optional date, money from monthly savings lines and one-off amounts. */

const months = (n: number) => count(n, 'month', 'months', 'mwezi', 'miezi')
const linesOf = (s: Snapshot, ym: string) => live(s, 'budget_lines').filter((l) => str(l, 'ym') === ym).sort(byPosition)
export const goalsOf = (s: Snapshot) => live(s, 'goals').sort((a, b) => a.updatedAt - b.updatedAt)

export function goalStatus(p: GoalView, by: string | undefined): string {
  switch (p.state) {
    case 'REACHED':
      return L('Reached', 'Limefikiwa')
    case 'SHORT':
      return L(`${kes(p.left)} short at ${monthLabel(by!)}`, `Pungufu ${kes(p.left)} ${monthLabel(by!)}`)
    case 'ON_TRACK':
      return L(`On track for ${monthLabel(by!)}`, `Uko kwenye mstari kwa ${monthLabel(by!)}`)
    case 'BEHIND':
      return p.monthly > 0 ? L(`Behind: needs ${kes(p.need)} a month`, `Nyuma: inahitaji ${kes(p.need)} kwa mwezi`) : L(`Needs ${kes(p.need)} a month`, `Inahitaji ${kes(p.need)} kwa mwezi`)
    case 'ETA':
      return L(`Reached around ${monthLabel(p.eta!)} at this rate`, `Litafikiwa karibu ${monthLabel(p.eta!)} kwa kasi hii`)
    default:
      return L('Nothing going in each month yet', 'Hakuna kinachowekwa kila mwezi bado')
  }
}
const toneOf = (p: GoalView) => (p.state === 'SHORT' ? 'over' : p.state === 'BEHIND' || p.state === 'NOTHING' ? 'amber' : 'ok')

/** One goal: name, %, bar, saved of target, and where it stands. */
export function GoalRow({ g, p, onClick }: { g: Rec; p: GoalView; onClick: () => void }) {
  const by = str(g, 'by_ym')
  return (
    <button type="button" className="goal-row" onClick={onClick}>
      <span className="goal-head">
        <strong>{str(g, 'name')}</strong>
        <span>{Math.floor(p.pct)}%</span>
      </span>
      <Bar pct={p.pct} tone={p.state === 'SHORT' ? 'over' : 'ok'} label={L(`${str(g, 'name')}: saved so far`, `${str(g, 'name')}: kilichowekwa`)} />
      <small className="muted">
        {kes(p.saved)} {L('of', 'kati ya')} {kes(num(g, 'target') ?? 0)}
        {by ? ` · ${L('by', 'kufikia')} ${monthLabel(by)}` : ''}
      </small>
      <small className={`goal-status ${toneOf(p)}`}>{goalStatus(p, by)}</small>
    </button>
  )
}

type View = { k: 'list' } | { k: 'goal'; id: string } | { k: 'edit'; id: string | null; back: View } | { k: 'move'; id: string; sign: 1 | -1 } | { k: 'fund'; id: string }

/** The goals list and everything it opens, one sheet at a time. [start] opens straight to a goal or a new one. */
export function Goals({ snap, today, start, onMessage, onClose }: {
  snap: Snapshot; today: string; start?: { id: string | null }; onMessage: (m: string) => void; onClose: () => void
}) {
  const [view, setView] = useState<View>(start ? (start.id ? { k: 'goal', id: start.id } : { k: 'edit', id: null, back: { k: 'list' } }) : { k: 'list' })
  const v = useBudget(snap, today)
  const list = () => setView({ k: 'list' })
  switch (view.k) {
    case 'list':
      return <GoalsList key="list" snap={snap} v={v.goals} onOpen={(id) => setView({ k: 'goal', id })} onNew={() => setView({ k: 'edit', id: null, back: view })} onClose={onClose} />
    case 'goal':
      return (
        <GoalSheet key={`g${view.id}`} snap={snap} today={today} id={view.id} onMessage={onMessage} onClose={list}
          onEdit={() => setView({ k: 'edit', id: view.id, back: view })} onMove={(sign) => setView({ k: 'move', id: view.id, sign })} onFund={() => setView({ k: 'fund', id: view.id })} />
      )
    case 'edit':
      return <GoalEdit key={`e${view.id}`} snap={snap} today={today} id={view.id} onSaved={(id) => setView({ k: 'goal', id })} onClose={() => setView(view.back)} />
    case 'move':
      return <GoalMove key="m" snap={snap} today={today} id={view.id} sign={view.sign} onMessage={onMessage} onClose={() => setView({ k: 'goal', id: view.id })} />
    case 'fund':
      return <GoalFund key="f" snap={snap} today={today} id={view.id} onMessage={onMessage} onClose={() => setView({ k: 'goal', id: view.id })} />
  }
}

function GoalsList({ snap, v, onOpen, onNew, onClose }: { snap: Snapshot; v: Record<string, GoalView>; onOpen: (id: string) => void; onNew: () => void; onClose: () => void }) {
  const goals = goalsOf(snap).filter((g) => v[g.id])
  const target = goals.reduce((a, g) => a + (num(g, 'target') ?? 0), 0)
  return (
    <Sheet title={L('Savings goals', 'Malengo ya akiba')} onClose={onClose}>
      {goals.length === 0 ? (
        <>
          <p>
            <b>{L('Save for something specific', 'Weka akiba kwa jambo maalum')}</b>
          </p>
          <Muted>
            {L('An emergency fund, school fees, a new phone. Set a target and a date, link a monthly savings line, and see how close you are.',
              'Akiba ya dharura, karo, simu mpya. Weka lengo na tarehe, unganisha akiba ya kila mwezi, na uone umefika wapi.')}
          </Muted>
        </>
      ) : (
        <>
          <p className="big-money">{kes(goals.reduce((a, g) => a + v[g.id].saved, 0))}</p>
          <Muted>
            {L(`saved towards ${goals.length} ${goals.length === 1 ? 'goal' : 'goals'}, ${kes(target)} in all. Tap a goal to add money or change it.`,
              `zimewekwa kwa malengo ${goals.length}, ${kes(target)} kwa jumla. Gusa lengo kuongeza pesa au kulibadilisha.`)}
          </Muted>
          <Card>
            {goals.map((g) => <GoalRow key={g.id} g={g} p={v[g.id]} onClick={() => onOpen(g.id)} />)}
          </Card>
        </>
      )}
      <button type="button" className="btn wide" onClick={onNew}>
        {L('New goal', 'Lengo jipya')}
      </button>
    </Sheet>
  )
}

function GoalSheet({ snap, today, id, onEdit, onMove, onFund, onMessage, onClose }: {
  snap: Snapshot; today: string; id: string; onEdit: () => void; onMove: (sign: 1 | -1) => void; onFund: () => void; onMessage: (m: string) => void; onClose: () => void
}) {
  const v = useBudget(snap, today)
  const [confirm, setConfirm] = useState(false)
  const g = get(snap, 'goals', id)
  const p = v.goals[id]
  if (!g || !p) return null
  const cur = v.currentMonth
  const target = num(g, 'target') ?? 0
  const by = str(g, 'by_ym')
  const name = str(g, 'name') ?? ''
  const planned = get(snap, 'months', cur) != null || linesOf(snap, cur).length > 0

  // Where the money came from, newest first, then what was there at the start
  type H = { date: string; title: string; sub: string; v: number; move: Rec | null }
  const hist: H[] = [
    ...live(snap, 'goal_moves').filter((m) => str(m, 'goal_id') === id).map((m) => {
      const a = num(m, 'amount') ?? 0
      return { date: str(m, 'date') ?? '', title: str(m, 'note') ?? (a > 0 ? L('Added', 'Imeongezwa') : L('Taken out', 'Imetolewa')), sub: str(m, 'date') ? shortDate(str(m, 'date')!) : '', v: a, move: m }
    }),
    ...live(snap, 'budget_lines')
      .filter((l) => str(l, 'goal_id') === id && str(l, 'type') === 'save' && (str(l, 'ym') ?? '9') <= cur && (num(l, 'amount') ?? 0) > 0)
      .map((l) => ({ date: `${str(l, 'ym')}-01`, title: `${str(l, 'name') ?? L('Savings', 'Akiba')} · ${monthLabel(str(l, 'ym')!)}`, sub: L('Monthly savings line', 'Akiba ya kila mwezi'), v: num(l, 'amount') ?? 0, move: null })),
  ].sort((a, b) => (a.date < b.date ? 1 : -1))
  const startAmt = num(g, 'start') ?? 0
  if (startAmt > 0) hist.push({ date: '', title: L('Already saved when you started', 'Ulichokuwa nacho ulipoanza'), sub: L('Starting amount', 'Kiasi cha kuanzia'), v: startAmt, move: null })

  return (
    <Sheet title={name} onClose={onClose}>
      <div className="goal-top">
        <span className="big-money">{kes(p.saved)}</span>
        <b>{Math.floor(p.pct)}%</b>
      </div>
      <Bar pct={p.pct} tone={p.state === 'SHORT' ? 'over' : 'ok'} label={L(`${str(g, 'name')}: saved so far`, `${str(g, 'name')}: kilichowekwa`)} />
      <Muted>
        {(p.left > 0 ? L(`${kes(p.left)} to go of ${kes(target)}`, `${kes(p.left)} zimebaki kati ya ${kes(target)}`) : L(`You reached ${kes(target)}`, `Umefikia ${kes(target)}`)) +
          (by ? ` · ${L('target', 'lengo')} ${monthLabel(by)}` : '')}
      </Muted>
      <p className={`goal-status ${toneOf(p)}`}>{goalStatus(p, by)}</p>
      {p.left > 0 && (
        <Card>
          <Row label={L('Going in this month', 'Inawekwa mwezi huu')} value={p.monthly > 0 ? kes(p.monthly) : L('Nothing planned yet', 'Hakuna kilichopangwa')} />
          {by && <Row label={L('Months left', 'Miezi iliyobaki')} value={(p.monthsLeft ?? 0) > 0 ? months(p.monthsLeft!) : L('None', 'Hakuna')} />}
          {p.eta && <Row label={L('At this rate, reached by', 'Kwa kasi hii, litafikiwa')} value={monthLabel(p.eta)} />}
          {planned ? (
            <button type="button" className="btn ghost wide" onClick={onFund}>
              {p.monthly > 0
                ? L('Change the monthly amount', 'Badilisha kiasi cha kila mwezi')
                : L('Save for it every month', 'Weka akiba kila mwezi') + (by && p.need > 0 ? ` (${kes(p.need)})` : '')}
            </button>
          ) : (
            <Muted>{L(`Plan ${monthLabel(cur)} in Budget to save for this goal every month.`, `Panga ${monthLabel(cur)} kwenye Bajeti ili kuweka akiba kwa lengo hili kila mwezi.`)}</Muted>
          )}
        </Card>
      )}
      <div className="actions">
        <button type="button" className="btn" onClick={() => onMove(1)}>
          {L('Add money', 'Ongeza pesa')}
        </button>
        <button type="button" className="btn ghost" disabled={p.saved <= 0} onClick={() => onMove(-1)}>
          {L('Take out', 'Toa')}
        </button>
      </div>
      {hist.length > 0 && (
        <>
          <h3>{L('History', 'Historia')}</h3>
          <ul className="goal-hist">
            {hist.map((h, i) => (
              <li key={h.move?.id ?? `${h.date}${i}`}>
                <span>
                  {h.title}
                  <small>{h.sub}</small>
                </span>
                <b className={h.v < 0 ? 'neg' : ''}>{(h.v < 0 ? '− ' : '+ ') + kes(Math.abs(h.v))}</b>
                {h.move && (
                  <button type="button" className="icon" aria-label={L(`Remove ${h.title}, ${kes(Math.abs(h.v))}`, `Ondoa ${h.title}, ${kes(Math.abs(h.v))}`)} onClick={() => {
                    store.delete('goal_moves', h.move!.id)
                    onMessage(L('Entry removed', 'Imeondolewa'))
                  }}>
                    ✕
                  </button>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
      <button type="button" className="btn ghost wide" onClick={onEdit}>
        {L('Edit goal', 'Badilisha lengo')}
      </button>
      <button type="button" className="link danger" onClick={() => setConfirm(true)}>
        {L('Delete this goal', 'Futa lengo hili')}
      </button>
      {confirm && (
        <Confirm
          title={L(`Delete ${name}?`, `Futa ${name}?`)}
          text={L('The goal and its history go. Savings lines linked to it stay in Budget as ordinary savings.', 'Lengo na historia yake vitaondoka. Akiba zilizounganishwa zinabaki kwenye Bajeti kama akiba za kawaida.')}
          confirm={L('Delete goal', 'Futa lengo')}
          danger
          onConfirm={() => {
            live(snap, 'goal_moves').filter((m) => str(m, 'goal_id') === id).forEach((m) => store.delete('goal_moves', m.id))
            live(snap, 'budget_lines').filter((l) => str(l, 'goal_id') === id).forEach((l) => store.patch('budget_lines', l.id, { goal_id: null }))
            store.delete('goals', id)
            onMessage(L('Goal deleted', 'Lengo limefutwa'))
            onClose()
          }}
          onClose={() => setConfirm(false)}
        />
      )}
    </Sheet>
  )
}

/** New or edit a goal; a new one can add a monthly savings line sized to reach it, never more than the plan has free. */
function GoalEdit({ snap, today, id, onSaved, onClose }: { snap: Snapshot; today: string; id: string | null; onSaved: (id: string) => void; onClose: () => void }) {
  const v = useBudget(snap, today)
  const g = id ? get(snap, 'goals', id) : undefined
  const cur = v.currentMonth
  const [name, setName] = useState(str(g, 'name') ?? '')
  const [target, setTarget] = useState(String(num(g, 'target') ?? ''))
  const [start, setStart] = useState((num(g, 'start') ?? 0) > 0 ? String(num(g, 'start')) : '')
  const [by, setBy] = useState<string | null>(str(g, 'by_ym') ?? null)
  const [addLine, setAddLine] = useState(true)
  const planned = get(snap, 'months', cur) != null
  const t = parseKes(target) ?? 0
  const st = parseKes(start) ?? 0
  const per = perMonth(t, st, by, cur)
  const c = v.months[cur]
  const free = c.hasPlan ? Math.max(0, c.unallocated) : 0
  const amt = lineAmount(per, free)
  let saved = ''
  return (
    <FormSheet
      title={g ? L('Edit goal', 'Badilisha lengo') : L('New savings goal', 'Lengo jipya la akiba')}
      canSave={name.trim() !== '' && t > 0}
      saveLabel={g ? L('Save changes', 'Hifadhi') : L('Create goal', 'Unda lengo')}
      onSave={() => {
        const f = { name: name.trim(), target: t, start: st, by_ym: by }
        saved = g?.id ?? newId()
        if (g) store.patch('goals', saved, f)
        else {
          store.put('goals', saved, f)
          if (planned && addLine) store.put('budget_lines', newId(), { ym: cur, type: 'save', name: name.trim(), amount: amt, goal_id: saved, position: linesOf(snap, cur).length })
        }
      }}
      onClose={() => (saved ? onSaved(saved) : onClose())}
    >
      <TextField label={L('What are you saving for?', 'Unaweka akiba kwa ajili ya nini?')} hint={L('e.g. Emergency fund, school fees', 'mf. Akiba ya dharura, karo')} value={name} onChange={setName} maxLength={40} autoFocus />
      <KesField label={L('Target', 'Lengo')} value={target} onChange={setTarget} />
      <div className="field">
        <span>{L('By', 'Kufikia')}</span>
        {by == null ? (
          <button type="button" className="link" onClick={() => setBy(ymAdd(cur, 12))}>
            {L('No date · add one', 'Hakuna tarehe · weka')}
          </button>
        ) : (
          <div className="month-pick" role="group" aria-label={L('Target month', 'Mwezi wa lengo')}>
            <button type="button" className="icon" aria-label={L('Target month earlier', 'Mwezi wa lengo mapema')} disabled={by <= ymAdd(cur, 1)} onClick={() => setBy(ymAdd(by, -1))}>‹</button>
            <b aria-live="polite">{monthLabel(by)}</b>
            <button type="button" className="icon" aria-label={L('Target month later', 'Mwezi wa lengo baadaye')} onClick={() => setBy(ymAdd(by, 1))}>›</button>
            <button type="button" className="icon" aria-label={L('No date', 'Hakuna tarehe')} onClick={() => setBy(null)}>✕</button>
          </div>
        )}
      </div>
      <KesField label={L('Already saved (optional)', 'Ulichonacho tayari (si lazima)')} value={start} onChange={setStart} />
      {t > 0 && (
        <Muted>
          {t - st <= 0
            ? L('You already have enough saved for this.', 'Tayari una akiba ya kutosha kwa hili.')
            : per > 0
              ? L(`About ${kes(per)} a month gets you there by ${monthLabel(by!)}.`, `Takriban ${kes(per)} kwa mwezi itakufikisha ${monthLabel(by!)}.`)
              : L(`${kes(t - st)} to go. Add a date to see how much to save each month.`, `${kes(t - st)} zimebaki. Weka tarehe uone kiasi cha kila mwezi.`)}
        </Muted>
      )}
      {!g && planned && (
        <label className="check-row">
          <input type="checkbox" checked={addLine} onChange={(e) => setAddLine(e.target.checked)} />
          <span>
            {L('Add a monthly savings line for it in Budget', 'Ongeza akiba ya kila mwezi kwenye Bajeti')}
            <small>
              {per === 0
                ? L('You can set the amount in Budget', 'Unaweza kuweka kiasi kwenye Bajeti')
                : amt < per && amt > 0
                  ? L(`${kes(amt)} a month: that's all your ${monthName(cur)} plan has free (raise it later in Budget)`, `${kes(amt)} kwa mwezi: ndicho mpango wako wa ${monthName(cur)} unacho bila kazi`)
                  : amt < per
                    ? L(`Your ${monthName(cur)} plan has nothing free, so it starts at KES 0. Lower a limit to fund it.`, `Mpango wako wa ${monthName(cur)} hauna nafasi, kwa hiyo unaanza na KES 0. Punguza kikomo ili kuufadhili.`)
                    : L(`${kes(per)} a month, starting ${monthName(cur)}`, `${kes(per)} kwa mwezi, kuanzia ${monthName(cur)}`)}
            </small>
          </span>
        </label>
      )}
    </FormSheet>
  )
}

/** Add money to a goal or take some out: one-off amounts outside the monthly plan. */
function GoalMove({ snap, today, id, sign, onMessage, onClose }: { snap: Snapshot; today: string; id: string; sign: 1 | -1; onMessage: (m: string) => void; onClose: () => void }) {
  const v = useBudget(snap, today)
  const [amount, setAmount] = useState('')
  const [note, setNote] = useState('')
  const g = get(snap, 'goals', id)
  const before = v.goals[id]
  if (!g || !before) return null
  const name = str(g, 'name') ?? ''
  const a = parseKes(amount) ?? 0
  const tooMuch = sign < 0 && a > before.saved
  return (
    <FormSheet
      title={sign > 0 ? L(`Add to ${name}`, `Ongeza kwa ${name}`) : L(`Take out of ${name}`, `Toa kutoka ${name}`)}
      canSave={a > 0 && !tooMuch}
      onSave={() => {
        store.put('goal_moves', newId(), { goal_id: id, date: today, amount: sign * a, note: note.trim() || null })
        onMessage(before.left > 0 && a * sign >= before.left ? L(`Goal reached: ${name}!`, `Lengo limefikiwa: ${name}!`)
          : sign > 0 ? L(`${kes(a)} added`, `${kes(a)} imeongezwa`) : L(`${kes(a)} taken out`, `${kes(a)} imetolewa`))
      }}
      onClose={onClose}
    >
      <KesField label={L('Amount', 'Kiasi')} value={amount} onChange={setAmount} autoFocus big />
      <TextField label={sign > 0 ? L('Note (optional), e.g. Bonus', 'Maelezo (si lazima), mf. Bonasi') : L('Note (optional), e.g. Car repair', 'Maelezo (si lazima), mf. Matengenezo ya gari')}
        value={note} onChange={setNote} maxLength={60}
        error={tooMuch ? L(`Only ${kes(before.saved)} is saved`, `Ni ${kes(before.saved)} tu zilizowekwa`) : null}
        hint={sign > 0 ? L('For one-off amounts. Monthly savings lines linked to this goal are counted for you.', 'Kwa kiasi cha mara moja. Akiba za kila mwezi zilizounganishwa zinahesabiwa zenyewe.')
          : L("Money you used from this goal. It doesn't change your spending budget.", 'Pesa ulizotumia kutoka lengo hili. Haibadilishi bajeti yako ya matumizi.')} />
    </FormSheet>
  )
}

/** Link (or resize) this month's savings line for a goal, or link an existing unlinked savings line. */
function GoalFund({ snap, today, id, onMessage, onClose }: { snap: Snapshot; today: string; id: string; onMessage: (m: string) => void; onClose: () => void }) {
  const v = useBudget(snap, today)
  const g = get(snap, 'goals', id)
  const p = v.goals[id]
  const [amount, setAmount] = useState(String((p?.monthly || p?.need) || ''))
  if (!g || !p) return null
  const cur = v.currentMonth
  const name = str(g, 'name') ?? ''
  const saves = linesOf(snap, cur).filter((l) => str(l, 'type') === 'save')
  const linked = saves.filter((l) => str(l, 'goal_id') === id)
  const unlinked = saves.filter((l) => !str(l, 'goal_id'))
  const c = v.months[cur]
  const free = c.hasPlan ? Math.max(0, c.unallocated) : 0
  return (
    <FormSheet
      title={L('Save every month', 'Weka akiba kila mwezi')}
      canSave={parseKes(amount) != null}
      onSave={() => {
        const a = parseKes(amount)!
        if (linked.length > 0) {
          store.patch('budget_lines', linked[0].id, { amount: a })
          linked.slice(1).forEach((l) => store.patch('budget_lines', l.id, { goal_id: null }))
        } else store.put('budget_lines', newId(), { ym: cur, type: 'save', name, amount: a, goal_id: id, position: linesOf(snap, cur).length })
        onMessage(L(`${kes(a)} a month for ${name}`, `${kes(a)} kwa mwezi kwa ${name}`))
      }}
      onClose={onClose}
    >
      <Muted>
        {L(`Money for ${name} comes from a savings line in your ${monthLabel(cur)} budget. It's set aside before spending, and copying the month keeps it going.`,
          `Pesa za ${name} zinatoka kwenye akiba ya bajeti yako ya ${monthLabel(cur)}. Inatengwa kabla ya matumizi, na kunakili mwezi kunaiendeleza.`)}
      </Muted>
      <KesField label={L('Amount each month', 'Kiasi kila mwezi')} value={amount} onChange={setAmount} autoFocus />
      <Muted>
        {(free > 0 ? L(`${kes(free)} of your ${monthName(cur)} plan is still free.`, `${kes(free)} ya mpango wako wa ${monthName(cur)} bado haijapangwa.`)
          : L(`Your ${monthName(cur)} plan has nothing free, so more here means less in a spending limit.`, `Mpango wako wa ${monthName(cur)} hauna nafasi, kwa hiyo zaidi hapa ni kidogo kwenye kikomo.`)) +
          (str(g, 'by_ym') && p.need > 0 ? L(` Needed: ${kes(p.need)} a month.`, ` Inahitajika: ${kes(p.need)} kwa mwezi.`) : '')}
      </Muted>
      {unlinked.length > 0 && p.monthly === 0 && (
        <>
          <b>{L('Or use an existing savings line', 'Au tumia akiba iliyopo')}</b>
          <div className="chips">
            {unlinked.map((l) => (
              <Chip key={l.id} onClick={() => {
                store.patch('budget_lines', l.id, { goal_id: id })
                onMessage(L(`${str(l, 'name')} now goes to ${name}`, `${str(l, 'name')} sasa inaenda kwa ${name}`))
                onClose()
              }}>
                {str(l, 'name')} · {kes(num(l, 'amount') ?? 0)}
              </Chip>
            ))}
          </div>
        </>
      )}
    </FormSheet>
  )
}
