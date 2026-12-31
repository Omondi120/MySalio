import { useState } from 'react'
import { seed } from '../data/defaults'
import { PlanCard } from './Premium'
import { Summaries } from './Summaries'
import { ownerName, setting, unsynced, type Snapshot } from '../data/store'
import { ApiError, type SignedIn as Session } from '../sync/api'
import {
  formErrors, formatRecoveryCode, isRecoveryCode, normaliseUsername, passwordProblems, resetCode, usernameProblem,
} from '../sync/auth'
import { ago, monthStarts } from '../app/format'
import { L, count, isSw } from '../app/lang'
import { api, engine, logout, store, useToday } from '../app/services'
import { sample } from '../data/sample'
import { Card, Confirm, Muted, SectionTitle, Sheet, TextField } from '../app/ui'
import { showIPhoneSteps } from '../app/install'
import { LICENCES_URL, legalUrl } from '../app/legal'
import { dataFile } from '../data/download'
import { HOURS, askPermission, permission, setReminders, showNow, useReminderPrefs, type Permission } from '../app/reminders'

type Call = (work: () => Promise<void>) => void
type Errors = Record<string, string>

/** "1 change" / "mabadiliko 1". */
const changes = (n: number) => count(n, 'change', 'changes', 'mabadiliko')

const somethingWrong = () => L('Something went wrong. Try again.', 'Kuna hitilafu. Jaribu tena.')

/**
 * One form's server call: busy while it runs; a failure shows under the field it is about (422), or as one line in
 * the form (429 with how long to wait, no connection, anything else). [shown] = the server field names the form has.
 */
function useForm(shown: readonly string[]) {
  const [busy, setBusy] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [problem, setProblem] = useState<string | null>(null)
  const run = (work: () => Promise<void>) => {
    if (busy) return
    setBusy(true)
    setErrors({})
    setProblem(null)
    work()
      .catch((e: unknown) => {
        if (!(e instanceof ApiError)) return setProblem(somethingWrong())
        if (e.status === 401 && store.snap.meta.token) store.tokenRevoked()
        const f = formErrors(e, shown)
        setErrors(f.fields)
        setProblem(f.problem)
      })
      .finally(() => setBusy(false))
  }
  /** Checks done here before sending: shows them like the server's. */
  const invalid = (found: Errors): boolean => {
    setErrors(found)
    setProblem(null)
    return Object.keys(found).length > 0
  }
  return { busy, errors, problem, run, invalid }
}

const Problem = ({ text }: { text: string | null }) =>
  text ? (
    <p className="form-error" role="alert">
      {text}
    </p>
  ) : null

/**
 * While this browser holds the test data: reload it, or erase it to start a real budget. Sign-in only comes back once
 * it's erased, so test data never goes into anyone's account.
 */
function TestDataCard({ snap, onMessage }: { snap: Snapshot; onMessage: (m: string) => void }) {
  const [confirm, setConfirm] = useState<'erase' | 'reload' | null>(null)
  const { today } = useToday()
  const fresh = (): Snapshot => {
    const s = seed()
    const lang = snap.data.settings?.lang
    if (lang && !lang.deleted) s.data.settings = { ...(s.data.settings ?? {}), lang: { ...lang, dirty: false } }
    return s
  }
  return (
    <Card>
      <h2 className="card-title">{L("You're trying MySalio with test data", 'Unajaribu MySalio na data ya mfano')}</h2>
      <Muted>
        {L(
          "The sample 2026 isn't saved to an account or synced. Erase it to start your own budget and sign in.",
          'Mwaka 2026 wa mfano hauhifadhiwi kwenye akaunti wala kusawazishwa. Ufute uanze bajeti yako na uingie.',
        )}
      </Muted>
      <div className="actions start">
        <button type="button" className="btn" onClick={() => setConfirm('erase')}>{L('Erase test data', 'Futa data ya mfano')}</button>
        <button type="button" className="btn ghost" onClick={() => setConfirm('reload')}>{L('Reload 2026 test data', 'Pakia upya data ya majaribio ya 2026')}</button>
      </div>
      {confirm === 'erase' && (
        <Confirm
          title={L('Erase test data?', 'Futa data ya mfano?')}
          text={L('The sample budget and purchases, and anything you added while trying it, are removed from this browser.', 'Bajeti ya mfano na manunuzi yake, na chochote ulichoongeza ukijaribu, vitaondolewa kwenye kivinjari hiki.')}
          confirm={L('Erase', 'Futa')}
          danger
          onConfirm={() => {
            store.wipe(fresh())
            onMessage(L('Test data erased', 'Data ya mfano imefutwa'))
          }}
          onClose={() => setConfirm(null)}
        />
      )}
      {confirm === 'reload' && (
        <Confirm
          title={L('Reload test data?', 'Pakia upya data ya mfano?')}
          text={L('Starts the sample 2026 over, with spending up to today. Anything you changed in it is lost.', 'Inaanza mwaka 2026 wa mfano upya, na matumizi hadi leo. Ulichobadilisha ndani yake kitapotea.')}
          confirm={L('Reload', 'Pakia upya')}
          onConfirm={() => {
            store.loadSample(sample(today, Date.now(), snap))
            onMessage(L('2026 test data loaded', 'Data ya majaribio ya 2026 imepakiwa'))
          }}
          onClose={() => setConfirm(null)}
        />
      )}
    </Card>
  )
}

