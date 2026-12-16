import { useState } from 'react'
import { budgetMonthOf, ymAdd } from '../data/budget'
import {
  averageGuide, daysBetween, monthsIn, paceBy, periodRange, scopeOf, trendOf, txOf, type Period, type Range, type Scope,
} from '../data/insights'
import { get, setting, str, type Snapshot } from '../data/store'
import { kes, monthLabel, plural, shortDate } from '../app/format'
import { useBudget } from '../app/services'
import { Card, Muted } from '../app/ui'
import { ForecastCard } from './Home'
import { InsightsSheet, METHOD_COLORS, METHOD_ORDER, type Ctx, type SheetState } from './InsightsSheets'
import { TrendChart, trendSummary, type TrendMode } from './TrendChart'

const PERIODS: [Period, string, string][] = [
  ['today', 'Today', 'Today'],
  ['yesterday', 'Yesterday', 'Yesterday'],
  ['week', 'Week', 'This week'],
  ['month', 'Month', 'This month'],
  ['custom', 'Custom', 'Custom range'],
]

/** Where the money went: a headline, the payday forecast, the trend, categories, unplanned spending, payment methods. */
export function Insights({ snap, today, yesterday, onGo }: { snap: Snapshot; today: string; yesterday: string; onGo: (tab: 'budget' | 'records') => void }) {
  const sd = setting(snap, 'start_day')
  const startDay = typeof sd === 'number' ? sd : 1
  const cur = budgetMonthOf(today, startDay)
  const [picked, setPicked] = useState<string | null>(null)
  const ym = picked ?? cur
  const [period, setPeriod] = useState<Period>('month')
  const [custom, setCustom] = useState<Range | null>(null)
  const [mode, setMode] = useState<TrendMode>('cum')
  const [table, setTable] = useState(false)
  const [sheet, setSheet] = useState<SheetState | null>(null)

  const range = periodRange(period, custom, ym, cur, today)
  const months = [...new Set([ym, ymAdd(ym, -1), ...monthsIn(range, startDay)])]
  const view = useBudget(snap, today, months)
  const all = txOf(snap)
  const c = view.months[ym]
  const P = scopeOf(view, all, ym, range, today)
  const t = trendOf(c, all, cur, today)

  const catName = (id: string) => str(get(snap, 'categories', id), 'name') ?? id
  const catIcon = (id: string) => str(get(snap, 'categories', id), 'icon') ?? '•'
  const periodName = PERIODS.find((p) => p[0] === period)?.[2] ?? 'This month'
  const short = P.monthly
    ? ym === cur ? 'this month' : `in ${monthLabel(ym)}`
    : period === 'custom' && range
      ? range[0] === range[1] ? `on ${shortDate(range[0])}` : `from ${shortDate(range[0])} to ${shortDate(range[1])}`
      : periodName.toLowerCase()
  const ctx: Ctx = { snap, view, ym, cur, today, yesterday, all, P, t, short, catName, catIcon, open: setSheet, onGo }

  const goMonth = (n: number) => {
    const next = ymAdd(ym, n)
    setPicked(next === cur ? null : next)
    if (period !== 'custom') setPeriod('month')
  }
  const choose = (p: Period) => {
    if (p === 'custom') setSheet({ kind: 'range' })
    else setPeriod(p)
  }

  const list = ym === cur ? PERIODS : PERIODS.filter(([k]) => k === 'month' || k === 'custom')
  const isOn = (k: Period) => (P.monthly ? (k === 'month' && period !== 'custom') || (k === 'custom' && period === 'custom') : period === k)

  const nothing = !c.hasPlan && P.monthly && P.tx.length === 0

  return (
    <div className="screen">
      <header className="month-nav">
        <button type="button" className="icon" aria-label="Previous month" onClick={() => goMonth(-1)}>
          ‹
        </button>
        <div>
          <h1>Insights · {monthLabel(ym)}</h1>
        </div>
        <button type="button" className="icon" aria-label="Next month" disabled={ym >= cur} onClick={() => goMonth(1)}>
          ›
        </button>
      </header>

      <div className={`seg ${list.length < 5 ? 'two' : ''}`} role="group" aria-label="Period">
        {list.map(([k, label, full]) => (
          <button key={k} type="button" className={isOn(k) ? 'on' : ''} aria-pressed={isOn(k)} aria-label={full} onClick={() => choose(k)}>
            {label}
          </button>
        ))}
      </div>
      {!P.monthly && range && (
        <p className="plabel">
          {period === 'custom'
            ? range[0] === range[1] ? shortDate(range[0]) : `${shortDate(range[0])} – ${shortDate(range[1])} · ${plural(daysBetween(range[0], range[1]), 'day')}`
            : `${periodName} · ${range[0] === range[1] ? shortDate(range[0]) : `${shortDate(range[0])} – ${shortDate(range[1])}`}`}
          {period === 'custom' && (
            <>
              {' · '}
              <button type="button" className="link inline" onClick={() => setSheet({ kind: 'range' })}>
                Change
              </button>
            </>
          )}
        </p>
      )}

      {nothing ? (
        <Card>
          <h2 className="card-title">Nothing to show for {monthLabel(ym)} yet</h2>
          <Muted>Plan the month and add some spending, and Insights shows where your money goes.</Muted>
          <button type="button" className="btn" onClick={() => onGo('budget')}>
            Plan {monthLabel(ym)}
          </button>
        </Card>
      ) : (
        <>
          <Hero ctx={ctx} />
          {P.monthly && ym === cur && <ForecastCard f={view.forecast} />}
          <TrendCard ctx={ctx} mode={mode} setMode={setMode} table={table} setTable={setTable} />
          <CategoriesCard ctx={ctx} />
          <UnplannedCard ctx={ctx} />
          <MethodsCard ctx={ctx} />
        </>
      )}

      {sheet && (
        <InsightsSheet
          key={JSON.stringify(sheet)}
          ctx={ctx}
          sheet={sheet}
          custom={custom}
          onRange={(r) => {
            setCustom(r)
            setPeriod(r ? 'custom' : 'month')
          }}
          onClose={() => setSheet(null)}
        />
      )}
    </div>
  )
}

