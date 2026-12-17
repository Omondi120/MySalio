import { useState } from 'react'
import { COMMON_BILLS, lineId, setupKeys, suggest, type SetupBill } from '../data/setup'
import { bool, get, live, setting, str, type Snapshot } from '../data/store'
import { kes, monthLabel, ordinal, parseKes } from '../app/format'
import { L, catLabel, days } from '../app/lang'
import { newId, store, useBudget } from '../app/services'
import { Chip, KesField, Muted, Row, Sheet, TextField } from '../app/ui'
import { askPermission, permission } from '../app/reminders'

/**
 * Quick setup, about a minute: payday, income, the big bills, then a suggested plan to adjust and use.
 * Ends with the first Safe to spend number, so the point of the app shows straight away.
 */
export function Setup({ snap, today, onDone, onClose }: { snap: Snapshot; today: string; onDone: (msg: string) => void; onClose: () => void }) {
  const [step, setStep] = useState(0)
  const sd = setting(snap, 'start_day')
  const [payday, setPayday] = useState<number>(typeof sd === 'number' ? sd : 1)
  const [income, setIncome] = useState('')
  const [common, setCommon] = useState<string[]>(COMMON_BILLS.map(() => ''))
  const [extra, setExtra] = useState<{ name: string; amount: string }[]>([])
  const [edits, setEdits] = useState<Record<string, string>>({})

  // The month follows the payday chosen in step 1 (saved when leaving that step)
  const v = useBudget(snap, today)
  const ym = v.currentMonth
  const c = v.months[ym]
  const inc = parseKes(income) ?? 0

  const bills: SetupBill[] = [
    ...COMMON_BILLS.map((b, i) => ({ name: L(b.en, b.sw), amount: parseKes(common[i]) ?? 0, loan: b.loan, key: `c${i}` })),
    ...extra.map((b) => ({ name: b.name.trim(), amount: parseKes(b.amount) ?? 0, loan: false })),
  ].filter((b) => b.amount > 0 && b.name !== '')
  const cats = new Set(live(snap, 'categories').filter((x) => !bool(x, 'hidden')).map((x) => x.id))
  const s = suggest(inc, bills, cats)
  // The suggestion, with any amount the person changed
  const amountOf = (key: string, fallback: number) => (key in edits ? (parseKes(edits[key]) ?? 0) : fallback)
  const save = amountOf('save', s.save)
  const limits = s.limits.map((l) => ({ ...l, amount: amountOf(l.catId, l.amount) }))
  const billTotal = bills.reduce((a, b) => a + b.amount, 0)
  const perDay = c.daysLeft > 0 ? Math.max(0, inc - billTotal - save - c.spent) / c.daysLeft : 0

  const next = () => {
    if (step === 0 && payday !== sd) store.setSetting('start_day', payday)
    setStep(step + 1)
  }

  const use = () => {
    store.put('months', ym, { ym, income: inc })
    let pos = 0
    // Ids by month and purpose: a second tap, or another device doing the same setup, can't double the plan
    const keys = setupKeys(bills)
    bills.forEach((b, i) => store.put('budget_lines', lineId(ym, keys[i]), { ym, type: 'fixed', name: b.name, amount: b.amount, kind: b.loan ? 'loan' : null, paid: false, position: pos++ }))
    if (save > 0) store.put('budget_lines', lineId(ym, 'save'), { ym, type: 'save', name: L('Savings', 'Akiba'), amount: save, position: pos++ })
    limits.filter((l) => l.amount > 0).forEach((l) => store.put('budget_lines', lineId(ym, `limit-${l.catId}`), { ym, type: 'spend', cat_id: l.catId, amount: l.amount, position: pos++ }))
    // A plan just made is when the morning reminders become useful: ask once, if the browser can show them
    if (permission() === 'default') void askPermission()
    onDone(L(`${monthLabel(ym)} is planned. Change anything in Budget.`, `${monthLabel(ym)} imepangwa. Badilisha chochote kwenye Bajeti.`))
  }

  const steps = 4
  return (
    <Sheet title={L('Set up your month', 'Panga mwezi wako')} onClose={onClose}>
      <p className="setup-step">{L(`Step ${step + 1} of ${steps}`, `Hatua ${step + 1} kati ya ${steps}`)}</p>

      {step === 0 && (
        <>
          <h3>{L('When do you get paid?', 'Unalipwa tarehe ngapi?')}</h3>
          <Muted>{L('Your budget month runs from payday to the day before the next one.', 'Mwezi wa bajeti yako unaanza siku ya mshahara hadi siku moja kabla ya mshahara unaofuata.')}</Muted>
          <div className="day-grid" role="group" aria-label={L('Payday', 'Siku ya mshahara')}>
            {Array.from({ length: 28 }, (_, i) => i + 1).map((d) => (
              <Chip key={d} selected={payday === d} onClick={() => setPayday(d)}>
                {d}
              </Chip>
            ))}
          </div>
          <Muted>{L(`The ${ordinal(payday)} of each month. Paid at the month's end? Pick 1.`, `Tarehe ${payday} kila mwezi. Unalipwa mwisho wa mwezi? Chagua 1.`)}</Muted>
        </>
      )}

      {step === 1 && (
        <>
          <h3>{L('How much do you get a month?', 'Unapata kiasi gani kwa mwezi?')}</h3>
          <KesField label={L('Salary and other money you expect', 'Mshahara na pesa nyingine unazotarajia')} value={income} onChange={setIncome} autoFocus big />
          <Muted>{L('After tax and deductions: what lands in M-Pesa or the bank.', 'Baada ya kodi na makato: kinachoingia M-Pesa au benki.')}</Muted>
        </>
      )}

      {step === 2 && (
        <>
          <h3>{L('Your big bills', 'Bili zako kubwa')}</h3>
          <Muted>{L('Fill in the ones you pay each month. Leave the rest empty.', 'Jaza unazolipa kila mwezi. Acha nyingine wazi.')}</Muted>
          {COMMON_BILLS.map((b, i) => (
            <KesField key={b.en} label={L(b.en, b.sw)} value={common[i]} onChange={(t) => setCommon(common.map((x, j) => (j === i ? t : x)))} />
          ))}
          {extra.map((b, i) => (
            <div key={i} className="setup-extra">
              <TextField label={L('Bill name', 'Jina la bili')} value={b.name} onChange={(t) => setExtra(extra.map((x, j) => (j === i ? { ...x, name: t } : x)))} />
              <KesField label={L('Amount', 'Kiasi')} value={b.amount} onChange={(t) => setExtra(extra.map((x, j) => (j === i ? { ...x, amount: t } : x)))} />
            </div>
          ))}
          <button type="button" className="link" onClick={() => setExtra([...extra, { name: '', amount: '' }])}>
            {L('+ Add another bill', '+ Ongeza bili nyingine')}
          </button>
          {billTotal > 0 && <Row label={L('Bills in total', 'Jumla ya bili')} value={kes(billTotal)} strong />}
        </>
      )}

      {step === 3 && (
        <>
          <h3>{L('Here’s a plan to start with', 'Huu hapa mpango wa kuanzia')}</h3>
          {s.left <= 0 ? (
            <Muted>
              {L(
                `Your bills are ${kes(-s.left)} more than your income, so there's nothing left to plan yet. Use the plan anyway and look at the bills in Budget.`,
                `Bili zako zimezidi mapato kwa ${kes(-s.left)}, kwa hiyo hakuna kilichobaki kupanga. Tumia mpango hata hivyo uangalie bili kwenye Bajeti.`,
              )}
            </Muted>
          ) : (
            <>
              <Muted>
                {L(
                  `After bills you have ${kes(s.left)}. A tenth goes to savings and four everyday limits share most of the rest. Change any amount.`,
                  `Baada ya bili una ${kes(s.left)}. Sehemu ya kumi inaenda akiba na vikomo vinne vya kila siku vinagawana kilichobaki. Badilisha kiasi chochote.`,
                )}
              </Muted>
              <KesField label={L('Savings', 'Akiba')} value={'save' in edits ? edits.save : String(s.save)} onChange={(t) => setEdits({ ...edits, save: t })} />
              {s.limits.map((l) => {
                const cat = get(snap, 'categories', l.catId)
                return (
                  <KesField
                    key={l.catId}
                    label={`${str(cat, 'icon') ?? ''} ${catLabel(l.catId, str(cat, 'name'))} · ${L('limit', 'kikomo')}`}
                    value={l.catId in edits ? edits[l.catId] : String(l.amount)}
                    onChange={(t) => setEdits({ ...edits, [l.catId]: t })}
                  />
                )
              })}
            </>
          )}
          <div className="setup-result">
            <span>{L('Safe to spend today', 'Salama kutumia leo')}</span>
            <strong>{kes(perDay)}</strong>
            <small>{L(`About this much a day for the ${days(c.daysLeft)} until payday`, `Takriban kiasi hiki kwa siku kwa ${days(c.daysLeft)} hadi mshahara`)}</small>
          </div>
        </>
      )}

      <div className="setup-actions">
        {step > 0 && (
          <button type="button" className="btn ghost" onClick={() => setStep(step - 1)}>
            {L('Back', 'Rudi')}
          </button>
        )}
        {step < steps - 1 ? (
          <button type="button" className="btn" disabled={step === 1 && inc <= 0} onClick={next}>
            {step === 2 && billTotal === 0 ? L('No bills, next', 'Hakuna bili, endelea') : L('Next', 'Endelea')}
          </button>
        ) : (
          <button type="button" className="btn" onClick={use}>
            {L('Use this plan', 'Tumia mpango huu')}
          </button>
        )}
      </div>
    </Sheet>
  )
}