/** Sign in with a username and password to back up and sync; plus this person's settings. */
export function Account({ snap, onMessage, onPremium, onYear, onWeek, onMonth, onHome }: {
  snap: Snapshot; onMessage: (m: string) => void; onPremium: () => void; onYear: (y: string) => void; onWeek: (mon: string) => void; onMonth: () => void; onHome: () => void
}) {
  const { today } = useToday()
  const [busy, setBusy] = useState(false)
  const [recovery, setRecovery] = useState<string | null>(null)

  /** Runs a server call; shows its error, if any. */
  const call: Call = (work) => {
    if (busy) return
    setBusy(true)
    work()
      .catch((e: unknown) => onMessage(e instanceof ApiError ? e.message : somethingWrong()))
      .finally(() => setBusy(false))
  }

  /** Signed in (register, login or reset): keep the token, show a new recovery code if there is one, then sync. */
  const signedIn = async (s: Session, ok: string) => {
    store.signedIn(s.token, s.user, seed)
    if (s.recoveryCode) setRecovery(s.recoveryCode)
    const r = await engine.sync()
    onMessage(r.problem ?? ok)
  }

  return (
    <div className="screen">
      <header className="screen-head">
        <h1>{L('Account', 'Akaunti')}</h1>
      </header>
      {snap.meta.sample ? (
        <TestDataCard snap={snap} onMessage={onMessage} />
      ) : snap.meta.token == null ? (
        <SignIn onSignedIn={signedIn} />
      ) : (
        <SignedIn snap={snap} busy={busy} call={call} onMessage={onMessage} onRecovery={setRecovery} />
      )}
      <Settings snap={snap} />
      <PlanCard onPlans={onPremium} />
      {/* Last week, this month and any year's review, from here as well as Home */}
      <Summaries snap={snap} today={today} years={3} onWeek={onWeek} onMonth={onMonth} onYear={onYear} />
      {showIPhoneSteps() && <IPhoneInstall />}
      <Reminders />
      <YourData snap={snap} onMessage={onMessage} />
      {snap.meta.token == null && !snap.meta.sample && <StartAgain onMessage={onMessage} onHome={onHome} />}
      {recovery != null && <RecoverySheet code={recovery} onDone={() => setRecovery(null)} />}
    </div>
  )
}

type OnSignedIn = (s: Session, ok: string) => Promise<void>

function SignIn({ onSignedIn }: { onSignedIn: OnSignedIn }) {
  const [mode, setMode] = useState<'signin' | 'register' | 'forgot'>('signin')
  const [username, setUsername] = useState('')

  return (
    <Card>
      <SectionTitle>{L('Back up and sync', 'Hifadhi nakala na usawazishe')}</SectionTitle>
      <Muted>
        {L(
          'Sign in to keep your budget safe and use it on your phone and computer.',
          'Ingia ili bajeti yako iwe salama na uitumie kwenye simu na kompyuta.',
        )}
      </Muted>
      {!api.configured ? (
        <Muted>{L('Cloud sync isn’t set up in this version of the app.', 'Usawazishaji haujawekwa kwenye toleo hili la programu.')}</Muted>
      ) : mode === 'forgot' ? (
        <Forgot username={username} onUsername={setUsername} onBack={() => setMode('signin')} onSignedIn={onSignedIn} />
      ) : (
        <>
          <div className="seg" role="group" aria-label={L('Sign in or create an account', 'Ingia au fungua akaunti')}>
            <button type="button" className={mode === 'signin' ? 'on' : ''} aria-pressed={mode === 'signin'} onClick={() => setMode('signin')}>
              {L('Sign in', 'Ingia')}
            </button>
            <button type="button" className={mode === 'register' ? 'on' : ''} aria-pressed={mode === 'register'} onClick={() => setMode('register')}>
              {L('Create account', 'Fungua akaunti')}
            </button>
          </div>
          {mode === 'signin' ? (
            <Login key="signin" username={username} onUsername={setUsername} onForgot={() => setMode('forgot')} onSignedIn={onSignedIn} />
          ) : (
            <Register key="register" username={username} onUsername={setUsername} onSignedIn={onSignedIn} />
          )}
        </>
      )}
    </Card>
  )
}

type NameProps = { username: string; onUsername: (u: string) => void; onSignedIn: OnSignedIn }

