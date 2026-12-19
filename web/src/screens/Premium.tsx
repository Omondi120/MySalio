import { useState } from 'react'
import { localToday } from '../data/budget'
import { MONTHLY, YEARLY, yearlyPerMonth, yearlySaving, type Tier } from '../data/plan'
import { kes, shortDate } from '../app/format'
import { L, days } from '../app/lang'
import { perkText, seeTrialEnd, setPreview, snoozeTrial, usePlan, type Perk } from '../app/premium'
import { Card, Muted, SectionTitle, Sheet } from '../app/ui'

const msDate = (ms: number) => shortDate(localToday(new Date(ms)))

/** The plan's status line: Premium until, trial days left, or Free. */
function status(p: ReturnType<typeof usePlan>): string {
  if (p.tier === 'PAID')
    return L(`You're on Premium${p.until ? ` until ${msDate(p.until)}` : ''}. Thank you for supporting MySalio.`,
      `Uko kwenye Premium${p.until ? ` hadi ${msDate(p.until)}` : ''}. Asante kwa kuunga mkono MySalio.`)
  if (p.tier === 'TRIAL')
    return L(`Free trial: ${days(p.daysLeft)} left. Everything is unlocked until ${msDate(p.trialEnds)}.`,
      `Jaribio la bure: siku ${p.daysLeft} zimebaki. Kila kitu kiko wazi hadi ${msDate(p.trialEnds)}.`)
  return L('Your free trial has ended. Safe to spend, logging and your budget stay free, always.',
    'Jaribio lako la bure limeisha. Salama kutumia, kurekodi na bajeti yako vinabaki bure, daima.')
}

const Crown = () => (
  <svg className="crown" viewBox="0 0 56 56" aria-hidden="true">
    <circle cx="28" cy="28" r="28" fill="#d9a441" opacity="0.18" />
    <path d="M14 37 12.3 20.2l9 7.8L28 16.8l6.7 11.2 9-7.8L42 37z" fill="#d9a441" />
    <rect x="14" y="38.6" width="28" height="3.4" fill="#d9a441" />
  </svg>
)

