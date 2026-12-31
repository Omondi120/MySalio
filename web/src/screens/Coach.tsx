import { useMemo } from 'react'
import { coach, type CoachGo, type CoachResult, type Tip } from '../data/coach'
import { get, str, type Snapshot } from '../data/store'
import { kes, shortDate } from '../app/format'
import { L, catLabel } from '../app/lang'
import { Card, Muted, Sheet } from '../app/ui'
import { usePlan } from '../app/premium'

/** Money Coach's recommendations for [snap] as of [today], with this app's names and money format. */
export function useCoach(snap: Snapshot, today: string): CoachResult {
  return useMemo(
    () => coach(snap, today, { kes, date: shortDate, cat: (id) => catLabel(id, str(get(snap, 'categories', id), 'name')) }),
    [snap, today],
  )
}

/** Home: one line about what the coach found, opening it. */
export function CoachCard({ snap, today, onOpen }: { snap: Snapshot; today: string; onOpen: () => void }) {
  const { premium } = usePlan()
  const r = useCoach(snap, today)
  const ideas = r.tips.filter((t) => t.kind === 'tip').length
  // On Free: what it is, not the numbers (a teaser that holds back what it found would feel like a trick)
  if (!premium)
    return (
      <button type="button" className="card coach-card" onClick={onOpen}>
        <span className="coach-mark" aria-hidden="true">✦</span>
        <span className="coach-card-text">
          <span className="card-title">
            {L('Money Coach', 'Kocha wa Pesa')} <span className="tag premium">Premium</span>
          </span>
          <small>{L('Ideas from how you spend', 'Mawazo kutokana na jinsi unavyotumia')}</small>
        </span>
        <span aria-hidden="true">›</span>
      </button>
    )
  return (
    <button type="button" className="card coach-card" onClick={onOpen}>
      <span className="coach-mark" aria-hidden="true">✦</span>
      <span className="coach-card-text">
        <span className="card-title">
          {L('Money Coach', 'Kocha wa Pesa')} <span className="tag premium">Premium</span>
        </span>
        <small>
          {r.canFree > 0
            ? L(`${ideas} ideas for you · up to ${kes(r.canFree)} a month to free up`, `Mawazo ${ideas} kwako · hadi ${kes(r.canFree)} kwa mwezi ya kuokoa`)
            : ideas > 0
              ? L(`${ideas} ${ideas === 1 ? 'idea' : 'ideas'} for you, from how you spend`, `Mawazo ${ideas} kwako, kutokana na jinsi unavyotumia`)
              : L("See what's working for you", 'Ona kinachokufaa')}
        </small>
      </span>
      <span aria-hidden="true">›</span>
    </button>
  )
}

const goLabel = (g: CoachGo) =>
  g === 'budget' ? L('Change it in Budget', 'Badilisha kwenye Bajeti') : g === 'add' ? L('Add a purchase', 'Ongeza ununuzi') : L('See it in Insights', 'Ona kwenye Uchambuzi')

/** Money Coach: what was noticed, one thing to try, and what's already working. You decide; nothing changes by itself. */
export function Coach({ snap, today, onGo, onClose }: { snap: Snapshot; today: string; onGo: (g: CoachGo) => void; onClose: () => void }) {
  const r = useCoach(snap, today)
  const tips = r.tips.filter((t) => t.kind === 'tip')
  const strengths = r.tips.filter((t) => t.kind === 'strength')
  return (
    <Sheet title={L('Money Coach', 'Kocha wa Pesa')} onClose={onClose}>
      <div className="coach-intro">
        <p>
          {r.canFree > 0
            ? L(`Up to ${kes(r.canFree)} a month you could free up, from your own habits.`, `Hadi ${kes(r.canFree)} kwa mwezi unaweza kuokoa, kutokana na tabia zako.`)
            : L('Ideas from your own habits, to keep more of your money.', 'Mawazo kutokana na tabia zako, ili ubaki na pesa zaidi.')}
        </p>
        <Muted>
          {r.dataDays >= 14
            ? L(`Read from your last ${Math.round(Math.min(r.dataDays, 56) / 7)} weeks of records and your plan. You decide what to try; nothing changes by itself.`,
                `Kutoka rekodi zako za wiki ${Math.round(Math.min(r.dataDays, 56) / 7)} zilizopita na mpango wako. Wewe ndiye unaamua; hakuna kinachobadilika chenyewe.`)
            : L('You decide what to try; nothing changes by itself.', 'Wewe ndiye unaamua; hakuna kinachobadilika chenyewe.')}
        </Muted>
        <Muted>{L('General budgeting ideas, not financial advice.', 'Mawazo ya jumla ya bajeti, si ushauri wa kifedha.')}</Muted>
      </div>
      {tips.length > 0 && <h3>{L('Try this', 'Jaribu hivi')}</h3>}
      {tips.map((t) => <TipCard key={t.id} t={t} onGo={onGo} />)}
      {strengths.length > 0 && <h3>{L("What's working", 'Kinachofanya kazi')}</h3>}
      {strengths.map((t) => <TipCard key={t.id} t={t} onGo={onGo} />)}
    </Sheet>
  )
}

function TipCard({ t, onGo }: { t: Tip; onGo: (g: CoachGo) => void }) {
  return (
    <Card className={`coach-tip ${t.kind}`}>
      <div className="coach-tip-head">
        <span className={`badge ${t.kind === 'strength' ? 'green' : 'amber'}`} aria-hidden="true">{t.kind === 'strength' ? '✓' : '→'}</span>
        <strong>{t.title}</strong>
        {t.saving != null && t.saving > 0 && <span className="coach-saving">+{kes(t.saving)}/{L('mo', 'mwezi')}</span>}
      </div>
      <p className="muted">{t.why}</p>
      <p>{t.action}</p>
      {t.go && (
        <button type="button" className="link" onClick={() => onGo(t.go!)}>
          {goLabel(t.go)} ›
        </button>
      )}
    </Card>
  )
}