const UsernameField = ({ value, onChange, error, hint }: { value: string; onChange: (u: string) => void; error?: string; hint?: string }) => (
  <TextField label={L('Username', 'Jina la mtumiaji')} value={value} onChange={onChange} maxLength={30} autoComplete="username" error={error} hint={hint} />
)

function Login({ username, onUsername, onForgot, onSignedIn }: NameProps & { onForgot: () => void }) {
  const [password, setPassword] = useState('')
  const f = useForm(['username', 'password'])

  return (
    <form
      className="form"
      onSubmit={(e) => {
        e.preventDefault()
        if (!username.trim() || !password) return
        f.run(async () => onSignedIn(await api.login(normaliseUsername(username), password), L('Signed in. Your budget is synced.', 'Umeingia. Bajeti yako imesawazishwa.')))
      }}
    >
      <UsernameField value={username} onChange={onUsername} error={f.errors.username} />
      <TextField label={L('Password', 'Nenosiri')} type="password" value={password} onChange={setPassword} maxLength={128} autoComplete="current-password" error={f.errors.password} />
      <Problem text={f.problem} />
      <div className="actions start">
        <button type="submit" className="btn" disabled={f.busy || !username.trim() || !password}>
          {f.busy ? L('Signing in…', 'Inaingia…') : L('Sign in', 'Ingia')}
        </button>
        <button type="button" className="link" onClick={onForgot}>
          {L('Forgot password?', 'Umesahau nenosiri?')}
        </button>
      </div>
    </form>
  )
}

function Register({ username, onUsername, onSignedIn }: NameProps) {
  const [password, setPassword] = useState('')
  const [again, setAgain] = useState('')
  const [terms, setTerms] = useState(false)
  const [storage, setStorage] = useState(false)
  const f = useForm(['username', 'password'])

  return (
    <form
      className="form"
      onSubmit={(e) => {
        e.preventDefault()
        const u = usernameProblem(username)
        const p = passwordProblems(password, again)
        const found: Errors = {}
        if (u) found.username = u
        if (p.password) found.password = p.password
        if (p.again) found.again = p.again
        if (f.invalid(found)) return
        f.run(async () => onSignedIn(await api.register(normaliseUsername(username), password), L('Account created. Your budget is backed up.', 'Akaunti imefunguliwa. Bajeti yako imehifadhiwa.')))
      }}
    >
      <UsernameField value={username} onChange={onUsername} error={f.errors.username}
        hint={L('3 to 30 letters or numbers; . and _ are fine too', 'Herufi au namba 3 hadi 30; . na _ zinaruhusiwa')} />
      <TextField label={L('Password', 'Nenosiri')} type="password" value={password} onChange={setPassword} maxLength={128} autoComplete="new-password"
        error={f.errors.password} hint={L('At least 8 characters', 'Angalau herufi 8')} />
      <TextField label={L('Password again', 'Nenosiri tena')} type="password" value={again} onChange={setAgain} maxLength={128} autoComplete="new-password" error={f.errors.again} />
      {/* What an account stores, said before it's made, and the two things to agree to. Neither box starts ticked. */}
      <Muted>
        {L(
          "An account keeps your budget, username and device names on MySalio's server, to back them up and sync your devices. You can delete them at any time.",
          'Akaunti huhifadhi bajeti yako, jina la mtumiaji na majina ya vifaa vyako kwenye seva ya MySalio, ili kuweka nakala na kusawazisha vifaa vyako. Unaweza kuvifuta wakati wowote.',
        )}
      </Muted>
      <LegalLinks />
      <label className="check">
        <input type="checkbox" checked={terms} onChange={(e) => setTerms(e.target.checked)} />
        <span>{L("I'm 18 or older and I accept the Terms of Service.", 'Nina umri wa miaka 18 au zaidi na ninakubali Masharti ya Huduma.')}</span>
      </label>
      <label className="check">
        <input type="checkbox" checked={storage} onChange={(e) => setStorage(e.target.checked)} />
        <span>
          {L(
            'I agree to MySalio storing my budget as the Privacy Policy says, including on servers outside Kenya.',
            'Ninakubali MySalio ihifadhi bajeti yangu kama Sera ya Faragha inavyosema, pamoja na kwenye seva zilizo nje ya Kenya.',
          )}
        </span>
      </label>
      <Problem text={f.problem} />
      <div className="actions start">
        <button type="submit" className="btn" disabled={f.busy || !username.trim() || !password || !again || !terms || !storage}>
          {f.busy ? L('Creating…', 'Inafungua…') : L('Create account', 'Fungua akaunti')}
        </button>
      </div>
    </form>
  )
}

