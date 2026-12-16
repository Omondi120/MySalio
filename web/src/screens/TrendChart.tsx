import { useState, type KeyboardEvent, type MouseEvent } from 'react'
import { guideDays, paceBy, type Trend } from '../data/insights'
import { dayLabel, kes, monthLabel, shortDate } from '../app/format'
// The chart already uses L for its left margin, so the language helper goes by another name here
import { L as say, days } from '../app/lang'

export type TrendMode = 'cum' | 'daily'

/** A round top for the axis: 1, 2, 2.5 or 5 × a power of ten. */
const niceMax = (v: number) => {
  if (v <= 0) return 100
  const p = 10 ** Math.floor(Math.log10(v)), n = v / p
  return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 2.5 ? 2.5 : n <= 5 ? 5 : 10) * p
}
const tick = (v: number) => (v >= 10000 ? `${(v / 1000).toLocaleString('en-US', { maximumFractionDigits: 1 })}K` : Math.round(v).toLocaleString('en-US'))

const W = 340, H = 176, L = 38, R = 46, T = 16, B = 24
const pw = W - L - R, ph = H - T - B

/** One sentence that says what the chart shows (also its screen-reader label). */
export function trendSummary(t: Trend, mode: TrendMode): string {
  if (!t.dayN) return say(`No spending yet in ${monthLabel(t.ym)}.`, `Bado hakuna matumizi ${monthLabel(t.ym)}.`)
  const end = t.cum[t.dayN]
  const when = t.dayN === t.D
    ? say(`in ${monthLabel(t.ym)}`, `katika ${monthLabel(t.ym)}`)
    : say(`by ${shortDate(t.dates[t.dayN])}`, `kufikia ${shortDate(t.dates[t.dayN])}`)
  if (mode === 'cum') {
    if (!t.hasPlan) return say(`${kes(end)} spent ${when}. No budget to compare against.`, `Umetumia ${kes(end)} ${when}. Hakuna bajeti ya kulinganisha.`)
    const pace = paceBy(t, t.dayN), gap = end - pace
    return say(
      `${kes(end)} spent ${when}. Plan pace by now: ${kes(pace)}, so you’re ${kes(Math.abs(gap))} ${gap > 0 ? 'over plan pace.' : 'under plan pace.'}`,
      `Umetumia ${kes(end)} ${when}. Kasi ya mpango hadi sasa: ${kes(pace)}, kwa hiyo uko ${kes(Math.abs(gap))} ${gap > 0 ? 'juu ya kasi ya mpango.' : 'chini ya kasi ya mpango.'}`,
    )
  }
  const g = guideDays(t)
  if (!t.hasPlan) return say(`You spent on ${g.spentDays} of ${days(t.dayN)}.`, `Ulitumia siku ${g.spentDays} kati ya ${t.dayN}.`)
  return say(
    `${g.within} of ${days(t.dayN)} within that day’s guide; ${days(g.over)} went over.`,
    `Siku ${g.within} kati ya ${t.dayN} ndani ya mwongozo wa siku hiyo; siku ${g.over} zilizidi.`,
  )
}

