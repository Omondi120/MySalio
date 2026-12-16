import { useState } from 'react'
import { seed } from '../data/defaults'
import { setting, unsynced, type Snapshot } from '../data/store'
import { ApiError } from '../sync/api'
import { ago, ordinal, plural } from '../app/format'
import { api, engine, store } from '../app/services'
import { Card, Confirm, Muted, SectionTitle, Sheet, TextField } from '../app/ui'

type Call = (work: () => Promise<void>) => void

/** Sign in with a phone number to back up and sync; plus this person's settings. */
export function Account({ snap, onMessage }: { snap: Snapshot; onMessage: (m: string) => void }) {
  const [busy, setBusy] = useState(false)

  /** Runs a server call; shows its error, if any. */
  const call: Call = (work) => {
    if (busy) return
    setBusy(true)
    work()
      .catch((e: unknown) => onMessage(e instanceof ApiError ? e.message : 'Something went wrong. Try again.'))
      .finally(() => setBusy(false))
  }

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>Account</h1>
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
      <SectionTitle>Back up and sync</SectionTitle>
      <Muted>
        Sign in with your phone number to keep your budget safe and use it on your phone and computer. No password: we send you a code by SMS.
      </Muted>
      {!api.configured ? (
        <Muted>Cloud sync isn’t set up in this version of the app.</Muted>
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
          <TextField label="Phone number" value={phone} onChange={(t) => setPhone(t.slice(0, 20))} inputMode="tel" autoComplete="tel" hint="e.g. 0712 345 678" />
          <button type="submit" className="btn" disabled={busy || digits < 9}>
            {busy ? 'Sending…' : 'Send code'}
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
              onMessage(r.problem ?? (res.new_account ? 'Account created. Your budget is backed up.' : 'Signed in. Your budget is synced.'))
            })
          }}
        >
          <Muted>We sent a 6-digit code to {sentTo}.</Muted>
          <TextField label="Code" value={code} onChange={(t) => setCode(t.replace(/\D/g, '').slice(0, 6))} inputMode="numeric" autoComplete="one-time-code" autoFocus />
          <div className="actions start">
            <button type="submit" className="btn" disabled={busy || code.length !== 6}>
              {busy ? 'Checking…' : 'Sign in'}
            </button>
            <button
              type="button"
              className="btn ghost"
              onClick={() => {
                setSentTo(null)
                setCode('')
              }}
            >
              Change number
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
      <SectionTitle>Signed in as {snap.meta.phone}</SectionTitle>
      <Muted>
        {[last ? `Last synced ${ago(last, Date.now())}` : 'Not synced yet', waiting > 0 ? `${plural(waiting, 'change')} waiting` : null]
          .filter(Boolean)
          .join(' · ')}
      </Muted>
      <div className="actions start">
        <button type="button" className="btn" disabled={busy} onClick={() => call(async () => onMessage((await engine.sync()).problem ?? 'Up to date'))}>
          {busy ? 'Syncing…' : 'Sync now'}
        </button>
        <button type="button" className="btn ghost" disabled={busy} onClick={() => setConfirmSignOut(true)}>
          Sign out
        </button>
      </div>
      <button type="button" className="link danger" onClick={() => setDeleting(true)}>
        Delete my account
      </button>

      {confirmSignOut && (
        <Confirm
          title="Sign out?"
          text={
            'Your budget will be removed from this browser. It stays in your account: sign in again to get it back.' +
            (waiting > 0 ? ` ${plural(waiting, 'change')} ${waiting === 1 ? "hasn't" : "haven't"} synced yet and will be lost.` : '')
          }
          confirm="Sign out"
          onConfirm={() =>
            call(async () => {
              const token = snap.meta.token
              if (token) await api.logout(token).catch(() => undefined)
              store.wipe(seed())
              onMessage('Signed out')
            })
          }
          onClose={() => setConfirmSignOut(false)}
        />
      )}

      {deleting && (
        <Sheet title="Delete your account?" onClose={() => setDeleting(false)}>
          <form
            className="form"
            onSubmit={(e) => {
              e.preventDefault()
              if (typed.replace(/\D/g, '').length < 9) return
              call(async () => {
                await api.deleteAccount(snap.meta.token!, typed)
                store.wipe(seed())
                setDeleting(false)
                onMessage('Your account and its data have been deleted.')
              })
            }}
          >
            <p>This deletes your account and every budget, purchase and goal in it, on all your devices. It can’t be undone.</p>
            <TextField label="Type your phone number to confirm" value={typed} onChange={(t) => setTyped(t.slice(0, 20))} inputMode="tel" />
            <div className="actions">
              <button type="button" className="btn ghost" onClick={() => setDeleting(false)}>
                Cancel
              </button>
              <button type="submit" className="btn danger" disabled={busy || typed.replace(/\D/g, '').length < 9}>
                Delete everything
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

  return (
    <Card>
      <SectionTitle>Settings</SectionTitle>
      <div onBlur={saveName}>
        <TextField label="Your first name (optional)" value={name} onChange={setName} maxLength={40} autoComplete="given-name" />
      </div>
      <div className="stepper">
        <div>
          <span>Month starts on the {ordinal(startDay)}</span>
          <small>Usually your payday</small>
        </div>
        <button type="button" className="icon" aria-label="Earlier" disabled={startDay <= 1} onClick={() => store.setSetting('start_day', startDay - 1)}>
          ‹
        </button>
        <button type="button" className="icon" aria-label="Later" disabled={startDay >= 28} onClick={() => store.setSetting('start_day', startDay + 1)}>
          ›
        </button>
      </div>
    </Card>
  )
}