/** Step 1: the username, and a code goes to the account's phones. Step 2: that code (or the recovery code) and a new password. */
function Forgot({ username, onUsername, onBack, onSignedIn }: NameProps & { onBack: () => void }) {
  const [step, setStep] = useState<'ask' | 'reset'>('ask')
  const [sent, setSent] = useState<string | null>(null)
  const [useRecovery, setUseRecovery] = useState(false)
  const [code, setCode] = useState('')
  const [recovery, setRecovery] = useState('')
  const [password, setPassword] = useState('')
  const [again, setAgain] = useState('')
  const f = useForm(['username', 'code', 'recovery_code', 'new_password'])
  const name = normaliseUsername(username)

  const send = () =>
    f.run(async () => {
      const message = await api.forgot(name)
      setSent(
        message ??
          L(
            'If this account has a phone signed in, a 6-digit code is on its way as a notification. No phone? Use your recovery code.',
            'Ikiwa akaunti hii ina simu iliyoingia, msimbo wa tarakimu 6 unakuja kama arifa. Huna simu? Tumia msimbo wako wa kurejesha.',
          ),
      )
      setStep('reset')
    })

  if (step === 'ask') {
    return (
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          if (name) send()
        }}
      >
        <SectionTitle>{L('Forgot your password?', 'Umesahau nenosiri lako?')}</SectionTitle>
        <Muted>
          {L(
            'We’ll send a code to your phone where you’re signed in to MySalio. Or use the recovery code you saved.',
            'Tutatuma msimbo kwa simu yako uliyoingia kwenye MySalio. Au tumia msimbo wa kurejesha uliouhifadhi.',
          )}
        </Muted>
        <UsernameField value={username} onChange={onUsername} error={f.errors.username} />
        <Problem text={f.problem} />
        <div className="actions start">
          <button type="submit" className="btn" disabled={f.busy || !name}>
            {f.busy ? L('Sending…', 'Inatuma…') : L('Send code to my phone', 'Tuma msimbo kwa simu yangu')}
          </button>
          <button
            type="button"
            className="btn ghost"
            disabled={!name}
            onClick={() => {
              setUseRecovery(true)
              setSent(null)
              setStep('reset')
            }}
          >
            {L('I have my recovery code', 'Nina msimbo wa kurejesha')}
          </button>
        </div>
        <button type="button" className="link" onClick={onBack}>
          {L('Back to sign in', 'Rudi kuingia')}
        </button>
      </form>
    )
  }

  return (
    <form
      className="form"
      onSubmit={(e) => {
        e.preventDefault()
        const found: Errors = {}
        if (useRecovery && !isRecoveryCode(recovery)) found.recovery_code = L('A recovery code has 16 letters and numbers.', 'Msimbo wa kurejesha una herufi na namba 16.')
        if (!useRecovery && code.length !== 6) found.code = L('Enter the 6-digit code.', 'Weka msimbo wa tarakimu 6.')
        const p = passwordProblems(password, again)
        if (p.password) found.new_password = p.password
        if (p.again) found.again = p.again
        if (f.invalid(found)) return
        f.run(async () => {
          const proof = useRecovery ? { recoveryCode: formatRecoveryCode(recovery) } : { code }
          await onSignedIn(await api.reset(name, proof, password), L('Password changed. You’re signed in.', 'Nenosiri limebadilishwa. Umeingia.'))
        })
      }}
    >
      <SectionTitle>{L(`New password for ${name}`, `Nenosiri jipya la ${name}`)}</SectionTitle>
      {sent && !useRecovery && <Muted>{sent}</Muted>}
      {useRecovery ? (
        <TextField label={L('Recovery code', 'Msimbo wa kurejesha')} value={recovery} onChange={(t) => setRecovery(t.toUpperCase().slice(0, 24))}
          maxLength={24} autoComplete="off" error={f.errors.recovery_code} hint={L('e.g. ABCD-EFGH-JKLM-NPQR', 'mf. ABCD-EFGH-JKLM-NPQR')} />
      ) : (
        <TextField label={L('Code from the notification', 'Msimbo kutoka kwenye arifa')} value={code} onChange={(t) => setCode(resetCode(t))}
          inputMode="numeric" maxLength={6} autoComplete="one-time-code" error={f.errors.code} />
      )}
      <button
        type="button"
        className="link"
        onClick={() => {
          setUseRecovery(!useRecovery)
          f.invalid({})
        }}
      >
        {useRecovery ? L('Use the code from my phone instead', 'Tumia msimbo kutoka kwa simu yangu badala yake') : L('Use my recovery code instead', 'Tumia msimbo wangu wa kurejesha badala yake')}
      </button>
      <TextField label={L('New password', 'Nenosiri jipya')} type="password" value={password} onChange={setPassword} maxLength={128} autoComplete="new-password"
        error={f.errors.new_password} hint={L('At least 8 characters', 'Angalau herufi 8')} />
      <TextField label={L('New password again', 'Nenosiri jipya tena')} type="password" value={again} onChange={setAgain} maxLength={128} autoComplete="new-password" error={f.errors.again} />
      {/* no username field on this step: its error shows with the rest */}
      <Problem text={[f.errors.username, f.problem].filter(Boolean).join(' ') || null} />
      <div className="actions start">
        <button type="submit" className="btn" disabled={f.busy || !password || !again || (useRecovery ? !recovery.trim() : code.length !== 6)}>
          {f.busy ? L('Checking…', 'Inakagua…') : L('Set new password', 'Weka nenosiri jipya')}
        </button>
        {!useRecovery && (
          <button type="button" className="btn ghost" disabled={f.busy} onClick={send}>
            {L('Send a new code', 'Tuma msimbo mpya')}
          </button>
        )}
      </div>
      <button
        type="button"
        className="link"
        onClick={() => {
          setStep('ask')
          f.invalid({})
        }}
      >
        {L('Back', 'Rudi')}
      </button>
    </form>
  )
}

