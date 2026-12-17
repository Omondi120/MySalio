/* The views Insights opens: month summary, all spending, one category, one day, unplanned, payment methods, dates. */
import { useState } from 'react'
import { dateAdd, ymAdd, type BudgetView } from '../data/budget'
import { monthFindings, sum, weekStart, type Finding, type Range, type Scope, type Trend, type Tx } from '../data/insights'
import type { Snapshot } from '../data/store'
import { dayLabel, kes, monthLabel, monthName, shortDate } from '../app/format'
import { L, categories, methodLabel, purchases } from '../app/lang'
import { Bar, Muted, Sheet } from '../app/ui'

export const METHOD_ORDER = ['M-Pesa', 'Bank', 'Cash'] as const
export const METHOD_COLORS: Record<string, string> = { 'M-Pesa': '#2e9e5b', Bank: '#1f5fa8', Cash: '#c27c0e' }

export type SheetState =
  | { kind: 'summary' }
  | { kind: 'all' }
  | { kind: 'cat'; catId: string }
  | { kind: 'day'; date: string }
  | { kind: 'unplanned' }
  | { kind: 'methods' }
  | { kind: 'range' }

/** What every Insights view needs to know. */
export interface Ctx {
  snap: Snapshot
  view: BudgetView
  ym: string
  cur: string
  today: string
  yesterday: string
  all: Tx[]
  P: Scope
  t: Trend
  short: string
  catName: (id: string) => string
  catIcon: (id: string) => string
  open: (s: SheetState) => void
  onGo: (tab: 'budget' | 'records') => void
}

export function InsightsSheet({ ctx, sheet, custom, onRange, onClose }: {
  ctx: Ctx
  sheet: SheetState
  custom: Range | null
  onRange: (r: Range | null) => void
  onClose: () => void
}) {
  switch (sheet.kind) {
    case 'summary':
      return <SummarySheet ctx={ctx} onClose={onClose} />
    case 'all':
      return <AllSpendingSheet ctx={ctx} onClose={onClose} />
    case 'cat':
      return <CategorySheet ctx={ctx} catId={sheet.catId} onClose={onClose} />
    case 'day':
      return (
        <PurchasesSheet
          ctx={ctx}
          title={dayLabel(sheet.date, ctx.today, ctx.yesterday)}
          tx={ctx.all.filter((t) => t.date === sheet.date)}
          empty={L('Nothing spent this day.', 'Hakuna matumizi siku hii.')}
          onClose={onClose}
        />
      )
    case 'unplanned':
      return (
        <PurchasesSheet
          ctx={ctx}
          title={L('Unplanned purchases', 'Manunuzi yasiyopangwa')}
          intro={L('Spending in categories that had no limit in that month’s plan.', 'Matumizi kwenye kategoria zisizo na kikomo katika mpango wa mwezi huo.')}
          tx={ctx.P.tx.filter(ctx.P.isUnplanned)}
          empty={L(`Nothing unplanned ${ctx.short}.`, `Hakuna yasiyopangwa ${ctx.short}.`)}
          onClose={onClose}
        />
      )
    case 'methods':
      return <MethodsSheet ctx={ctx} onClose={onClose} />
    case 'range':
      return <RangeSheet today={ctx.today} custom={custom} onRange={onRange} onClose={onClose} />
  }
}

function TxRow({ ctx, t, showDate = true, showCat = true }: { ctx: Ctx; t: Tx; showDate?: boolean; showCat?: boolean }) {
  const sub = [
    t.note && showCat ? ctx.catName(t.catId) : null,
    methodLabel(t.method),
    showDate ? dayLabel(t.date, ctx.today, ctx.yesterday) : null,
    ctx.P.isUnplanned(t) ? L('Unplanned', 'Bila mpango') : null,
  ]
    .filter(Boolean)
    .join(' · ')
  return (
    <li className="tx static">
      <span className="tx-icon">{ctx.catIcon(t.catId)}</span>
      <span className="tx-main">
        <span>{t.note ?? ctx.catName(t.catId)}</span>
        <small>{sub}</small>
      </span>
      <span className="tx-amount">{kes(t.amount)}</span>
    </li>
  )
}

