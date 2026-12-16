import { useState } from 'react'
import { seed } from '../data/defaults'
import { setting, unsynced, type Snapshot } from '../data/store'
import { ApiError } from '../sync/api'
import { ago, monthStarts } from '../app/format'
import { L, count, isSw } from '../app/lang'
import { api, engine, store } from '../app/services'
import { Card, Confirm, Muted, SectionTitle, Sheet, TextField } from '../app/ui'

type Call = (work: () => Promise<void>) => void

/** "1 change" / "mabadiliko 1". */
const changes = (n: number) => count(n, 'change', 'changes', 'mabadiliko')

/** Sign in with a phone number to back up and sync; plus this person's settings. */
export function Account({ snap, onMessage }: { snap: Snapshot; onMessage: (m: string) => void }) {
  const [busy, setBusy] = useState(false)

  /** Runs a server call; shows its error, if any. */
  const call: Call = (work) => {
    if (busy) return
    setBusy(true)
    work()
      .catch((e: unknown) => onMessage(e instanceof ApiError ? e.message : L('Something went wrong. Try again.', 'Kuna hitilafu. Jaribu tena.')))
      .finally(() => setBusy(false))
  }

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>{L('Account', 'Akaunti')}</h1>
      </header>
      {snap.meta.token == null ? (
        <SignIn busy={busy} call={call} onMessage={onMessage} />
      ) : (
        <SignedIn snap={snap} busy={busy} call={call} onMessage={onMessage} />
      )}
      <Settings snap={snap} />
    </div>
  )
}

function SignIn({ busy, call, onMessage }: { busy: boolean; call: Call; onMessage: (m: string) => void }) {
  const [phone, setPhone] = useState('')
  const [code, setCode] = useState('')
  const [sentTo, setSentTo] = useState<string | null>(null)
  const digits = phone.replace(/\D/g, '').length

  return (
    <Card>
      <SectionTitle>{L('Back up and sync', 'Hifadhi nakala na usawazishe')}</SectionTitle>
      <Muted>
        {L(
          'Sign in with your phone number to keep your budget safe and use it on your phone and computer. No password: we send you a code by SMS.',
          'Ingia kwa namba yako ya simu ili bajeti yako iwe salama na uitumie kwenye simu na kompyuta. Hakuna nenosiri: tunakutumia msimbo kwa SMS.',
        )}
      </Muted>
      {!api.configured ? (
        <Muted>{L('Cloud sync isn’t set up in this version of the app.', 'Usawazishaji haujawekwa kwenye toleo hili la programu.')}</Muted>
      ) : sentTo == null ? (
        <form
          className="form"
          onSubmit={(e) => {
            e.preventDefault()
            if (digits < 9) return
            call(async () => {
              const res = await api.requestCode(phone)
              setSentTo(typeof res.phone === 'string' ? res.phone : phone)
            })
          }}
        >
          <TextField label={L('Phone number', 'Namba ya simu')} value={phone} onChange={(t) => setPhone(t.slice(0, 20))} inputMode="tel" autoComplete="tel"
            hint={L('e.g. 0712 345 678', 'mf. 0712 345 678')} />
          <button type="submit" className="btn" disabled={busy || digits < 9}>
            {busy ? L('Sending…', 'Inatuma…') : L('Send code', 'Tuma msimbo')}
          </button>
        </form>
      ) : (
        <form
          className="form"
          onSubmit={(e) => {
            e.preventDefault()
            if (code.length !== 6) return
            call(async () => {
              const res = await api.verify(sentTo, code, 'MySalio web')
              const user = res.user as { phone?: string } | undefined
              store.signedIn(String(res.token), user?.phone ?? sentTo)
              const r = await engine.sync()
              onMessage(r.problem ?? (res.new_account
                ? L('Account created. Your budget is backed up.', 'Akaunti imefunguliwa. Bajeti yako imehifadhiwa.')
                : L('Signed in. Your budget is synced.', 'Umeingia. Bajeti yako imesawazishwa.')))
            })
          }}
        >
          <Muted>{L(`We sent a 6-digit code to ${sentTo}.`, `Tumetuma msimbo wa tarakimu 6 kwa ${sentTo}.`)}</Muted>
          <TextField label={L('Code', 'Msimbo')} value={code} onChange={(t) => setCode(t.replace(/\D/g, '').slice(0, 6))} inputMode="numeric" autoComplete="one-time-code" autoFocus />
          <div className="actions start">
            <button type="submit" className="btn" disabled={busy || code.length !== 6}>
              {busy ? L('Checking…', 'Inakagua…') : L('Sign in', 'Ingia')}
            </button>
            <button
              type="button"
              className="btn ghost"
              onClick={() => {
                setSentTo(null)
                setCode('')
              }}
            >
              {L('Change number', 'Badilisha namba')}
            </button>
          </div>
        </form>
      )}
    </Card>
  )
}