/** The headline: one plain finding, then Spent · Unplanned · a third figure. Opens the month summary or the period. */
function Hero({ ctx }: { ctx: Ctx }) {
  const { view, ym, P, short, today, catName, open } = ctx
  const c = view.months[ym]
  const share = P.spent ? Math.round((P.unplanned / P.spent) * 100) : 0
  const overs = c.cats.filter((x) => x.pct > 100)
  let finding: string
  let third: [string, string]
  if (!P.monthly && P.range) {
    const perDay = P.spent / P.days
    const gAvg = averageGuide(view, P.range, today)
    if (!P.spent) finding = `Nothing spent ${short}`
    else if (!gAvg) finding = `${kes(P.spent)} spent ${short}`
    else if (P.days > 1) finding = `${kes(perDay)} a day ${short}, ${perDay > gAvg ? 'above' : 'within'} your daily guide`
    else finding = `${kes(P.spent)} spent ${short}, ${P.spent > gAvg ? 'above' : 'within'} the day’s guide`
    third = [P.days > 1 ? 'Guide a day' : 'Daily guide', gAvg ? kes(gAvg) : '–']
  } else {
    const name = monthLabel(ym).split(' ')[0]
    if (!c.hasPlan) finding = `${monthLabel(ym)} has no budget yet. Set one up in Budget to track limits`
    else if (!c.spent) finding = `No spending logged in ${monthLabel(ym)} yet`
    else if (share >= 25) finding = `${share}% of ${name}’s spending was unplanned`
    else if (overs.length === 1) finding = `${catName(overs[0].catId)} went ${kes(overs[0].spent - overs[0].limit)} past its limit`
    else if (overs.length > 1) finding = `${overs.length} categories went past their limits`
    else finding = 'Every category is within its limit so far'
    third = ['Spendable left', kes(c.spendable)]
  }
  const unplN = P.tx.filter(P.isUnplanned).length
  const shareInHead = P.monthly && c.hasPlan && c.spent > 0 && share >= 25
  return (
    <button
      type="button"
      className="card ihero"
      onClick={() => open(P.monthly ? { kind: 'summary' } : { kind: 'all' })}
      aria-label={`${finding}. ${P.monthly ? 'Open the month summary' : 'Open spending details for this period'}`}
    >
      <span className="ihero-title">{finding}</span>
      <span className="ifig">
        <span>
          <small>Spent</small>
          <b>{kes(P.spent)}</b>
        </span>
        <span>
          <small>{shareInHead ? `${unplN} unplanned` : 'Unplanned'}</small>
          <b className={P.unplanned ? 'warm' : ''}>{shareInHead || !P.unplanned ? kes(P.unplanned) : `${kes(P.unplanned)} · ${share}%`}</b>
        </span>
        <span>
          <small>{third[0]}</small>
          <b className={third[1].startsWith('−') ? 'warm' : ''}>{third[1]}</b>
        </span>
      </span>
      <span className="ihero-more">{P.monthly ? 'Month summary ›' : 'Details ›'}</span>
    </button>
  )
}