export function TrendChart({ t, mode, today, yesterday, onDay }: {
  t: Trend
  mode: TrendMode
  today: string
  yesterday: string
  onDay: (date: string) => void
}) {
  const [hover, setHover] = useState<number | null>(null)
  const { D, dayN } = t
  const cum = mode === 'cum'
  const slot = pw / D
  const xl = [1, 8, 15, 22, D]

  let ymax: number
  if (cum) ymax = niceMax(Math.max(t.hasPlan ? t.pot : 0, t.cum[dayN] ?? 0) * 1.05)
  else ymax = niceMax(Math.max(0, ...t.byDay.slice(1, dayN + 1), ...(t.hasPlan ? t.guide.slice(1, dayN + 1) : [0])) * 1.08)
  const Y = (v: number) => T + ph - (v / ymax) * ph
  const X = (d: number) => (cum ? L + (d / D) * pw : L + (d - 0.5) * slot)
  const base = T + ph

  const dayAt = (e: MouseEvent<SVGSVGElement>) => {
    const r = e.currentTarget.getBoundingClientRect()
    const x = ((e.clientX - r.left) / r.width) * W
    const d = cum ? Math.round(((x - L) / pw) * D) : Math.ceil((x - L) / slot)
    return d >= 1 && d <= dayN ? d : null
  }
  const key = (e: KeyboardEvent) => {
    if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') {
      e.preventDefault()
      const step = e.key === 'ArrowRight' ? 1 : -1
      setHover((h) => Math.min(dayN, Math.max(1, (h ?? (step > 0 ? 0 : dayN + 1)) + step)))
    } else if (e.key === 'Enter' && hover) onDay(t.dates[hover])
  }

  const over = cum && t.hasPlan && dayN > 0 && t.cum[dayN] > paceBy(t, dayN)
  const lineCol = over ? 'var(--amber)' : 'var(--mint)'
  const pts = Array.from({ length: dayN + 1 }, (_, d) => `${X(d).toFixed(1)},${Y(t.cum[d]).toFixed(1)}`)
  const gN = dayN

  return (
    <div className="trend-box">
      <svg
        key={mode}
        viewBox={`0 0 ${W} ${H}`}
        role="img"
        aria-label={`${trendSummary(t, mode)} ${say('Use the arrow keys to read each day.', 'Tumia vitufe vya mishale kusoma kila siku.')}`}
        tabIndex={0}
        onPointerMove={(e) => setHover(dayAt(e))}
        onPointerLeave={() => setHover(null)}
        onClick={(e) => {
          const d = dayAt(e)
          if (d) onDay(t.dates[d])
        }}
        onKeyDown={key}
        onBlur={() => setHover(null)}
      >
        {[0, 0.5, 1].map((f) => (
          <g key={f}>
            <line x1={L} x2={W - R} y1={T + ph - f * ph} y2={T + ph - f * ph} className="tg" />
            <text x={L - 6} y={T + ph - f * ph + 4} className="tt" textAnchor="end">
              {tick(ymax * f)}
            </text>
          </g>
        ))}

        {cum ? (
          <>
            {t.hasPlan && <line x1={X(0)} y1={Y(0)} x2={X(D)} y2={Y(t.pot)} className="tref" />}
            {dayN > 0 && (
              <>
                <path className="tarea" d={`M${pts.join('L')}L${X(dayN).toFixed(1)},${base}L${X(0)},${base}Z`} fill={lineCol} opacity={0.12} />
                <path d={`M${pts.join('L')}`} className="tline" stroke={lineCol} pathLength={1} />
                <circle className="tdot" cx={X(dayN)} cy={Y(t.cum[dayN])} r={4.5} fill={lineCol} stroke="var(--card)" strokeWidth={2} />
              </>
            )}
            {t.hasPlan && (
              <>
                <text x={X(D) + 5} y={Y(t.pot) + 4} className="tl">{say('Plan', 'Mpango')}</text>
                <text x={X(D) + 5} y={Y(t.pot) + 17} className="tt">{tick(t.pot)}</text>
              </>
            )}
          </>
        ) : (
          <>
            {Array.from({ length: dayN }, (_, i) => i + 1).map((d) => {
              const v = t.byDay[d]
              if (!v) return null
              const bw = Math.min(24, slot - 2), x = L + (d - 1) * slot + (slot - bw) / 2, y = Y(v), r = Math.min(4, bw / 2, base - y)
              const col = t.hasPlan && v > t.guide[d] ? 'var(--danger)' : 'var(--mint)'
              return <path key={d} className="tbar" style={{ animationDelay: `${Math.min(d * 12, 300)}ms` }} d={`M${x},${base}V${y + r}Q${x},${y} ${x + r},${y}H${x + bw - r}Q${x + bw},${y} ${x + bw},${y + r}V${base}Z`} fill={col} />
            })}
            {t.hasPlan && gN > 0 && (
              <>
                <path
                  className="tref"
                  fill="none"
                  d={Array.from({ length: gN }, (_, i) => i + 1)
                    .map((d) => `${d === 1 ? 'M' : 'L'}${(L + (d - 1) * slot).toFixed(1)},${Y(t.guide[d]).toFixed(1)}H${(L + d * slot).toFixed(1)}`)
                    .join('')}
                />
                <text x={Math.min(L + gN * slot + 5, W - R + 5)} y={Y(t.guide[gN]) - 4} className="tl">{say('Guide', 'Mwongozo')}</text>
                <text x={Math.min(L + gN * slot + 5, W - R + 5)} y={Y(t.guide[gN]) + 9} className="tt">{tick(t.guide[gN])}</text>
              </>
            )}
          </>
        )}

        {xl.map((d) => (
          <text key={d} x={X(d)} y={H - 6} className="tt" textAnchor="middle">
            {Number(t.dates[d].slice(8))}
          </text>
        ))}

        {hover != null && (
          <>
            <line className="tcross" x1={X(hover)} x2={X(hover)} y1={T} y2={base} />
            {cum && <circle cx={X(hover)} cy={Y(t.cum[hover])} r={4.5} fill={lineCol} stroke="var(--card)" strokeWidth={2} />}
          </>
        )}
        <rect x={L} y={T} width={pw} height={ph} fill="transparent" />
      </svg>
      <p className="trend-read" aria-live="polite">
        {hover != null ? (
          <>
            <b>{dayLabel(t.dates[hover], today, yesterday)}</b> · {say(`spent ${kes(t.byDay[hover])}`, `umetumia ${kes(t.byDay[hover])}`)}
            {cum
              ? ` · ${kes(t.cum[hover])} ${say('so far', 'hadi sasa')}${t.hasPlan ? ` (${say('plan', 'mpango')} ${kes(paceBy(t, hover))})` : ''}`
              : t.hasPlan ? ` · ${say('guide', 'mwongozo')} ${kes(t.guide[hover])}` : ''}
          </>
        ) : (
          <span className="muted">{say('Point at or tap a day to see it.', 'Elekeza au gusa siku kuiona.')}</span>
        )}
      </p>
    </div>
  )
}