/** Shows a new recovery code once. Only "I've saved it" closes it, so it can't be lost by a stray tap. */
function RecoverySheet({ code, onDone }: { code: string; onDone: () => void }) {
  const [copied, setCopied] = useState<boolean | null>(null)
  const shown = formatRecoveryCode(code)

  return (
    <Sheet title={L('Your recovery code', 'Msimbo wako wa kurejesha')} onClose={onDone} locked>
      <p className="recovery-code" translate="no">
        {shown}
      </p>
      <p>
        {L(
          'Write this code down or take a screenshot, and keep it somewhere safe. If you forget your password and no phone is signed in to your account, this code is the only way back in. You will not see it again.',
          'Andika msimbo huu au piga picha ya skrini, na uuweke mahali salama. Ukisahau nenosiri lako na hakuna simu iliyoingia kwenye akaunti yako, msimbo huu ndiyo njia pekee ya kurudi. Hutauona tena.',
        )}
      </p>
      {copied === false && <p className="form-error" role="alert">{L('Couldn’t copy. Please write it down.', 'Imeshindwa kunakili. Tafadhali uandike.')}</p>}
      <div className="actions">
        <button
          type="button"
          className="btn ghost"
          onClick={() => {
            const clip = typeof navigator !== 'undefined' ? navigator.clipboard : undefined
            if (!clip) return setCopied(false)
            clip.writeText(shown).then(
              () => setCopied(true),
              () => setCopied(false),
            )
          }}
        >
          <span role="status">{copied ? L('Copied', 'Imenakiliwa') : L('Copy', 'Nakili')}</span>
        </button>
        <button type="button" className="btn" onClick={onDone}>
          {L('I’ve saved it', 'Nimeuhifadhi')}
        </button>
      </div>
    </Sheet>
  )
}

function SignedIn({ snap, busy, call, onMessage, onRecovery }: {
  snap: Snapshot
  busy: boolean
  call: Call
  onMessage: (m: string) => void
  onRecovery: (code: string) => void
}) {
  const [confirmSignOut, setConfirmSignOut] = useState(false)
  const [sheet, setSheet] = useState<'password' | 'recovery' | 'delete' | null>(null)
  const waiting = unsynced(snap)
  const last = snap.meta.lastSyncAt
  const name = ownerName(snap.meta) ?? ''
  const hasPassword = snap.meta.username != null

  return (
    <Card>
      <SectionTitle>{L(`Signed in as ${name}`, `Umeingia kama ${name}`)}</SectionTitle>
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
      {hasPassword && (
        <div className="actions start">
          <button type="button" className="link" onClick={() => setSheet('password')}>
            {L('Change password', 'Badilisha nenosiri')}
          </button>
          <button type="button" className="link" onClick={() => setSheet('recovery')}>
            {L('New recovery code', 'Msimbo mpya wa kurejesha')}
          </button>
        </div>
      )}
      <button type="button" className="link danger" onClick={() => setSheet('delete')}>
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
              // Offline: the sign-out is sent again later, so the old sign-in doesn't stay valid on the server
              const sent = token ? await logout(token) : true
              store.wipe(seed())
              onMessage(
                sent
                  ? L('Signed out', 'Umetoka')
                  : L("Signed out. We'll tell the server when you're back online.", 'Umetoka. Tutaiarifu seva ukirudi mtandaoni.'),
              )
            })
          }
          onClose={() => setConfirmSignOut(false)}
        />
      )}

      {sheet === 'password' && (
        <ChangePassword
          token={snap.meta.token!}
          onClose={() => setSheet(null)}
          onDone={() => {
            setSheet(null)
            onMessage(L('Password changed. Your other devices were signed out.', 'Nenosiri limebadilishwa. Vifaa vyako vingine vimetolewa.'))
          }}
        />
      )}
      {sheet === 'recovery' && (
        <NewRecoveryCode
          token={snap.meta.token!}
          onClose={() => setSheet(null)}
          onDone={(code) => {
            setSheet(null)
            onRecovery(code)
          }}
        />
      )}
      {sheet === 'delete' && (
        <DeleteAccount
          snap={snap}
          onClose={() => setSheet(null)}
          onDone={() => {
            store.wipe(seed())
            setSheet(null)
            onMessage(L('Your account and its data have been deleted.', 'Akaunti yako na data yake zimefutwa.'))
          }}
        />
      )}
    </Card>
  )
}

