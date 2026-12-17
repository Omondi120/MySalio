import { useMemo } from 'react'
import { ymAdd } from '../data/budget'
import { get, str, type Snapshot } from '../data/store'
import { year } from '../data/year'
import { kes, monthName } from '../app/format'
import { L, catLabel, count, purchases } from '../app/lang'
import { Card, Muted, SectionTitle, Sheet } from '../app/ui'

/** Your year in review (Premium): totals, each month against its plan, where the money went. Same as Android's YearSheet. */
export function YearSheet({ snap, today, y, onClose }: { snap: Snapshot; today: string; y: string; onClose: () => void }) {
  const d = useMemo(() => year(snap, today, y), [snap, today, y])
  const title = L(`${y} in review`, `Mwaka ${y} kwa muhtasari`)
  if (d.rows.length === 0)
    return (
      <Sheet title={title} onClose={onClose}>
        <Muted>{L(`Nothing logged in ${y}.`, `Hakuna kilichorekodiwa ${y}.`)}</Muted>
      </Sheet>
    )
  const cur = d.rows.at(-1)!.ym
  const over = d.planned.length > 0 && d.leftOver < 0
  const still = d.running ? L(`${monthName(cur)} is still running`, `${monthName(cur)} bado unaendelea`) : null
  const max = Math.max(1, ...d.rows.map((r) => Math.max(r.spent, r.plan)))
  const cats = Object.entries(d.byCat).sort((a, b) => b[1] - a[1]).slice(0, 5)
  const pct = (v: number) => Math.floor((v * 100) / Math.max(1, d.spent))

  const notes: string[] = []
  const spentRows = d.rows.filter((r) => r.spent > 0)
  if (spentRows.length > 1) {
    const hi = spentRows.reduce((a, r) => (r.spent > a.spent ? r : a))
    const lo = spentRows.reduce((a, r) => (r.spent < a.spent ? r : a))
    notes.push(L(`Biggest month: ${monthName(hi.ym)} (${kes(hi.spent)}). Lightest: ${monthName(lo.ym)} (${kes(lo.spent)}).`,
      `Mwezi mkubwa: ${monthName(hi.ym)} (${kes(hi.spent)}). Mdogo: ${monthName(lo.ym)} (${kes(lo.spent)}).`))
  }
  if (d.spent > 0)
    notes.push(purchases(d.txCount) + (d.rows.length > 1 ? L(`, averaging ${kes(Math.floor(d.spent / d.rows.length))} a month.`, `, wastani wa ${kes(Math.floor(d.spent / d.rows.length))} kwa mwezi.`) : '.'))
  if (d.unplanned > 0) notes.push(L(`${kes(d.unplanned)} was unplanned (${pct(d.unplanned)}%).`, `${kes(d.unplanned)} ilikuwa bila mpango (${pct(d.unplanned)}%).`))
  if (d.income > 0 && d.saved > 0) notes.push(L(`You saved ${Math.floor((d.saved * 100) / d.income)}% of your income.`, `Uliweka akiba ${Math.floor((d.saved * 100) / d.income)}% ya mapato yako.`))

  return (
    <Sheet title={title} onClose={onClose}>
      <Card>
        <Muted>{d.partial ? `${y} ${L('so far', 'hadi sasa')} · ${count(d.rows.length, 'month', 'months', 'mwezi', 'miezi')}` : `${y} · ${count(d.rows.length, 'month tracked', 'months tracked', 'mwezi', 'miezi')}`}</Muted>
        <p className={`big-money ${over ? 'neg' : ''}`}>{L(`${kes(d.spent)} spent`, `${kes(d.spent)} imetumika`)}</p>
        <Muted>
          {d.planned.length > 0
            ? (over ? L(`${kes(-d.leftOver)} over budget`, `${kes(-d.leftOver)} zaidi ya bajeti`) : L(`${kes(d.leftOver)} left over`, `${kes(d.leftOver)} ilibaki`)) +
              L(` in finished months · ${d.within} of ${d.planned.length} months within budget`, ` kwenye miezi iliyoisha · miezi ${d.within} kati ya ${d.planned.length} ndani ya bajeti`) +
              (still ? ` · ${still}` : '')
            : still
              ? L(`${still}, so there's no verdict yet. Each month is judged once it ends.`, `${still}, kwa hiyo bado hakuna uamuzi. Kila mwezi unapimwa ukiisha.`)
              : L('No budgets set, so there’s no plan to compare with.', 'Hakuna bajeti, kwa hiyo hakuna mpango wa kulinganisha.')}
        </Muted>
      </Card>
      <div className="year-tiles">
        {([[L('Income', 'Mapato'), d.income], [L('Saved', 'Akiba'), d.saved], [L('Bills', 'Bili'), d.bills]] as const).map(([k, v]) => (
          <div key={k}>
            <small>{k}</small>
            <b>{kes(v)}</b>
          </div>
        ))}
      </div>

      {/* A one-bar chart looks unfinished: it appears once there are two months to compare */}
      <SectionTitle>{L('Each month', 'Kila mwezi')}</SectionTitle>
      {d.rows.length < 2 ? (
        <Muted>{L(`Your month-by-month chart starts once you have two months, in ${monthName(ymAdd(d.rows[0].ym, 1))}.`, `Chati ya kila mwezi inaanza ukiwa na miezi miwili, ${monthName(ymAdd(d.rows[0].ym, 1))}.`)}</Muted>
      ) : (
        <Card>
          <Muted>{L('The line marks each month’s plan', 'Mstari ni mpango wa kila mwezi')}</Muted>
          <ul className="year-bars">
            {d.rows.map((r) => {
              const isOver = r.plan > 0 && r.spent > r.plan
              return (
                <li key={r.ym}>
                  <span className="ym">{monthName(r.ym).slice(0, 3)}</span>
                  <span className="track" aria-hidden="true">
                    <span className={`fill ${isOver ? 'over' : ''}`} style={{ width: `${(r.spent / max) * 100}%` }} />
                    {r.plan > 0 && <span className="mark" style={{ left: `${(r.plan / max) * 100}%` }} />}
                  </span>
                  <span className={`amt ${isOver ? 'neg' : ''}`}>{r.spent > 0 ? kes(r.spent) : '–'}</span>
                </li>
              )
            })}
          </ul>
        </Card>
      )}

      {cats.length > 0 && (
        <>
          <SectionTitle>{L('Where it went', 'Ilikoenda')}</SectionTitle>
          <Card>
            {cats.map(([id, v]) => {
              const cat = get(snap, 'categories', id)
              return (
                <div key={id} className="year-cat">
                  <span>
                    {str(cat, 'icon') ?? ''} {catLabel(id, str(cat, 'name'))}
                    <small>
                      {L(`${pct(v)}% of the year`, `${pct(v)}% ya mwaka`)}
                      {d.rows.length > 1 ? L(` · ${kes(Math.floor(v / d.rows.length))} a month`, ` · ${kes(Math.floor(v / d.rows.length))} kwa mwezi`) : ''}
                    </small>
                  </span>
                  <b>{kes(v)}</b>
                </div>
              )
            })}
          </Card>
        </>
      )}
      {notes.length > 0 && <Muted>{notes.join(' ')}</Muted>}
    </Sheet>
  )
}