/** MySalio Premium: what it adds, the two plans, and the button. Payments aren't switched on yet, so nothing is charged. */
export function PremiumSheet({ perk, onClose, onMessage }: { perk: Perk; onClose: () => void; onMessage: (m: string) => void }) {
  const p = usePlan()
  const [yearly, setYearly] = useState(true)
  const { title, text } = perkText(perk)
  const free = L('Always free: Safe to spend, logging purchases, Records, Budget and bills, reminders, account sync and downloading your data.',
    'Bure daima: Salama kutumia, kurekodi manunuzi, Rekodi, Bajeti na bili, vikumbusho, usawazishaji wa akaunti na kupakua data yako.')
  const perks: [string, string, string][] = [
    ['✦', L('Money Coach', 'Kocha wa Pesa'), L('Ideas from how you spend', 'Mawazo kutokana na matumizi yako')],
    ['📊', L('Insights', 'Uchambuzi'), L('Trends and where it goes', 'Mwenendo na inakoenda')],
    ['◷', L('Payday forecast', 'Utabiri wa mshahara'), L('Will the money last?', 'Pesa itatosha?')],
    ['◎', L('Savings goals', 'Malengo ya akiba'), L('See how close you are', 'Ona umekaribia kiasi gani')],
    ['★', L('Year in review', 'Mwaka kwa muhtasari'), L('Every month side by side', 'Kila mwezi bega kwa bega')],
    ['🗂️', L('Every month', 'Kila mwezi'), L('Look back as far as you like', 'Angalia nyuma kadiri upendavyo')],
  ]
  const amt = kes(yearly ? YEARLY : MONTHLY)
  const per = yearly ? L('a year', 'kwa mwaka') : L('a month', 'kwa mwezi')
  const end = msDate(p.trialEnds)
  return (
    <Sheet title="MySalio Premium" onClose={onClose}>
      <Card className="premium-head">
        <Crown />
        <h3>{title}</h3>
        <Muted>{text}</Muted>
        <p className={`plan-status ${p.tier === 'FREE' ? 'free' : ''}`}>{status(p)}</p>
      </Card>
      <div className="perk-grid">
        {perks.map(([ico, t, s]) => (
          <div key={t} className="perk">
            <span className="badge green" aria-hidden="true">{ico}</span>
            <strong>{t}</strong>
            <small>{s}</small>
          </div>
        ))}
      </div>
      {p.tier === 'PAID' ? (
        <Muted>{free}</Muted>
      ) : (
        <>
          <div role="radiogroup" aria-label={L('Plans', 'Mipango')} className="plan-options">
            <PlanOption on={yearly} onPick={() => setYearly(true)} name={L('Yearly', 'Kila mwaka')}
              note={L(`KES ${yearlyPerMonth} a month · save ${yearlySaving}%`, `KES ${yearlyPerMonth} kwa mwezi · okoa ${yearlySaving}%`)}
              price={kes(YEARLY)} per={L('a year', 'kwa mwaka')} tag={L('Best value', 'Bei bora')} />
            <PlanOption on={!yearly} onPick={() => setYearly(false)} name={L('Monthly', 'Kila mwezi')}
              note={L('Pay month by month', 'Lipa mwezi kwa mwezi')} price={kes(MONTHLY)} per={L('a month', 'kwa mwezi')} />
          </div>
          <Muted>{free}</Muted>
          {/* During the trial the button says when the first payment would be, so it never reads as "pay now" */}
          <button
            type="button"
            className="btn premium-btn"
            onClick={() =>
              onMessage(p.tier === 'TRIAL'
                ? L('Payments open when MySalio launches. Your trial keeps everything unlocked until then.', 'Malipo yatafunguliwa MySalio ikizinduliwa. Jaribio lako linaacha kila kitu wazi hadi hapo.')
                : L('Payments open when MySalio launches.', 'Malipo yatafunguliwa MySalio ikizinduliwa.'))
            }
          >
            <span>{p.tier === 'TRIAL' ? L(`Keep Premium after ${end}`, `Endelea na Premium baada ya ${end}`) : L('M-Pesa · opens at launch', 'M-Pesa · itafunguliwa uzinduzi')}</span>
            <small>{p.tier === 'TRIAL' ? L(`${amt} ${per} from ${end} · cancel anytime`, `${amt} ${per} kuanzia ${end} · sitisha wakati wowote`) : L(`${amt} ${per} · cancel anytime`, `${amt} ${per} · sitisha wakati wowote`)}</small>
          </button>
          <Muted>{p.tier === 'TRIAL' ? L('Nothing is charged during your trial.', 'Hakuna malipo wakati wa jaribio.') : L('Nothing is charged until payments open.', 'Hakuna malipo hadi malipo yafunguliwe.')}</Muted>
        </>
      )}
    </Sheet>
  )
}

function PlanOption({ on, onPick, name, note, price, per, tag }: { on: boolean; onPick: () => void; name: string; note: string; price: string; per: string; tag?: string }) {
  return (
    <button type="button" role="radio" aria-checked={on} className={`plan-option ${on ? 'on' : ''}`} onClick={onPick}>
      <span className="plan-dot" aria-hidden="true" />
      <span className="plan-name">
        <strong>
          {name} {tag && <span className="tag good">{tag}</span>}
        </strong>
        <small>{note}</small>
      </span>
      <span className="plan-price">
        <strong>{price}</strong>
        <small>{per}</small>
      </span>
    </button>
  )
}

/** In place of a Premium screen on Free: what it adds and the way to the plans. */
export function Locked({ perk, onPlans }: { perk: Perk; onPlans: () => void }) {
  const { title, text } = perkText(perk)
  return (
    <div className="screen">
      <Card className="premium-head">
        <Crown />
        <h3>{title}</h3>
        <Muted>{text}</Muted>
        <button type="button" className="btn" onClick={onPlans}>
          {L('See Premium plans', 'Angalia mipango ya Premium')}
        </button>
        <Muted>{L(`From KES ${yearlyPerMonth} a month on the yearly plan`, `Kuanzia KES ${yearlyPerMonth} kwa mwezi kwa mpango wa mwaka`)}</Muted>
      </Card>
    </div>
  )
}