function SheetButtons({ busy, label, disabled, onClose, danger }: { busy: boolean; label: string; disabled: boolean; onClose: () => void; danger?: boolean }) {
  return (
    <div className="actions">
      <button type="button" className="btn ghost" onClick={onClose}>
        {L('Cancel', 'Ghairi')}
      </button>
      <button type="submit" className={`btn ${danger ? 'danger' : ''}`} disabled={busy || disabled}>
        {busy ? L('Checking…', 'Inakagua…') : label}
      </button>
    </div>
  )
}

function ChangePassword({ token, onClose, onDone }: { token: string; onClose: () => void; onDone: () => void }) {
  const [current, setCurrent] = useState('')
  const [password, setPassword] = useState('')
  const [again, setAgain] = useState('')
  const f = useForm(['current_password', 'new_password'])

  return (
    <Sheet title={L('Change password', 'Badilisha nenosiri')} onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          const p = passwordProblems(password, again)
          const found: Errors = {}
          if (p.password) found.new_password = p.password
          if (p.again) found.again = p.again
          if (f.invalid(found)) return
          f.run(async () => {
            await api.changePassword(token, current, password)
            onDone()
          })
        }}
      >
        <TextField label={L('Current password', 'Nenosiri la sasa')} type="password" value={current} onChange={setCurrent} maxLength={128} autoComplete="current-password" error={f.errors.current_password} />
        <TextField label={L('New password', 'Nenosiri jipya')} type="password" value={password} onChange={setPassword} maxLength={128} autoComplete="new-password"
          error={f.errors.new_password} hint={L('At least 8 characters', 'Angalau herufi 8')} />
        <TextField label={L('New password again', 'Nenosiri jipya tena')} type="password" value={again} onChange={setAgain} maxLength={128} autoComplete="new-password" error={f.errors.again} />
        <Muted>{L('Your other devices will be signed out.', 'Vifaa vyako vingine vitatolewa.')}</Muted>
        <Problem text={f.problem} />
        <SheetButtons busy={f.busy} label={L('Change password', 'Badilisha nenosiri')} disabled={!current || !password || !again} onClose={onClose} />
      </form>
    </Sheet>
  )
}

function NewRecoveryCode({ token, onClose, onDone }: { token: string; onClose: () => void; onDone: (code: string) => void }) {
  const [current, setCurrent] = useState('')
  const f = useForm(['current_password'])

  return (
    <Sheet title={L('New recovery code', 'Msimbo mpya wa kurejesha')} onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          if (!current) return
          f.run(async () => onDone(await api.newRecoveryCode(token, current)))
        }}
      >
        <Muted>
          {L(
            'You’ll get a new code to write down. Your old recovery code will stop working.',
            'Utapata msimbo mpya wa kuandika. Msimbo wako wa zamani wa kurejesha utaacha kufanya kazi.',
          )}
        </Muted>
        <TextField label={L('Current password', 'Nenosiri la sasa')} type="password" value={current} onChange={setCurrent} maxLength={128} autoComplete="current-password" error={f.errors.current_password} />
        <Problem text={f.problem} />
        <SheetButtons busy={f.busy} label={L('Get new code', 'Pata msimbo mpya')} disabled={!current} onClose={onClose} />
      </form>
    </Sheet>
  )
}