const newestFirst = (a: Tx, b: Tx) => (a.date < b.date ? 1 : a.date > b.date ? -1 : b.amount - a.amount)

function PurchasesSheet({ ctx, title, intro, tx, empty, onClose }: { ctx: Ctx; title: string; intro?: string; tx: Tx[]; empty: string; onClose: () => void }) {
  return (
    <Sheet title={title} onClose={onClose}>
      {intro && <Muted>{intro}</Muted>}
      <p className="big-num">{kes(sum(tx))}</p>
      <Muted>{purchases(tx.length)}</Muted>
      {tx.length === 0 ? <Muted>{empty}</Muted> : <ul className="tx-list">{[...tx].sort(newestFirst).map((t) => <TxRow key={t.id} ctx={ctx} t={t} />)}</ul>}
    </Sheet>
  )
}

const TONE_ICON: Record<Finding['tone'], string> = { red: '!', amber: '↗', green: '✓', info: 'i' }

function SummarySheet({ ctx, onClose }: { ctx: Ctx; onClose: () => void }) {
  const { view, ym, snap, all, today, catName, open, onGo } = ctx
  const c = view.months[ym]
  const F = monthFindings({ view, ym, snap, all, today, catName, monthName, dayName: shortDate, kes })
  const follow = (f: Finding) => {
    const g = f.go
    if (!g) return
    if (g.to === 'budget') {
      onClose()
      onGo('budget')
    } else if (g.to === 'trend') onClose()
    else if (g.to === 'cat') open({ kind: 'cat', catId: g.catId })
    else if (g.to === 'day') open({ kind: 'day', date: g.date })
    else if (g.to === 'unplanned') open({ kind: 'unplanned' })
    else open({ kind: 'all' })
  }
  const groups: [string, Finding[]][] = [
    [L('Worth a look', 'Inahitaji umakini'), F.filter((f) => f.tone === 'red' || f.tone === 'amber')],
    [L('Going well', 'Inaenda vizuri'), F.filter((f) => f.tone === 'green')],
    [L('Worth knowing', 'Vizuri kujua'), F.filter((f) => f.tone === 'info')],
  ]
  return (
    <Sheet title={L(`${monthLabel(ym)} summary`, `Muhtasari wa ${monthLabel(ym)}`)} onClose={onClose}>
      <div className="sgrid">
        <button type="button" className="stat" onClick={() => open({ kind: 'all' })}>
          <small>{L('Spent', 'Umetumia')}</small>
          <b>{kes(c.spent)}</b>
        </button>
        <button type="button" className="stat" onClick={() => open({ kind: 'unplanned' })}>
          <small>{L('Unplanned', 'Bila mpango')}</small>
          <b>{kes(c.unplanned)}</b>
        </button>
        <button
          type="button"
          className="stat"
          onClick={() => {
            onClose()
            onGo('budget')
          }}
        >
          <small>{L('Left', 'Kilichobaki')}</small>
          <b className={c.spendable < 0 ? 'tone-over' : ''}>{kes(c.spendable)}</b>
        </button>
      </div>
      {F.length === 0 && <Muted>{L('Nothing to report yet. Add some spending first.', 'Bado hakuna cha kuripoti. Ongeza matumizi kwanza.')}</Muted>}
      {groups
        .filter(([, list]) => list.length)
        .map(([title, list]) => (
          <section key={title} className="finds">
            <h3>
              {title} <span className="muted">{list.length}</span>
            </h3>
            {list.map((f) => {
              const body = (
                <>
                  <span className={`badge ${f.tone}`} aria-hidden="true">
                    {TONE_ICON[f.tone]}
                  </span>
                  <span className="find-text">
                    <b>{f.title}</b>
                    <small>{f.detail}</small>
                  </span>
                  {f.go && <span className="chev" aria-hidden="true">›</span>}
                </>
              )
              return f.go ? (
                <button key={f.title} type="button" className="find" onClick={() => follow(f)}>
                  {body}
                </button>
              ) : (
                <div key={f.title} className="find">
                  {body}
                </div>
              )
            })}
          </section>
        ))}
    </Sheet>
  )
}

