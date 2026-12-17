import { tomorrowGuide, type Forecast, type Tone } from '../data/budget'
import { get, isEmptyBudget, str, type Snapshot } from '../data/store'
import { sample } from '../data/sample'
import { billsDue, homeLine } from '../data/homeLine'
import { CoachCard } from './Coach'
import { TrialCard } from './Premium'
import { GoalRow, goalsOf } from './Goals'
import { Summaries, WeekCard } from './Summaries'
import { usePlan, seeYear, yearSeen, type Perk } from '../app/premium'
import { year, yearToShow } from '../data/year'
import { greeting, kes, monthLabel, shortDate } from '../app/format'
import { useEffect, useState } from 'react'
import { L, catLabel, days } from '../app/lang'
import { store, useBudget } from '../app/services'
import { Bar, Card, Muted, Row, SectionTitle, useBump } from '../app/ui'

/** Today at a glance: what's safe to spend today, the month so far, payday, and each spending limit. */
export function Home({ snap, today, onPlan, onSetup, onCoach, onPremium, onGoals, onYear, onWeek, onMonth, onMessage }: {
  snap: Snapshot; today: string; onPlan: () => void; onSetup: () => void; onCoach: () => void; onPremium: (p: Perk) => void
  onGoals: (id?: string | null) => void; onYear: (y: string) => void; onWeek: (mon: string) => void; onMonth: () => void
  onMessage: (m: string) => void
}) {
  const { premium } = usePlan()
  const [lastYear, setLastYear] = useState(() => yearToShow(snap, today, yearSeen()))
  const v = useBudget(snap, today)
  const goals = goalsOf(snap).filter((g) => v.goals[g.id])
  const c = v.months[v.currentMonth]
  const name = str(get(snap, 'settings', 'name'), 'value')
  // The greeting follows the clock: checked each minute, so an open tab moves from morning to afternoon
  const [hour, setHour] = useState(() => new Date().getHours())
  useEffect(() => {
    const id = setInterval(() => setHour(new Date().getHours()), 60_000)
    return () => clearInterval(id)
  }, [])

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
  // Once over, the box also says the way back, so Home points forward and never only scolds
  const ahead = monthOver
    ? L(
        `Payday is in ${days(c.daysLeft)}. Holding off on extras until then gets you back on track.`,
        `Mshahara ni baada ya ${days(c.daysLeft)}. Ukiepuka matumizi ya ziada hadi hapo utarudi kwenye mstari.`,
      )
    : safe < 0
      ? c.daysLeft > 1
        ? L(
            `Spend nothing more today and tomorrow you'll have ${kes(tomorrowGuide(c.spendable, c.daysLeft))} to spend.`,
            `Usitumie zaidi leo na kesho utakuwa na ${kes(tomorrowGuide(c.spendable, c.daysLeft))} ya kutumia.`,
          )
        : L('Payday is tomorrow: a fresh start.', 'Mshahara ni kesho: mwanzo mpya.')
      : null

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>{greeting(hour, name)}</h1>
        <p className="home-line">
          {homeLine({
            hour, today, hasPlan: c.hasPlan, firstDay: c.start === today, daysLeft: c.daysLeft, spentToday: c.spentToday,
            safeToday: c.safeToday, spendable: c.spendable, billsToday: billsDue(snap, v.currentMonth, today),
          })}
        </p>
        <Muted>
          {monthLabel(v.currentMonth)} · {L(`${days(c.daysLeft)} left`, `${days(c.daysLeft)} zimebaki`)}
        </Muted>
      </header>

      {!c.hasPlan ? (
        <Card className="hero">
          <p className="hero-label">{L('Start here', 'Anza hapa')}</p>
          <p className="hero-text">
            {L(
              'Three quick questions (payday, income, big bills) and MySalio works out what’s safe to spend each day.',
              'Maswali matatu mafupi (mshahara, mapato, bili kubwa) na MySalio itakokotoa unachoweza kutumia kwa usalama kila siku.',
            )}
          </p>
          <button type="button" className="btn light" onClick={onSetup}>
            {L('Set up in a minute', 'Panga kwa dakika moja')}
          </button>
          <button type="button" className="link hero-link" onClick={onPlan}>
            {L('Or plan it yourself in Budget', 'Au panga mwenyewe kwenye Bajeti')}
          </button>
        </Card>
      ) : null}
      {/* A new, empty browser can look around with made-up data first; never offered once signed in */}
      {!c.hasPlan && snap.meta.token == null && isEmptyBudget(snap) && (
        <Card>
          <h2 className="card-title">{L('Just looking?', 'Unaangalia tu?')}</h2>
          <Muted>
            {L(
              'See MySalio with sample data before you set up your own: a made-up 2026 up to today, with monthly budgets and spending. Erase it any time from Account.',
              'Ona MySalio na data ya mfano kabla ya kupanga yako: mwaka 2026 wa kubuni hadi leo, na bajeti za kila mwezi na matumizi. Ifute wakati wowote kutoka Akaunti.',
            )}
          </Muted>
          <button type="button" className="btn ghost" onClick={() => store.loadSample(sample(today, Date.now(), snap))}>
            {L('Try it with test data', 'Jaribu na data ya mfano')}
          </button>
        </Card>
      )}
      {!c.hasPlan ? null : (
        <Card className={`hero ${over ? 'over' : ''}`}>
          <div aria-live="polite" aria-atomic="true">
            <p className="hero-label">{label}</p>
            <p className="hero-number">
              <span className={bump}>{kes(big)}</span>
            </p>
          </div>
          <Bar pct={usedToday} tone="light" label={L("Today's guide used", 'Mwongozo wa leo uliotumika')} />
          {!monthOver && <p className="hero-foot">
            {L(`Spent ${kes(c.spentToday)} today of ${kes(c.dailyGuide)}`, `Umetumia ${kes(c.spentToday)} leo kati ya ${kes(c.dailyGuide)}`)}
          </p>}
          {ahead && <p className="hero-ahead">{ahead}</p>}
        </Card>
      )}

      {/* The month in one line (spent and unplanned totals are on Records and Insights) */}
      <Card>
        <Row
          label={c.spendable >= 0 ? L(`Left for ${days(c.daysLeft)}`, `Kilichobaki kwa ${days(c.daysLeft)}`) : L('Over this month by', 'Umezidi mwezi huu kwa')}
          value={kes(Math.abs(c.spendable))}
          strong
        />
        {c.unpaidFixed > 0 && <Row label={`${L('Bills still to pay', 'Bili ambazo hazijalipwa')} (${c.unpaidCount})`} value={kes(c.unpaidFixed)} />}
      </Card>

      {/* January: last year's review, once */}
      {lastYear && (
        <YearCard snap={snap} today={today} y={lastYear}
          onView={() => { seeYear(lastYear); setLastYear(null); onYear(lastYear) }}
          onDismiss={() => { seeYear(lastYear); setLastYear(null) }} />
      )}
      {/* Monday to Wednesday: last week, once (it's always under Summaries too) */}
      <WeekCard snap={snap} today={today} onWeek={onWeek} onDismissed={onMessage} />
      <TrialCard onPlans={() => onPremium('PLAN')} />

      {/* The payday forecast is Premium; on Free, one row says what it is */}
      {premium ? (
        <ForecastCard f={v.forecast} brief />
      ) : (
        <button type="button" className="card coach-card" onClick={() => onPremium('FORECAST')}>
          <span className="coach-mark" aria-hidden="true">★</span>
          <span className="coach-card-text">
            <span className="card-title">{L('Will I make it to payday?', 'Utafika siku ya mshahara?')}</span>
            <small>{L('Premium · a forecast from your own spending pace', 'Premium · utabiri kutokana na kasi yako ya matumizi')}</small>
          </span>
          <span aria-hidden="true">›</span>
        </button>
      )}

      {/* Premium: recommendations from how this person spends */}
      <CoachCard snap={snap} today={today} onOpen={premium ? onCoach : () => onPremium('COACH')} />

      {/* Savings goals, compact; a quiet pointer while there are none (not on Free: a suggestion that turns out to be a paywall feels like a trick) */}
      {goals.length > 0 ? (
        <>
          <SectionTitle action={String(goals.length)} onAction={() => onGoals()}>
            {L('Savings goals', 'Malengo ya akiba')}
          </SectionTitle>
          <Card>
            {goals.slice(0, 3).map((g) => <GoalRow key={g.id} g={g} p={v.goals[g.id]} onClick={() => onGoals(g.id)} />)}
          </Card>
        </>
      ) : premium && (
        <button type="button" className="card coach-card" onClick={() => onGoals(null)}>
          <span className="coach-mark goal" aria-hidden="true">◎</span>
          <span className="coach-card-text">
            <span className="card-title">{L('Saving for something?', 'Unaweka akiba kwa kitu?')}</span>
            <small>{L('Set a goal and see how close you are', 'Weka lengo uone umekaribia kiasi gani')}</small>
          </span>
          <span aria-hidden="true">›</span>
        </button>
      )}

      <Summaries snap={snap} today={today} onWeek={onWeek} onMonth={onMonth} onYear={onYear} />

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
                  <Bar pct={x.pct} tone={tone} label={L(`${catLabel(x.catId, str(cat, 'name'))} limit`, `Kikomo cha ${catLabel(x.catId, str(cat, 'name'))}`)} />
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

/** [brief] (Home): the verdict and what to do. Insights shows the full workings. */
export function ForecastCard({ f, brief = false }: { f: Forecast | null; brief?: boolean }) {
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
          {!brief && <Row label={L('Your pace', 'Kasi yako')} value={L(`${kes(f.pace)} a day`, `${kes(f.pace)} kwa siku`)} />}
          {f.ok ? (
            <Row label={L(`Left on ${shortDate(f.lastDay)}`, `Itabaki ${shortDate(f.lastDay)}`)} value={kes(f.end)} strong />
          ) : (
            <>
              {f.runOut && (
                <Row label={brief ? L('At your pace, money runs out', 'Kwa kasi yako, pesa itaisha') : L('Money runs out', 'Pesa itaisha')} value={shortDate(f.runOut)} strong />
              )}
              {!brief && <Row label={L(`Short by ${shortDate(f.lastDay)}`, `Upungufu kufikia ${shortDate(f.lastDay)}`)} value={kes(-f.end)} />}
              {/* On Home the big box above already gives the day's amount */}
              {!brief && <Muted>
                {L(
                  `Keep to ${kes(f.guide)} a day to last until payday (${shortDate(f.payday)}).`,
                  `Tumia ${kes(f.guide)} kwa siku ili pesa itoshe hadi mshahara (${shortDate(f.payday)}).`,
                )}
              </Muted>}
            </>
          )}
        </>
      )}
    </Card>
  )
}

/** January's card: last year in a line, View and ×. */
function YearCard({ snap, today, y, onView, onDismiss }: { snap: Snapshot; today: string; y: string; onView: () => void; onDismiss: () => void }) {
  const d = year(snap, today, y)
  return (
    <div className="card trial-card">
      <button type="button" className="trial-open" onClick={onView}>
        <span className="coach-mark" aria-hidden="true">★</span>
        <span>
          <strong>{L(`Your ${y} in review`, `Mwaka wako wa ${y}`)}</strong>
          <small>{L(`${kes(d.spent)} spent`, `${kes(d.spent)} imetumika`) + (d.saved > 0 ? L(` · ${kes(d.saved)} saved`, ` · ${kes(d.saved)} akiba`) : '')}</small>
        </span>
      </button>
      <button type="button" className="icon" aria-label={L('Hide', 'Ficha')} onClick={onDismiss}>
        ✕
      </button>
    </div>
  )
}