function TrendCard({ ctx, mode, setMode, table, setTable }: { ctx: Ctx; mode: TrendMode; setMode: (m: TrendMode) => void; table: boolean; setTable: (v: boolean) => void }) {
  const { t, P, today, yesterday, open, ym } = ctx
  const title = `Spending trend${P.monthly ? '' : ' · this month'}`
  if (!t.dayN) {
    return (
      <Card>
        <h2 className="card-title">{title}</h2>
        <Muted>The trend starts once {monthLabel(ym)} begins.</Muted>
      </Card>
    )
  }
  const end = t.cum[t.dayN], pace = paceBy(t, t.dayN), gap = end - pace
  return (
    <Card className="trend">
      <h2 className="card-title">{title}</h2>
      <div className="trend-bar">
        <div className="seg small" role="group" aria-label="Trend view">
          <button type="button" className={mode === 'cum' ? 'on' : ''} aria-pressed={mode === 'cum'} onClick={() => setMode('cum')}>
            Running total
          </button>
          <button type="button" className={mode === 'daily' ? 'on' : ''} aria-pressed={mode === 'daily'} onClick={() => setMode('daily')}>
            Daily
          </button>
        </div>
        <button type="button" className="link" aria-expanded={table} onClick={() => setTable(!table)}>
          {table ? 'Hide table' : 'Table'}
        </button>
      </div>
      {mode === 'cum' && t.hasPlan ? (
        <>
          <div className="tfig">
            <div>
              <small>Spent</small>
              <b>{kes(end)}</b>
            </div>
            <div>
              <small>Plan pace</small>
              <b>{kes(pace)}</b>
            </div>
            <div className={gap > 0 ? 'tone-amber' : 'tone-ok'}>
              <small>{gap > 0 ? 'Over by' : 'Under by'}</small>
              <b>{kes(Math.abs(gap))}</b>
            </div>
          </div>
          <Muted>
            {gap > 0 ? 'Ease off a little and you’re back on pace.' : 'Nicely paced so far.'} Figures to {shortDate(t.dates[t.dayN])}.
          </Muted>
        </>
      ) : (
        <Muted>{trendSummary(t, mode)}</Muted>
      )}
      <TrendChart t={t} mode={mode} today={today} yesterday={yesterday} onDay={(date) => open({ kind: 'day', date })} />
      <small>
        {mode === 'cum'
          ? 'Line: spent so far. Dashed: where your plan says you should be'
          : 'Columns: spent each day. Dashed: that day’s guide, as shown on Home'}
        {t.hasPlan ? '' : ' (set a budget to see the plan)'}. Tap a day to open it.
      </small>
      {table && (
        <div className="ttable">
          <table>
            <thead>
              <tr>
                <th>Day</th>
                <th>Spent</th>
                <th>Running total</th>
                {t.hasPlan && <th>Plan by then</th>}
              </tr>
            </thead>
            <tbody>
              {Array.from({ length: t.dayN }, (_, i) => t.dayN - i).map((d) => (
                <tr key={d}>
                  <td>{shortDate(t.dates[d])}</td>
                  <td>{kes(t.byDay[d])}</td>
                  <td>{kes(t.cum[d])}</td>
                  {t.hasPlan && <td>{kes(paceBy(t, d))}</td>}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Card>
  )
}

/** One list for categories: limited ones as spent of limit; the rest show what was spent, tagged Unplanned. */
function CategoriesCard({ ctx }: { ctx: Ctx }) {
  const { view, ym, P, catName, catIcon, open, short } = ctx
  const c = view.months[ym]
  const SHOW = 6
  const ids = [...new Set([...Object.keys(P.byCat), ...(P.monthly ? c.cats.map((x) => x.catId) : [])])].sort(
    (a, b) => (P.byCat[b] ?? 0) - (P.byCat[a] ?? 0),
  )
  const topV = Math.max(1, ...ids.map((id) => P.byCat[id] ?? 0))
  const unplOf = (id: string) => {
    const tx = P.tx.find((x) => x.catId === id)
    return tx ? P.isUnplanned(tx) : !c.cats.some((x) => x.catId === id)
  }
  return (
    <Card>
      <div className="section-title">
        <h2>Spending by category</h2>
        {P.monthly ? (
          <span className="key">
            <span><i className="dot ok" />Within</span>
            <span><i className="dot over" />Over</span>
          </span>
        ) : (
          <span className="muted">{kes(P.spent)}</span>
        )}
      </div>
      {ids.length === 0 && <Muted>{P.monthly ? 'No spending or limits yet this month.' : `Nothing spent ${short}.`}</Muted>}
      <ul className="catlist">
        {ids.slice(0, SHOW).map((id) => {
          const v = P.byCat[id] ?? 0
          const lim = c.cats.find((x) => x.catId === id)
          const over = !!lim && lim.pct > 100
          const width = P.monthly ? (lim ? Math.min(100, lim.pct) : null) : (v / topV) * 100
          return (
            <li key={id}>
              <button type="button" className="pv" onClick={() => open({ kind: 'cat', catId: id })} aria-label={`${catName(id)} details`}>
                <span className="pv-head">
                  <span className="pv-name">
                    {catIcon(id)} {catName(id)}
                    {unplOf(id) && <span className="tag">Unplanned</span>}
                    {over && <span className="tag over">Over limit</span>}
                  </span>
                  <span className={over ? 'tone-over' : ''}>
                    {P.monthly && lim ? `${kes(v)} of ${kes(lim.limit)}` : `${kes(v)}${P.spent ? ` · ${Math.round((v / P.spent) * 100)}%` : ''}`}
                  </span>
                </span>
                {width != null && (
                  <span className={`bar ${over ? 'over' : P.monthly ? 'ok' : 'rank'}`}>
                    <span style={{ width: `${width}%` }} />
                  </span>
                )}
              </button>
            </li>
          )
        })}
      </ul>
      {ids.length > 0 && (
        <button type="button" className="link more" onClick={() => open({ kind: 'all' })}>
          {ids.length > SHOW ? `See all ${ids.length} categories ›` : 'All spending details ›'}
        </button>
      )}
    </Card>
  )
}

function UnplannedCard({ ctx }: { ctx: Ctx }) {
  const { P, catName, open, short } = ctx
  const by: Record<string, number> = {}
  for (const t of P.tx.filter(P.isUnplanned)) by[t.catId] = (by[t.catId] ?? 0) + t.amount
  const rows = Object.entries(by).sort((a, b) => b[1] - a[1])
  return (
    <Card>
      <div className="section-title">
        <h2>Unplanned, by category</h2>
        <span className="muted">{kes(P.unplanned)}</span>
      </div>
      {rows.length === 0 ? (
        <Muted>Nothing unplanned {short}.</Muted>
      ) : (
        <>
          <ul className="urows">
            {rows.map(([id, v]) => (
              <li key={id}>
                <button type="button" className="urow" onClick={() => open({ kind: 'cat', catId: id })} aria-label={`${catName(id)} details`}>
                  <span className="n">{catName(id)}</span>
                  <span className="b">
                    <span style={{ width: `${(v / rows[0][1]) * 100}%` }} />
                  </span>
                  <span className="a">{kes(v)}</span>
                </button>
              </li>
            ))}
          </ul>
          <button type="button" className="link more" onClick={() => open({ kind: 'unplanned' })}>
            See unplanned purchases ›
          </button>
        </>
      )}
    </Card>
  )
}

function MethodsCard({ ctx }: { ctx: Ctx }) {
  const { P, open } = ctx
  const totals = METHOD_ORDER.map((m) => [m, P.tx.filter((t) => t.method === m).reduce((s, t) => s + t.amount, 0)] as const)
  return (
    <Card>
      <div className="section-title">
        <h2>By payment method</h2>
        <span className="muted">{kes(P.spent)}</span>
      </div>
      <div className="stack" aria-hidden="true">
        {P.spent > 0 && totals.map(([m, v]) => <span key={m} style={{ width: `${(v / P.spent) * 100}%`, background: METHOD_COLORS[m] }} />)}
      </div>
      <div className="mcols">
        {totals.map(([m, v]) => (
          <div key={m}>
            <span>
              <i className="dot" style={{ background: METHOD_COLORS[m] }} />
              {m}
            </span>
            <b>{kes(v)}</b>
          </div>
        ))}
      </div>
      <button type="button" className="link more" onClick={() => open({ kind: 'methods' })}>
        Payment method details ›
      </button>
    </Card>
  )
}

export type { Scope }