function AllSpendingSheet({ ctx, onClose }: { ctx: Ctx; onClose: () => void }) {
  const { P, view, ym, catName, catIcon, open, short } = ctx
  const c = view.months[ym]
  const cats = Object.entries(P.byCat).sort((a, b) => b[1] - a[1])
  const biggest = [...P.tx].sort((a, b) => b.amount - a.amount).slice(0, 5)
  return (
    <Sheet title={P.monthly ? L('All spending', 'Matumizi yote') : L(`Spending ${short}`, `Matumizi ${short}`)} onClose={onClose}>
      <p className="big-num">{kes(P.spent)}</p>
      <div className="sgrid plain">
        <div className="stat">
          <small>{L('Purchases', 'Manunuzi')}</small>
          <b>{P.tx.length}</b>
        </div>
        <div className="stat">
          <small>{L('Average purchase', 'Wastani wa ununuzi')}</small>
          <b>{kes(P.tx.length ? P.spent / P.tx.length : 0)}</b>
        </div>
        <div className="stat">
          <small>{L('Per day', 'Kwa siku')}</small>
          <b>{kes(P.days ? P.spent / P.days : 0)}</b>
        </div>
      </div>
      {P.tx.length === 0 && <Muted>{L(`Nothing spent ${short} yet.`, `Bado hakuna matumizi ${short}.`)}</Muted>}
      {biggest.length > 0 && (
        <>
          <h3 className="sheet-sec">{L('Biggest purchases', 'Manunuzi makubwa zaidi')}</h3>
          <ul className="tx-list">{biggest.map((t) => <TxRow key={t.id} ctx={ctx} t={t} />)}</ul>
        </>
      )}
      {cats.length > 0 && (
        <>
          <h3 className="sheet-sec">
            {L('Every category', 'Kila kategoria')} · {categories(cats.length)}
          </h3>
          <ul className="catlist">
            {cats.map(([id, v]) => {
              const lim = c.cats.find((x) => x.catId === id)
              const over = !!lim && lim.pct > 100
              const unpl = P.tx.some((t) => t.catId === id && P.isUnplanned(t))
              return (
                <li key={id}>
                  <button type="button" className="pv" onClick={() => open({ kind: 'cat', catId: id })}>
                    <span className="pv-head">
                      <span className="pv-name">
                        {catIcon(id)} {catName(id)}
                        {unpl && <span className="tag">{L('Unplanned', 'Bila mpango')}</span>}
                        {over && <span className="tag over">{L('Over limit', 'Imezidi')}</span>}
                      </span>
                      <span>
                        {kes(v)} · {Math.round((v / P.spent) * 100)}%
                      </span>
                    </span>
                    <span className="bar rank">
                      <span style={{ width: `${(v / cats[0][1]) * 100}%` }} />
                    </span>
                  </button>
                </li>
              )
            })}
          </ul>
        </>
      )}
    </Sheet>
  )
}