/** Confirmed by typing the username, or the phone number for old phone accounts. */
function DeleteAccount({ snap, onClose, onDone }: { snap: Snapshot; onClose: () => void; onDone: () => void }) {
  const [typed, setTyped] = useState('')
  const f = useForm(['confirm'])
  const username = snap.meta.username
  const ok = username != null ? normaliseUsername(typed) === username.toLowerCase() : typed.replace(/\D/g, '').length >= 9

  return (
    <Sheet title={L('Delete your account?', 'Ufute akaunti yako?')} onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          if (!ok) return
          f.run(async () => {
            await api.deleteAccount(snap.meta.token!, username != null ? normaliseUsername(typed) : typed)
            onDone()
          })
        }}
      >
        <p>
          {L(
            'This deletes your account and every budget, purchase and goal in it, and the copy in this browser. It can’t be undone. Other devices you’re signed in on keep their own copy: uninstall the app there, or clear its data, to remove it.',
            'Hii inafuta akaunti yako na kila bajeti, ununuzi na lengo ndani yake, pamoja na nakala iliyo kwenye kivinjari hiki. Haiwezi kutenduliwa. Vifaa vingine ulivyoingia navyo hubaki na nakala yao: ondoa programu huko, au futa data yake, ili kuiondoa.',
          )}
        </p>
        {username != null ? (
          <TextField label={L(`Type your username (${username}) to confirm`, `Andika jina lako la mtumiaji (${username}) kuthibitisha`)} value={typed}
            onChange={setTyped} maxLength={30} autoComplete="off" error={f.errors.confirm} />
        ) : (
          <TextField label={L('Type your phone number to confirm', 'Andika namba yako ya simu kuthibitisha')} value={typed}
            onChange={(t) => setTyped(t.slice(0, 20))} inputMode="tel" error={f.errors.confirm} />
        )}
        <Problem text={f.problem} />
        <SheetButtons busy={f.busy} label={L('Delete everything', 'Futa kila kitu')} disabled={!ok} onClose={onClose} danger />
      </form>
    </Sheet>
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
          <span aria-live="polite">{monthStarts(startDay)}</span>
          <small>{L('Usually your payday', 'Kwa kawaida siku ya mshahara')}</small>
        </div>
        <button type="button" className="icon" aria-label={L('Month starts a day earlier', 'Mwezi uanze siku moja mapema')} disabled={startDay <= 1} onClick={() => store.setSetting('start_day', startDay - 1)}>
          ‹
        </button>
        <button type="button" className="icon" aria-label={L('Month starts a day later', 'Mwezi uanze siku moja baadaye')} disabled={startDay >= 28} onClick={() => store.setSetting('start_day', startDay + 1)}>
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

/** The privacy policy and terms, in the app's language, in a new tab. */
const LegalLinks = () => (
  <div className="actions start">
    <a className="link" href={legalUrl('privacy')} target="_blank" rel="noopener">{L('Privacy Policy', 'Sera ya Faragha')}</a>
    <a className="link" href={legalUrl('terms')} target="_blank" rel="noopener">{L('Terms of Service', 'Masharti ya Huduma')}</a>
  </div>
)

/** A copy of everything in this browser, to keep; and the privacy policy and terms. */
function YourData({ snap, onMessage }: { snap: Snapshot; onMessage: (m: string) => void }) {
  const { today } = useToday()
  const download = () => {
    const url = URL.createObjectURL(new Blob([dataFile(snap, new Date())], { type: 'application/json' }))
    const a = document.createElement('a')
    a.href = url
    a.download = `mysalio-data-${today}.json`
    a.click()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
    onMessage(L('Your data is downloading', 'Data yako inapakuliwa'))
  }
  return (
    <Card>
      <SectionTitle>{L('Your data', 'Data yako')}</SectionTitle>
      <Muted>
        {L(
          'Save a copy of your whole budget as a file. It is for your own records: MySalio on the web can’t load it back in.',
          'Hifadhi nakala ya bajeti yako yote kama faili. Ni ya kumbukumbu zako: MySalio ya wavuti haiwezi kuirudisha ndani.',
        )}
      </Muted>
      <div className="actions start">
        <button type="button" className="btn ghost" onClick={download}>{L('Download my data', 'Pakua data yangu')}</button>
      </div>
      <LegalLinks />
      <a className="link" href={LICENCES_URL} target="_blank" rel="noopener">{L('Licences', 'Leseni')}</a>
      <Muted>
        {L(
          "MySalio isn't connected with or approved by Safaricom or any bank. M-Pesa, Fuliza, M-Shwari and other names belong to their owners.",
          'MySalio haihusiani na Safaricom wala benki yoyote, na haijaidhinishwa nazo. M-Pesa, Fuliza, M-Shwari na majina mengine ni mali ya wamiliki wake.',
        )}
      </Muted>
    </Card>
  )
}

/** Erases this browser's own budget and goes back to the empty first screen. Test data has its own button. */
function StartAgain({ onMessage, onHome }: { onMessage: (m: string) => void; onHome: () => void }) {
  const [confirm, setConfirm] = useState(false)
  return (
    <Card>
      <SectionTitle>{L('Start again', 'Anza upya')}</SectionTitle>
      <Muted>{L('Erase everything in this browser and go back to an empty MySalio.', 'Futa kila kitu kwenye kivinjari hiki na urudi kwenye MySalio tupu.')}</Muted>
      <div className="actions start">
        <button type="button" className="btn danger" onClick={() => setConfirm(true)}>{L('Erase all my data', 'Futa data yangu yote')}</button>
      </div>
      {confirm && (
        <Confirm
          title={L('Erase all your data?', 'Futa data yako yote?')}
          text={L("All budgets, purchases, goals and settings in this browser are deleted. This can't be undone.", 'Bajeti, manunuzi, malengo na mipangilio yote kwenye kivinjari hiki itafutwa. Hili haliwezi kutenduliwa.')}
          confirm={L('Erase everything', 'Futa kila kitu')}
          danger
          onConfirm={() => {
            if (!store.startAgain(seed())) return
            onHome()
            onMessage(L('All data erased. You can start again.', 'Data yote imefutwa. Unaweza kuanza upya.'))
          }}
          onClose={() => setConfirm(false)}
        />
      )}
    </Card>
  )
}

