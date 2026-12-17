import { useState } from 'react'
import { budgetMonthOf, ymAdd } from '../data/budget'
import { usePlan } from '../app/premium'
import { get, live, num, setting, str, type Rec, type Snapshot } from '../data/store'
import { dayLabel, kes, monthLabel } from '../app/format'
import { L, catLabel, methodLabel, purchases } from '../app/lang'
import { store } from '../app/services'
import { Card, Confirm, Muted } from '../app/ui'

/** A budget month's spending, newest day first, with a total for each day. */
export function Records({ snap, today, yesterday, onPremium }: { snap: Snapshot; today: string; yesterday: string; onPremium: () => void }) {
  const { premium } = usePlan()
  const sd = setting(snap, 'start_day')
  const startDay = typeof sd === 'number' ? sd : 1
  const current = budgetMonthOf(today, startDay)
  const [ym, setYm] = useState(current)
  const [confirm, setConfirm] = useState<Rec | null>(null)
  const locked = !premium && ym < ymAdd(current, -1)

  const tx = live(snap, 'transactions').filter((r) => {
    const d = str(r, 'date')
    return d != null && budgetMonthOf(d, startDay) === ym
  })
  const total = tx.reduce((s, r) => s + (num(r, 'amount') ?? 0), 0)
  const days = new Map<string, Rec[]>()
  for (const r of tx) {
    const d = str(r, 'date')!
    days.set(d, [...(days.get(d) ?? []), r])
  }
  const byDay = [...days.entries()].sort(([a], [b]) => (a < b ? 1 : -1))

  return (
    <div className="screen">
      <header className="month-nav">
        <button type="button" className="icon" aria-label={L('Previous month', 'Mwezi uliopita')} onClick={() => setYm(ymAdd(ym, -1))}>
          ‹
        </button>
        <div>
          <h1>{monthLabel(ym)}</h1>
          <Muted>
            {locked ? L('Premium', 'Premium') : `${purchases(tx.length)} · ${kes(total)}`}
          </Muted>
        </div>
        <button type="button" className="icon" aria-label={L('Next month', 'Mwezi ujao')} disabled={ym >= current} onClick={() => setYm(ymAdd(ym, 1))}>
          ›
        </button>
      </header>

      {/* Free keeps this month and last; older months are Premium */}
      {locked ? (
        <Card className="premium-head">
          <h3>{L('Look back at every month', 'Angalia kila mwezi uliopita')}</h3>
          <Muted>{L('Last month stays free. Premium opens every month before it: what you spent, day by day.', 'Mwezi uliopita ni bure. Premium hufungua kila mwezi kabla yake: ulichotumia, siku kwa siku.')}</Muted>
          <button type="button" className="btn" onClick={onPremium}>
            {L('See Premium plans', 'Angalia mipango ya Premium')}
          </button>
        </Card>
      ) : tx.length === 0 && (
        <Card>
          <Muted>{L(`Nothing recorded in ${monthLabel(ym)}.`, `Hakuna kilichorekodiwa ${monthLabel(ym)}.`)}</Muted>
        </Card>
      )}

      {!locked && byDay.map(([day, list]) => (
        <Card key={day} className="day">
          <div className="day-head">
            <h2>{dayLabel(day, today, yesterday)}</h2>
            <span className="muted">{kes(list.reduce((s, r) => s + (num(r, 'amount') ?? 0), 0))}</span>
          </div>
          <ul className="tx-list">
            {list
              .sort((a, b) => b.updatedAt - a.updatedAt)
              .map((r) => {
                const catId = str(r, 'cat_id') ?? ''
                const cat = get(snap, 'categories', catId)
                const catName = catLabel(catId, str(cat, 'name'))
                const note = str(r, 'note')
                return (
                  <li key={r.id}>
                    <button type="button" className="tx" onClick={() => setConfirm(r)} aria-label={`${kes(num(r, 'amount') ?? 0)}, ${note ?? catName}. ${L('Tap to delete.', 'Gusa kufuta.')}`}>
                      <span className="tx-icon" style={{ background: `${str(cat, 'color') ?? '#56655d'}1f` }}>
                        {str(cat, 'icon') ?? '•'}
                      </span>
                      <span className="tx-main">
                        <span>{note ?? catName}</span>
                        <small>{[note ? catName : null, methodLabel(str(r, 'method'))].filter(Boolean).join(' · ')}</small>
                      </span>
                      <span className="tx-amount">{kes(num(r, 'amount') ?? 0)}</span>
                    </button>
                  </li>
                )
              })}
          </ul>
        </Card>
      ))}

      {confirm && (
        <Confirm
          title={L('Delete this purchase?', 'Futa ununuzi huu?')}
          text={L(
            `${kes(num(confirm, 'amount') ?? 0)} on ${dayLabel(str(confirm, 'date')!, today, yesterday)}. Your other devices will remove it too.`,
            `${kes(num(confirm, 'amount') ?? 0)}, ${dayLabel(str(confirm, 'date')!, today, yesterday)}. Vifaa vyako vingine vitauondoa pia.`,
          )}
          confirm={L('Delete', 'Futa')}
          danger
          onConfirm={() => store.delete('transactions', confirm.id)}
          onClose={() => setConfirm(null)}
        />
      )}
    </div>
  )
}