function CategorySheet({ ctx, catId, onClose }: { ctx: Ctx; catId: string; onClose: () => void }) {
  const { P, view, ym, catName, catIcon, short } = ctx
  const c = view.months[ym]
  const tx = P.tx.filter((t) => t.catId === catId)
  const spent = sum(tx)
  const lim = c.cats.find((x) => x.catId === catId)
  const tone = !lim ? 'ok' : lim.tone === 'OK' ? 'ok' : lim.tone === 'AMBER' ? 'amber' : 'over'
  return (
    <Sheet title={`${catIcon(catId)} ${catName(catId)}`} onClose={onClose}>
      <p className="big-num">{kes(spent)}</p>
      <Muted>
        {purchases(tx.length)} {short}
        {P.spent ? L(` · ${Math.round((spent / P.spent) * 100)}% of all spending`, ` · ${Math.round((spent / P.spent) * 100)}% ya matumizi yote`) : ''}
      </Muted>
      {lim ? (
        <div className="cat-limit">
          <div className="limit-head">
            <span>{L(`${monthLabel(ym)} limit: ${kes(lim.limit)}`, `Kikomo cha ${monthLabel(ym)}: ${kes(lim.limit)}`)}</span>
            <span className={`tone-${tone}`}>
              {lim.left >= 0 ? L(`${kes(lim.left)} left`, `${kes(lim.left)} imebaki`) : L(`${kes(-lim.left)} over`, `${kes(-lim.left)} zaidi`)}
            </span>
          </div>
          <Bar pct={lim.pct} tone={tone} label={L('Limit used', 'Kikomo kilichotumika')} />
          <Muted>
            {L(`${kes(lim.spent)} spent this month`, `Umetumia ${kes(lim.spent)} mwezi huu`)}
            {lim.carried > 0 ? L(` · includes ${kes(lim.carried)} carried over`, ` · pamoja na ${kes(lim.carried)} iliyohamishwa`) : ''}
          </Muted>
        </div>
      ) : (
        <Muted>
          {L(
            `There’s no limit for ${catName(catId)} in ${monthLabel(ym)}, so this spending counts as unplanned. Add a limit on Budget if it’s a regular cost.`,
            `Hakuna kikomo cha ${catName(catId)} katika ${monthLabel(ym)}, kwa hiyo matumizi haya ni bila mpango. Ongeza kikomo kwenye Bajeti kama ni gharama ya kawaida.`,
          )}
        </Muted>
      )}
      {tx.length > 0 && <ul className="tx-list">{[...tx].sort(newestFirst).map((t) => <TxRow key={t.id} ctx={ctx} t={t} showCat={false} />)}</ul>}
    </Sheet>
  )
}

function MethodsSheet({ ctx, onClose }: { ctx: Ctx; onClose: () => void }) {
  const { P, catName, short } = ctx
  const rows = METHOD_ORDER.map((m) => {
    const list = P.tx.filter((t) => t.method === m), v = sum(list)
    const by: Record<string, number> = {}
    for (const t of list) by[t.catId] = (by[t.catId] ?? 0) + t.amount
    const top = Object.entries(by).sort((a, b) => b[1] - a[1])[0]
    return { m, v, n: list.length, avg: list.length ? v / list.length : 0, top }
  }).sort((a, b) => b.v - a.v)
  const lead = rows[0]
  return (
    <Sheet title={L('Payment methods', 'Njia za malipo')} onClose={onClose}>
      <p className="big-num small">
        {P.spent && lead.v ? `${methodLabel(lead.m)} · ${Math.round((lead.v / P.spent) * 100)}%` : L('No spending yet', 'Bado hakuna matumizi')}
      </p>
      <Muted>
        {P.spent && lead.v
          ? L(`Most of your spending ${short} went through ${methodLabel(lead.m)}.`, `Matumizi yako mengi ${short} yalipitia ${methodLabel(lead.m)}.`)
          : L('Add a purchase to see how you pay.', 'Ongeza ununuzi uone jinsi unavyolipa.')}
      </Muted>
      <div className="stack" aria-hidden="true">
        {P.spent > 0 && rows.map((r) => <span key={r.m} style={{ width: `${(r.v / P.spent) * 100}%`, background: METHOD_COLORS[r.m] }} />)}
      </div>
      <ul className="tx-list">
        {rows.map((r) => (
          <li key={r.m} className="tx static">
            <span className="dot big" style={{ background: METHOD_COLORS[r.m] }} />
            <span className="tx-main">
              <span>{methodLabel(r.m)}</span>
              <small>
                {r.n
                  ? `${purchases(r.n)}${L(' · average ', ' · wastani ')}${kes(r.avg)}${r.top ? L(` · mostly ${catName(r.top[0])}`, ` · zaidi ${catName(r.top[0])}`) : ''}`
                  : L(`Not used ${short}`, `Haikutumika ${short}`)}
              </small>
            </span>
            <span className="tx-amount">
              {kes(r.v)}
              <small>{P.spent ? Math.round((r.v / P.spent) * 100) : 0}%</small>
            </span>
          </li>
        ))}
      </ul>
    </Sheet>
  )
}