/** iPhones never offer to install a web app, so say how. Only on an iPhone or iPad, in a browser tab. */
function IPhoneInstall() {
  return (
    <Card>
      <SectionTitle>{L('Put MySalio on your iPhone', 'Weka MySalio kwenye iPhone yako')}</SectionTitle>
      <ol className="install-steps">
        <li>{L('In Safari, tap the Share button (the square with an arrow).', 'Kwenye Safari, gusa kitufe cha Kushiriki (mraba wenye mshale).')}</li>
        <li>{L('Choose "Add to Home Screen", then "Add".', 'Chagua "Add to Home Screen", kisha "Add".')}</li>
      </ol>
      <Muted>
        {L(
          'MySalio then opens full-screen from its own icon, works offline, and can show your morning reminders.',
          'MySalio itafunguka skrini nzima kutoka kwa alama yake, itafanya kazi bila mtandao, na itaweza kukuonyesha vikumbusho vya asubuhi.',
        )}
      </Muted>
    </Card>
  )
}

/** The morning reminders, on this device. */
function Reminders() {
  const p = useReminderPrefs()
  const [allowed, setAllowed] = useState<Permission>(permission())
  const [said, setSaid] = useState<string | null>(null)
  const on = p.daily || p.bills
  const ask = () => void askPermission().then(setAllowed)
  const toggle = (key: 'daily' | 'bills', title: string, sub: string) => (
    <label className="switch-row">
      <span>
        {title}
        <small>{sub}</small>
      </span>
      <input
        type="checkbox"
        role="switch"
        checked={p[key]}
        onChange={(e) => {
          setReminders({ [key]: e.target.checked })
          if (e.target.checked && allowed === 'default') ask()
        }}
      />
    </label>
  )
  return (
    <Card>
      <SectionTitle>{L('Reminders', 'Vikumbusho')}</SectionTitle>
      <Muted>
        {L(
          'Each morning while MySalio is open in a tab or on your home screen, or the first time you open it after that. Worked out on this device; nothing is sent anywhere.',
          'Kila asubuhi MySalio ikiwa wazi kwenye kichupo au skrini ya mwanzo, au mara ya kwanza unapoifungua baada ya hapo. Zinakokotolewa kwenye kifaa hiki; hakuna kinachotumwa popote.',
        )}
      </Muted>
      {toggle('daily', L('Safe to spend today', 'Salama kutumia leo'), L("Today's number, and a nudge on payday", 'Namba ya leo, na ukumbusho siku ya mshahara'))}
      {toggle('bills', L('Bills due', 'Bili zinazokaribia'), L('Unpaid bills due today or tomorrow', 'Bili ambazo hazijalipwa za leo au kesho'))}
      {on && (
        <>
          <div className="field">
            <span id="remind-at">{L('From', 'Kuanzia saa')}</span>
            <div className="seg small" role="group" aria-labelledby="remind-at">
              {HOURS.map((h) => (
                <button key={h} type="button" className={p.hour === h ? 'on' : ''} aria-pressed={p.hour === h} onClick={() => setReminders({ hour: h })}>
                  {h}:00
                </button>
              ))}
            </div>
          </div>
          {allowed === 'default' && (
            <button type="button" className="btn" onClick={ask}>
              {L('Allow notifications', 'Ruhusu arifa')}
            </button>
          )}
          {allowed === 'denied' && (
            <Muted>{L("Notifications are blocked for MySalio. Allow them in the browser's site settings (the icon left of the address).", 'Arifa zimezuiwa kwa MySalio. Ziruhusu kwenye mipangilio ya tovuti ya kivinjari (alama iliyo kushoto ya anwani).')}</Muted>
          )}
          {allowed === 'unsupported' && (
            <Muted>{L('This browser can only show reminders on a secure (https) address. They will work once MySalio is online.', 'Kivinjari hiki kinaonyesha vikumbusho kwenye anwani salama (https) pekee. Vitafanya kazi MySalio ikiwa mtandaoni.')}</Muted>
          )}
          {allowed === 'granted' && (
            <button
              type="button"
              className="link"
              onClick={() =>
                void showNow().then((n) =>
                  setSaid(n === 0 ? L('Nothing to remind you of today.', 'Hakuna cha kukumbusha leo.') : L('Sent: look at your notifications.', 'Imetumwa: angalia arifa zako.')),
                )
              }
            >
              {L("Show today's reminders now", 'Onyesha vikumbusho vya leo sasa')}
            </button>
          )}
          <div role="status">{said && <Muted>{said}</Muted>}</div>
        </>
      )}
    </Card>
  )
}