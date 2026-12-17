import { useMemo } from 'react'
import { get, str, type Snapshot } from '../data/store'
import { week } from '../data/week'
import { kes, shortDate, weekdayShort } from '../app/format'
import { L, catLabel } from '../app/lang'
import { Card, Muted, SectionTitle, Sheet } from '../app/ui'

/** A week (Mon–Sun) in review: spent against the plan, each day against its guide, where it went. Same as Android's WeekSheet. */
export function WeekSheet({ snap, today, mon, onClose }: { snap: Snapshot; today: string; mon: string; onClose: () => void }) {
  const w = useMemo(() => week(snap, today, mon), [snap, today, mon])
  const diff = kes(Math.abs(w.spent - w.plan))
  const max = Math.max(1, ...w.days.map((d) => Math.max(d.spent, d.guide)))
  const cats = Object.entries(w.byCat).sort((a, b) => b[1] - a[1]).slice(0, 3)
  const pct = (v: number) => Math.floor((v * 100) / Math.max(1, w.spent))
  const notes: string[] = []
  if (w.unplanned > 0) notes.push(L(`${kes(w.unplanned)} was unplanned (${pct(w.unplanned)}%).`, `${kes(w.unplanned)} ilikuwa bila mpango (${pct(w.unplanned)}%).`))
  if (w.hasPrev) {
    const more = w.spent > w.prev
    notes.push(L(`${kes(Math.abs(w.spent - w.prev))} ${more ? 'more' : 'less'} than the week before (${kes(w.prev)}).`,
      `${kes(Math.abs(w.spent - w.prev))} ${more ? 'zaidi ya' : 'chini ya'} wiki iliyotangulia (${kes(w.prev)}).`))
  }

  return (
    <Sheet title={L(`Week of ${shortDate(mon)}`, `Wiki ya ${shortDate(mon)}`)} onClose={onClose}>
      <Card>
        <Muted>{`${weekdayShort(mon)} ${shortDate(mon)} – ${weekdayShort(w.end)} ${shortDate(w.end)}`}</Muted>
        <p className={`big-money ${w.over ? 'neg' : ''}`}>{L(`${kes(w.spent)} spent`, `${kes(w.spent)} imetumika`)}</p>
        <Muted>
          {w.plan > 0
            ? L(`${diff} ${w.over ? 'more' : 'less'} than your ${kes(w.plan)} plan for the week · ${w.within} of ${w.planned} days within that day's guide`,
                `${diff} ${w.over ? 'zaidi ya' : 'chini ya'} mpango wako wa wiki wa ${kes(w.plan)} · siku ${w.within} kati ya ${w.planned} ndani ya mwongozo`)
            : L("No budget for these days, so there's no plan to compare with.", 'Hakuna bajeti kwa siku hizi, kwa hiyo hakuna mpango wa kulinganisha.')}
        </Muted>
      </Card>

      <SectionTitle>{L('Each day', 'Kila siku')}</SectionTitle>
      <Card>
        <Muted>{L('The line marks that day’s guide', 'Mstari ni mwongozo wa siku hiyo')}</Muted>
        <ul className="year-bars">
          {w.days.map((d) => (
            <li key={d.date}>
              <span className="ym">{weekdayShort(d.date)}</span>
              <span className="track" aria-hidden="true">
                <span className={`fill ${d.over ? 'over' : ''}`} style={{ width: `${(d.spent / max) * 100}%` }} />
                {d.guide > 0 && <span className="mark" style={{ left: `${(d.guide / max) * 100}%` }} />}
              </span>
              <span className={`amt ${d.over ? 'neg' : ''}`}>{d.spent > 0 ? kes(d.spent) : '–'}</span>
            </li>
          ))}
        </ul>
      </Card>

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
                    <small>{L(`${pct(v)}% of the week`, `${pct(v)}% ya wiki`)}</small>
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