function RangeSheet({ today, custom, onRange, onClose }: { today: string; custom: Range | null; onRange: (r: Range | null) => void; onClose: () => void }) {
  const [from, setFrom] = useState(custom?.[0] ?? dateAdd(today, -13))
  const [to, setTo] = useState(custom?.[1] ?? today)
  const ok = !!from && !!to && from <= to && to <= today
  const lastWeek = dateAdd(weekStart(today), -7)
  const prevMonthStart = `${ymAdd(today.slice(0, 7), -1)}-01`
  const prevMonthEnd = dateAdd(`${today.slice(0, 7)}-01`, -1)
  const picks: [string, string, string][] = [
    [L('Last 7 days', 'Siku 7 zilizopita'), dateAdd(today, -6), today],
    [L('Last 30 days', 'Siku 30 zilizopita'), dateAdd(today, -29), today],
    [L('Last week', 'Wiki iliyopita'), lastWeek, dateAdd(lastWeek, 6)],
    [monthLabel(prevMonthStart.slice(0, 7)), prevMonthStart, prevMonthEnd],
    [L('This year', 'Mwaka huu'), `${today.slice(0, 4)}-01-01`, today],
  ]
  return (
    <Sheet title={L('Custom range', 'Tarehe ulizochagua')} onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          if (!ok) return
          onRange([from, to])
          onClose()
        }}
      >
        <Muted>{L('Insights will show only spending between these dates.', 'Uchambuzi utaonyesha matumizi kati ya tarehe hizi tu.')}</Muted>
        <div className="range-in">
          <label className="field">
            <span>{L('From', 'Kuanzia')}</span>
            <input type="date" value={from} max={today} onChange={(e) => setFrom(e.target.value)} />
          </label>
          <label className="field">
            <span>{L('To', 'Hadi')}</span>
            <input type="date" value={to} max={today} onChange={(e) => setTo(e.target.value)} />
          </label>
        </div>
        {!ok && from && to && (
          <p className="error-text" role="alert">
            {from > to
              ? L('“From” must be on or before “To”.', '“Kuanzia” lazima iwe kabla ya “Hadi” au siku hiyo hiyo.')
              : L('Pick dates up to today.', 'Chagua tarehe hadi leo.')}
          </p>
        )}
        <fieldset>
          <legend>{L('Quick picks', 'Chaguo za haraka')}</legend>
          <div className="chips">
            {picks.map(([label, a, b]) => (
              <button
                key={label}
                type="button"
                className={`chip ${from === a && to === b ? 'on' : ''}`}
                aria-pressed={from === a && to === b}
                onClick={() => {
                  setFrom(a)
                  setTo(b)
                }}
              >
                {label}
              </button>
            ))}
          </div>
        </fieldset>
        <button type="submit" className="btn wide" disabled={!ok}>
          {L('Show this range', 'Onyesha tarehe hizi')}
        </button>
        {custom && (
          <button
            type="button"
            className="btn ghost wide"
            onClick={() => {
              onRange(null)
              onClose()
            }}
          >
            {L('Clear custom range', 'Ondoa tarehe ulizochagua')}
          </button>
        )}
      </form>
    </Sheet>
  )
}
