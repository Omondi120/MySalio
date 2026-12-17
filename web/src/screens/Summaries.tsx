import { useMemo, useState } from 'react'
import { budgetMonthOf } from '../data/budget'
import { setting, type Snapshot } from '../data/store'
import { lastWeek, week, weekToShow } from '../data/week'
import { yearsOf } from '../data/year'
import { kes, monthName, shortDate } from '../app/format'
import { L } from '../app/lang'
import { seeWeek, usePlan, weekSeen } from '../app/premium'
import { Card, SectionTitle } from '../app/ui'

export interface SummaryActions {
  onWeek: (mon: string) => void
  onMonth: () => void
  onYear: (y: string) => void
}

/**
 * Last week, this month and the year, always one tap away (Home and Account). The Monday-to-Wednesday card is only a
 * reminder; these rows are the way in. [years]: how many years to list (Home 1, Account 3).
 */
export function Summaries({ snap, today, years = 1, onWeek, onMonth, onYear }: SummaryActions & { snap: Snapshot; today: string; years?: number }) {
  const { premium } = usePlan()
  const mon = lastWeek(today)
  const w = useMemo(() => week(snap, today, mon), [snap, today, mon])
  const ys = yearsOf(snap).slice(0, years)
  if (ys.length === 0) return null
  const sd = setting(snap, 'start_day')
  const ym = budgetMonthOf(today, typeof sd === 'number' ? sd : 1)
  const star = premium ? '' : ' · Premium'
  return (
    <>
      <SectionTitle>{L('Summaries', 'Muhtasari')}</SectionTitle>
      <Card>
        <button type="button" className="plan-row" onClick={() => onWeek(mon)}>
          <span className="coach-mark" aria-hidden="true">7</span>
          <span>
            <strong>{L('Last week', 'Wiki iliyopita')}</strong>
            <small>{`${shortDate(mon)} – ${shortDate(w.end)} · ` + L(`${kes(w.spent)} spent`, `${kes(w.spent)} imetumika`)}</small>
          </span>
          <span aria-hidden="true">›</span>
        </button>
        <button type="button" className="plan-row" onClick={onMonth}>
          <span className="coach-mark" aria-hidden="true">◔</span>
          <span>
            <strong>{L('This month', 'Mwezi huu')}</strong>
            <small>{L(`${monthName(ym)} so far: what stood out`, `${monthName(ym)} hadi sasa: kilichojitokeza`) + star}</small>
          </span>
          <span aria-hidden="true">›</span>
        </button>
        {ys.map((y) => (
          <button key={y} type="button" className="plan-row" onClick={() => onYear(y)}>
            <span className="coach-mark" aria-hidden="true">★</span>
            <span>
              <strong>{L(`Your ${y} in review`, `Mwaka wako wa ${y}`)}</strong>
              <small>{L('Every month side by side, with totals', 'Kila mwezi bega kwa bega, pamoja na jumla') + star}</small>
            </span>
            <span aria-hidden="true">›</span>
          </button>
        ))}
      </Card>
    </>
  )
}

/** Monday to Wednesday on Home: last week in a line, View and ×, once. */
export function WeekCard({ snap, today, onWeek, onDismissed }: { snap: Snapshot; today: string; onWeek: (mon: string) => void; onDismissed: (msg: string) => void }) {
  const [seen, setSeen] = useState(weekSeen)
  const mon = weekToShow(snap, today, seen)
  const w = useMemo(() => (mon ? week(snap, today, mon) : null), [snap, today, mon])
  if (!mon || !w) return null
  const see = () => { seeWeek(mon); setSeen(mon) }
  const line = w.plan > 0
    ? L(`${kes(w.spent)} spent · ${kes(Math.abs(w.spent - w.plan))} ${w.over ? 'over' : 'under'} your weekly plan`,
        `${kes(w.spent)} imetumika · ${kes(Math.abs(w.spent - w.plan))} ${w.over ? 'zaidi ya' : 'chini ya'} mpango wa wiki`)
    : L(`${kes(w.spent)} spent`, `${kes(w.spent)} imetumika`)
  return (
    <div className="card trial-card">
      <button type="button" className="trial-open" onClick={() => { see(); onWeek(mon) }}>
        <span className="coach-mark" aria-hidden="true">7</span>
        <span>
          <strong>{L('Your week in review', 'Wiki yako kwa muhtasari')}</strong>
          <small>{`${shortDate(mon)} – ${shortDate(w.end)} · ${line}`}</small>
        </span>
      </button>
      <button type="button" className="icon" aria-label={L('Hide', 'Ficha')}
        onClick={() => { see(); onDismissed(L('Last week is always under Summaries', 'Wiki iliyopita iko kwenye Muhtasari kila wakati')) }}>
        ✕
      </button>
    </div>
  )
}
