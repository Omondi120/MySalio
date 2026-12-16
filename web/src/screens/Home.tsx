import type { Forecast, Tone } from '../data/budget'
import { get, str, type Snapshot } from '../data/store'
import { kes, monthLabel, plural, shortDate } from '../app/format'
import { useBudget } from '../app/services'
import { Bar, Card, Muted, Row, SectionTitle } from '../app/ui'

/** Today at a glance: what's safe to spend today, the month so far, payday, and each spending limit. */
export function Home({ snap, today, onPlan }: { snap: Snapshot; today: string; onPlan: () => void }) {
  const v = useBudget(snap, today)
  const c = v.months[v.currentMonth]
  const name = str(get(snap, 'settings', 'name'), 'value')

  const monthOver = c.spendable < 0
  const safe = c.safeToday
  const over = monthOver || safe < 0
  const label = monthOver ? 'Over this month’s budget by' : safe < 0 ? 'Over today’s guide by' : 'Safe to spend today'
  const big = monthOver ? -c.spendable : safe < 0 ? -safe : safe
  const usedToday = c.dailyGuide > 0 ? (c.spentToday / c.dailyGuide) * 100 : c.spentToday > 0 ? 100 : 0

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>{name ? `Hi ${name}` : 'MySalio'}</h1>
        <Muted>
          {monthLabel(v.currentMonth)} · {plural(c.daysLeft, 'day')} left
        </Muted>
      </header>

      {!c.hasPlan ? (
        <Card className="hero">
          <p className="hero-label">Start here</p>
          <p className="hero-text">Add your income and bills, and MySalio works out what’s safe to spend each day.</p>
          <button type="button" className="btn light" onClick={onPlan}>
            Plan this month
          </button>
        </Card>
      ) : (
        <Card className={`hero ${over ? 'over' : ''}`}>
          <p className="hero-label">{label}</p>
          <p className="hero-number" aria-live="polite">
            {kes(big)}
          </p>
          <Bar pct={usedToday} tone="light" />
          <p className="hero-foot">
            Spent {kes(c.spentToday)} today of {kes(c.dailyGuide)}
          </p>
        </Card>
      )}

      <Card>
        <Row label="Left to spend this month" value={kes(c.spendable)} strong />
        <Row label="Spent so far" value={kes(c.spent)} />
        {c.unpaidFixed > 0 && <Row label={`Bills still to pay (${c.unpaidCount})`} value={kes(c.unpaidFixed)} />}
        {c.unplanned > 0 && <Row label="Spent outside your limits" value={kes(c.unplanned)} />}
      </Card>

      <ForecastCard f={v.forecast} />

      {c.cats.length > 0 && (
        <Card>
          <SectionTitle>Spending limits</SectionTitle>
          <ul className="limits">
            {c.cats.map((x) => {
              const cat = get(snap, 'categories', x.catId)
              const tone = toneClass(x.tone)
              return (
                <li key={x.lineId}>
                  <div className="limit-head">
                    <span>
                      {str(cat, 'icon')} {str(cat, 'name') ?? x.catId}
                    </span>
                    <span className={`tone-${tone}`}>{x.left >= 0 ? `${kes(x.left)} left` : `${kes(-x.left)} over`}</span>
                  </div>
                  <Bar pct={x.pct} tone={tone} />
                  <Muted>
                    {kes(x.spent)} of {kes(x.limit)}
                    {x.carried > 0 && ` (incl. ${kes(x.carried)} carried over)`}
                  </Muted>
                </li>
              )
            })}
          </ul>
        </Card>
      )}
    </div>
  )
}

const toneClass = (t: Tone): 'ok' | 'amber' | 'over' => (t === 'OK' ? 'ok' : t === 'AMBER' ? 'amber' : 'over')

export function ForecastCard({ f }: { f: Forecast | null }) {
  if (!f) return null
  return (
    <Card>
      <SectionTitle>Will I make it to payday?</SectionTitle>
      {f.kind === 'too_early' ? (
        <Muted>
          Ask again in {plural(f.needDays, 'day')}: MySalio needs a few days of spending to see your pace.
        </Muted>
      ) : (
        <>
          <p className={`verdict ${f.ok ? 'tone-ok' : 'tone-amber'}`}>{f.ok ? 'On track' : 'Tight'}</p>
          <Row label="Your pace" value={`${kes(f.pace)} a day`} />
          {f.ok ? (
            <Row label={`Left on ${shortDate(f.lastDay)}`} value={kes(f.end)} strong />
          ) : (
            <>
              {f.runOut && <Row label="Money runs out" value={shortDate(f.runOut)} strong />}
              <Row label={`Short by ${shortDate(f.lastDay)}`} value={kes(-f.end)} />
              <Muted>
                Keep to {kes(f.guide)} a day to last until payday ({shortDate(f.payday)}).
              </Muted>
            </>
          )}
        </>
      )}
    </Card>
  )
}