/** Home: a quiet card in the trial's last 7 days (× hides it for 2 days), and once when it ends. */
export function TrialCard({ onPlans }: { onPlans: () => void }) {
  const p = usePlan()
  const now = Date.now()
  let title: string, sub: string, dismiss: () => void
  if (p.tier === 'TRIAL' && p.daysLeft <= 7 && p.snooze < now) {
    title = p.daysLeft <= 1 ? L('Last day of your free trial', 'Siku ya mwisho ya jaribio lako la bure') : L(`${p.daysLeft} days left in your free trial`, `Siku ${p.daysLeft} zimebaki kwenye jaribio lako la bure`)
    sub = L(`Premium unlocked until ${msDate(p.trialEnds)}`, `Premium iko wazi hadi ${msDate(p.trialEnds)}`)
    dismiss = () => snoozeTrial(now + 2 * 86_400_000)
  } else if (p.tier === 'FREE' && !p.endSeen && p.preview == null) {
    title = L('Your free trial has ended', 'Jaribio lako la bure limeisha')
    sub = L('Your budget stays free', 'Bajeti yako inabaki bure')
    dismiss = seeTrialEnd
  } else return null
  return (
    <div className="card trial-card">
      <button type="button" className="trial-open" onClick={onPlans}>
        <span className="coach-mark" aria-hidden="true">★</span>
        <span>
          <strong>{title}</strong>
          <small>{sub}</small>
        </span>
      </button>
      <button type="button" className="icon" aria-label={L('Hide', 'Ficha')} onClick={dismiss}>
        ✕
      </button>
    </div>
  )
}

/** Account: your plan, and (development builds only) a preview of the app as Trial, Free or Paid. */
export function PlanCard({ onPlans }: { onPlans: () => void }) {
  const p = usePlan()
  const name = p.tier === 'PAID' ? 'MySalio Premium' : p.tier === 'TRIAL' ? L('Premium free trial', 'Jaribio la bure la Premium') : L('MySalio Free', 'MySalio Bure')
  const sub = p.tier === 'PAID' ? L('Thank you for supporting MySalio', 'Asante kwa kuunga mkono MySalio')
    : p.tier === 'TRIAL' ? L(`${days(p.daysLeft)} left · until ${msDate(p.trialEnds)}`, `Siku ${p.daysLeft} zimebaki · hadi ${msDate(p.trialEnds)}`)
      : L('Upgrade for Money Coach, Insights, the forecast, goals and your year', 'Pandisha upate Kocha wa Pesa, Uchambuzi, utabiri, malengo na mwaka wako')
  const opts: (Tier | null)[] = [null, 'TRIAL', 'FREE', 'PAID']
  return (
    <Card>
      <SectionTitle>{L('Your plan', 'Mpango wako')}</SectionTitle>
      <button type="button" className="plan-row" onClick={onPlans}>
        <span className="coach-mark" aria-hidden="true">★</span>
        <span>
          <strong>{name}</strong>
          <small>{sub}</small>
        </span>
        <span aria-hidden="true">›</span>
      </button>
      {import.meta.env.DEV && (
        <div className="field">
          <span id="preview-label">{L('Preview before launch (test builds only)', 'Jaribu kabla ya uzinduzi (matoleo ya majaribio tu)')}</span>
          <div className="seg small" role="group" aria-labelledby="preview-label">
            {[L('Real', 'Halisi'), L('Trial', 'Jaribio'), L('Free', 'Bure'), L('Paid', 'Malipo')].map((label, i) => (
              <button key={label} type="button" className={p.preview === opts[i] ? 'on' : ''} aria-pressed={p.preview === opts[i]} onClick={() => setPreview(opts[i])}>
                {label}
              </button>
            ))}
          </div>
        </div>
      )}
    </Card>
  )
}
