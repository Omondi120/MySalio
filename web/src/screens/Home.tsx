import type { Forecast, Tone } from '../data/budget'
import { get, str, type Snapshot } from '../data/store'
import { kes, monthLabel, shortDate } from '../app/format'
import { L, catLabel, days } from '../app/lang'
import { useBudget } from '../app/services'
import { Bar, Card, Muted, Row, SectionTitle, useBump } from '../app/ui'

/** Today at a glance: what's safe to spend today, the month so far, payday, and each spending limit. */
export function Home({ snap, today, onPlan }: { snap: Snapshot; today: string; onPlan: () => void }) {
  const v = useBudget(snap, today)
  const c = v.months[v.currentMonth]
  const name = str(get(snap, 'settings', 'name'), 'value')

  const monthOver = c.spendable < 0
  const safe = c.safeToday
  const over = monthOver || safe < 0
  const label = monthOver
    ? L('Over this month’s budget by', 'Umezidi bajeti ya mwezi kwa')
    : safe < 0
      ? L('Over today’s guide by', 'Umezidi mwongozo wa leo kwa')
      : L('Safe to spend today', 'Salama kutumia leo')
  const big = monthOver ? -c.spendable : safe < 0 ? -safe : safe
  const bump = useBump(big)
  const usedToday = c.dailyGuide > 0 ? (c.spentToday / c.dailyGuide) * 100 : c.spentToday > 0 ? 100 : 0

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>{name ? L(`Hi ${name}`, `Habari ${name}`) : 'MySalio'}</h1>
        <Muted>
          {monthLabel(v.currentMonth)} · {L(`${days(c.daysLeft)} left`, `${days(c.daysLeft)} zimebaki`)}
        </Muted>
      </header>

      {!c.hasPlan ? (
        <Card className="hero">
          <p className="hero-label">{L('Start here', 'Anza hapa')}</p>
          <p className="hero-text">
            {L(
              'Add your income and bills, and MySalio works out what’s safe to spend each day.',
              'Weka mapato na bili zako, na MySalio itakokotoa unachoweza kutumia kwa usalama kila siku.',
            )}
          </p>
          <button type="button" className="btn light" onClick={onPlan}>
            {L('Plan this month', 'Panga mwezi huu')}
          </button>
        </Card>
      ) : (
        <Card className={`hero ${over ? 'over' : ''}`}>
          <p className="hero-label">{label}</p>
          <p className="hero-number" aria-live="polite">
            <span className={bump}>{kes(big)}</span>
          </p>
          <Bar pct={usedToday} tone="light" />
          <p className="hero-foot">
            {L(`Spent ${kes(c.spentToday)} today of ${kes(c.dailyGuide)}`, `Umetumia ${kes(c.spentToday)} leo kati ya ${kes(c.dailyGuide)}`)}
          </p>
        </Card>
      )}

      <Card>
        <Row label={L('Left to spend this month', 'Kilichobaki kutumia mwezi huu')} value={kes(c.spendable)} strong />
        <Row label={L('Spent so far', 'Umetumia hadi sasa')} value={kes(c.spent)} />
        {c.unpaidFixed > 0 && <Row label={`${L('Bills still to pay', 'Bili ambazo hazijalipwa')} (${c.unpaidCount})`} value={kes(c.unpaidFixed)} />}
        {c.unplanned > 0 && <Row label={L('Spent outside your limits', 'Matumizi nje ya vikomo')} value={kes(c.unplanned)} />}
      </Card>

      <ForecastCard f={v.forecast} />

      {c.cats.length > 0 && (
        <Card>
          <SectionTitle>{L('Spending limits', 'Vikomo vya matumizi')}</SectionTitle>
          <ul className="limits">
            {c.cats.map((x) => {
              const cat = get(snap, 'categories', x.catId)
              const tone = toneClass(x.tone)
              return (
                <li key={x.lineId}>
                  <div className="limit-head">
                    <span>
                      {str(cat, 'icon')} {catLabel(x.catId, str(cat, 'name'))}
                    </span>
                    <span className={`tone-${tone}`}>
                      {x.left >= 0 ? L(`${kes(x.left)} left`, `${kes(x.left)} imebaki`) : L(`${kes(-x.left)} over`, `${kes(-x.left)} zaidi`)}
                    </span>
                  </div>
                  <Bar pct={x.pct} tone={tone} />
                  <Muted>
                    {L(`${kes(x.spent)} of ${kes(x.limit)}`, `${kes(x.spent)} kati ya ${kes(x.limit)}`)}
                    {x.carried > 0 && L(` (incl. ${kes(x.carried)} carried over)`, ` (pamoja na ${kes(x.carried)} iliyohamishwa)`)}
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
      <SectionTitle>{L('Will I make it to payday?', 'Utafika siku ya mshahara?')}</SectionTitle>
      {f.kind === 'too_early' ? (
        <Muted>
          {L(
            `Ask again in ${days(f.needDays)}: MySalio needs a few days of spending to see your pace.`,
            `Uliza tena baada ya ${days(f.needDays)}: MySalio inahitaji siku chache za matumizi kuona kasi yako.`,
          )}
        </Muted>
      ) : (
        <>
          <p className={`verdict ${f.ok ? 'tone-ok' : 'tone-amber'}`}>{f.ok ? L('On track', 'Uko sawa') : L('Tight', 'Inabana')}</p>
          <Row label={L('Your pace', 'Kasi yako')} value={L(`${kes(f.pace)} a day`, `${kes(f.pace)} kwa siku`)} />
          {f.ok ? (
            <Row label={L(`Left on ${shortDate(f.lastDay)}`, `Itabaki ${shortDate(f.lastDay)}`)} value={kes(f.end)} strong />
          ) : (
            <>
              {f.runOut && <Row label={L('Money runs out', 'Pesa itaisha')} value={shortDate(f.runOut)} strong />}
              <Row label={L(`Short by ${shortDate(f.lastDay)}`, `Upungufu kufikia ${shortDate(f.lastDay)}`)} value={kes(-f.end)} />
              <Muted>
                {L(
                  `Keep to ${kes(f.guide)} a day to last until payday (${shortDate(f.payday)}).`,
                  `Tumia ${kes(f.guide)} kwa siku ili pesa itoshe hadi mshahara (${shortDate(f.payday)}).`,
                )}
              </Muted>
            </>
          )}
        </>
      )}
    </Card>
  )
}