function SignedIn({ snap, busy, call, onMessage }: { snap: Snapshot; busy: boolean; call: Call; onMessage: (m: string) => void }) {
  const [confirmSignOut, setConfirmSignOut] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [typed, setTyped] = useState('')
  const waiting = unsynced(snap)
  const last = snap.meta.lastSyncAt

  return (
    <Card>
      <SectionTitle>{L(`Signed in as ${snap.meta.phone}`, `Umeingia kama ${snap.meta.phone}`)}</SectionTitle>
      <Muted>
        {[
          last ? L(`Last synced ${ago(last, Date.now())}`, `Ilisawazishwa mwisho ${ago(last, Date.now())}`) : L('Not synced yet', 'Bado haijasawazishwa'),
          waiting > 0 ? L(`${changes(waiting)} waiting`, `${changes(waiting)} yanasubiri`) : null,
        ]
          .filter(Boolean)
          .join(' · ')}
      </Muted>
      <div className="actions start">
        <button type="button" className="btn" disabled={busy} onClick={() => call(async () => onMessage((await engine.sync()).problem ?? L('Up to date', 'Iko sawa')))}>
          {busy ? L('Syncing…', 'Inasawazisha…') : L('Sync now', 'Sawazisha sasa')}
        </button>
        <button type="button" className="btn ghost" disabled={busy} onClick={() => setConfirmSignOut(true)}>
          {L('Sign out', 'Toka')}
        </button>
      </div>
      <button type="button" className="link danger" onClick={() => setDeleting(true)}>
        {L('Delete my account', 'Futa akaunti yangu')}
      </button>

      {confirmSignOut && (
        <Confirm
          title={L('Sign out?', 'Utoke?')}
          text={
            L(
              'Your budget will be removed from this browser. It stays in your account: sign in again to get it back.',
              'Bajeti yako itaondolewa kwenye kivinjari hiki. Inabaki kwenye akaunti yako: ingia tena kuirudisha.',
            ) +
            (waiting > 0
              ? L(
                  ` ${changes(waiting)} ${waiting === 1 ? "hasn't" : "haven't"} synced yet and will be lost.`,
                  ` ${changes(waiting)} bado hayajasawazishwa na yatapotea.`,
                )
              : '')
          }
          confirm={L('Sign out', 'Toka')}
          onConfirm={() =>
            call(async () => {
              const token = snap.meta.token
              if (token) await api.logout(token).catch(() => undefined)
              store.wipe(seed())
              onMessage(L('Signed out', 'Umetoka'))
            })
          }
          onClose={() => setConfirmSignOut(false)}
        />
      )}

      {deleting && (
        <Sheet title={L('Delete your account?', 'Ufute akaunti yako?')} onClose={() => setDeleting(false)}>
          <form
            className="form"
            onSubmit={(e) => {
              e.preventDefault()
              if (typed.replace(/\D/g, '').length < 9) return
              call(async () => {
                await api.deleteAccount(snap.meta.token!, typed)
                store.wipe(seed())
                setDeleting(false)
                onMessage(L('Your account and its data have been deleted.', 'Akaunti yako na data yake zimefutwa.'))
              })
            }}
          >
            <p>
              {L(
                'This deletes your account and every budget, purchase and goal in it, on all your devices. It can’t be undone.',
                'Hii inafuta akaunti yako na kila bajeti, ununuzi na lengo ndani yake, kwenye vifaa vyako vyote. Haiwezi kutenduliwa.',
              )}
            </p>
            <TextField label={L('Type your phone number to confirm', 'Andika namba yako ya simu kuthibitisha')} value={typed} onChange={(t) => setTyped(t.slice(0, 20))} inputMode="tel" />
            <div className="actions">
              <button type="button" className="btn ghost" onClick={() => setDeleting(false)}>
                {L('Cancel', 'Ghairi')}
              </button>
              <button type="submit" className="btn danger" disabled={busy || typed.replace(/\D/g, '').length < 9}>
                {L('Delete everything', 'Futa kila kitu')}
              </button>
            </div>
          </form>
        </Sheet>
      )}
    </Card>
  )
}

function Settings({ snap }: { snap: Snapshot }) {
  const saved = setting(snap, 'name')
  const [name, setName] = useState(typeof saved === 'string' ? saved : '')
  const sd = setting(snap, 'start_day')
  const startDay = typeof sd === 'number' ? sd : 1
  const saveName = () => {
    const v = name.trim() || null
    if (v !== (typeof saved === 'string' ? saved : null)) store.setSetting('name', v)
  }
  const sw = isSw()

  return (
    <Card>
      <SectionTitle>{L('Settings', 'Mipangilio')}</SectionTitle>
      <div onBlur={saveName}>
        <TextField label={L('Your first name (optional)', 'Jina lako la kwanza (si lazima)')} value={name} onChange={setName} maxLength={40} autoComplete="given-name" />
      </div>
      <div className="stepper">
        <div>
          <span>{monthStarts(startDay)}</span>
          <small>{L('Usually your payday', 'Kwa kawaida siku ya mshahara')}</small>
        </div>
        <button type="button" className="icon" aria-label={L('Earlier', 'Mapema zaidi')} disabled={startDay <= 1} onClick={() => store.setSetting('start_day', startDay - 1)}>
          ‹
        </button>
        <button type="button" className="icon" aria-label={L('Later', 'Baadaye')} disabled={startDay >= 28} onClick={() => store.setSetting('start_day', startDay + 1)}>
          ›
        </button>
      </div>
      {/* Language: every screen, in English or Kiswahili. Saved with the budget, so it follows you to your other devices. */}
      <div className="field">
        <span id="lang-label">{L('Language', 'Lugha')}</span>
        <div className="seg" role="group" aria-labelledby="lang-label">
          <button type="button" lang="en" className={sw ? '' : 'on'} aria-pressed={!sw} onClick={() => store.setSetting('lang', 'en')}>
            English
          </button>
          <button type="button" lang="sw" className={sw ? 'on' : ''} aria-pressed={sw} onClick={() => store.setSetting('lang', 'sw')}>
            Kiswahili
          </button>
        </div>
      </div>
    </Card>
  )
}
