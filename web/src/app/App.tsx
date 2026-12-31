import { useEffect, useRef, useState } from 'react'
import { AddSpending } from '../screens/AddSpending'
import { Account } from '../screens/Account'
import { Budget } from '../screens/Budget'
import { Home } from '../screens/Home'
import { Insights } from '../screens/Insights'
import { Records } from '../screens/Records'
import { Setup } from '../screens/Setup'
import { Coach } from '../screens/Coach'
import { Locked, PremiumSheet } from '../screens/Premium'
import { Goals } from '../screens/Goals'
import { YearSheet } from '../screens/Year'
import { WeekSheet } from '../screens/Week'
import { usePlan, type Perk } from './premium'
import { setting, unsynced } from '../data/store'
import { L, setLang } from './lang'
import { useReminders } from './reminders'
import { engine, useSaveFailed, useSnapshot, useToday } from './services'

type Tab = 'home' | 'records' | 'insights' | 'budget' | 'account'

const TABS: { id: Tab; label: () => string; icon: string }[] = [
  { id: 'home', label: () => L('Home', 'Nyumbani'), icon: 'M3 11 12 4l9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z' },
  { id: 'records', label: () => L('Records', 'Rekodi'), icon: 'M5 4h14v16H5zM8 8h8M8 12h8M8 16h5' },
  { id: 'insights', label: () => L('Insights', 'Uchambuzi'), icon: 'M4 20V10M10 20V4M16 20v-7M22 20H2' },
  { id: 'budget', label: () => L('Budget', 'Bajeti'), icon: 'M3 7h18v13H3zM3 7l2.5-3h13L21 7M16 13.5h2' },
  { id: 'account', label: () => L('Account', 'Akaunti'), icon: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0' },
]

export function App() {
  const snap = useSnapshot()
  // The language setting, before any screen draws
  setLang(setting(snap, 'lang') === 'sw')
  const { today, yesterday } = useToday()
  const [tab, setTab] = useState<Tab>('home')
  const [adding, setAdding] = useState(false)
  const [setup, setSetup] = useState(false)
  const [coachOpen, setCoachOpen] = useState(false)
  const [perk, setPerk] = useState<Perk | null>(null)
  const { premium } = usePlan()
  const saveFailed = useSaveFailed()
  // Savings goals: the list, a goal (id) or a new one (null); and a year's review
  const [goals, setGoals] = useState<{ id?: string | null } | null>(null)
  const [yearOpen, setYearOpen] = useState<string | null>(null)
  const openGoals = (id?: string | null) => (premium ? setGoals(id === undefined ? {} : { id }) : setPerk('GOALS'))
  const openYear = (y: string) => (premium ? setYearOpen(y) : setPerk('YEAR'))
  // Summaries: a week's review (free, as on Android) and this month's summary (in Insights, Premium)
  const [weekOpen, setWeekOpen] = useState<string | null>(null)
  const [monthSummary, setMonthSummary] = useState(false)
  const openMonth = () => {
    if (!premium) return setPerk('INSIGHTS')
    setMonthSummary(true)
    setTab('insights')
  }
  const goTab = (t: Tab) => {
    setMonthSummary(false)
    setTab(t)
  }
  const [toast, setToast] = useState<string | null>(null)
  const signedIn = snap.meta.token != null
  // Morning reminders (Safe to spend, bills due), once a day while MySalio is open
  useReminders()

  useEffect(() => {
    if (!toast) return
    const id = setTimeout(() => setToast(null), 3500)
    return () => clearTimeout(id)
  }, [toast])

  // Signed in: sync a couple of seconds after each change, when the app comes back into view, and when back online
  // Only when there's something to send (or on opening): a sync that only took others' changes doesn't start another,
  // so two open tabs don't keep waking each other through the shared storage
  const first = useRef(true)
  const pending = unsynced(snap)
  useEffect(() => {
    if (!signedIn || (!first.current && pending === 0)) return
    const delay = first.current ? 0 : 2000
    first.current = false
    const id = setTimeout(() => void engine.sync().catch(() => undefined), delay)
    return () => clearTimeout(id)
  }, [snap.data, signedIn, pending])
  useEffect(() => {
    if (!signedIn) return
    const go = () => {
      if (document.visibilityState === 'visible') void engine.sync().catch(() => undefined)
    }
    document.addEventListener('visibilitychange', go)
    window.addEventListener('online', go)
    return () => {
      document.removeEventListener('visibilitychange', go)
      window.removeEventListener('online', go)
    }
  }, [signedIn])

  return (
    <div className="app">
      <main>
        {saveFailed && (
          <p className="save-warning" role="alert">
            {L("Your changes can't be saved in this browser (its storage is full or blocked). Keep this tab open, sign in to sync, or free some space.",
              'Mabadiliko yako hayawezi kuhifadhiwa kwenye kivinjari hiki (hifadhi imejaa au imezuiwa). Acha kichupo hiki wazi, ingia ili kusawazisha, au toa nafasi.')}
          </p>
        )}
        {tab === 'home' && <Home snap={snap} today={today} onPlan={() => setTab('budget')} onSetup={() => setSetup(true)} onCoach={() => setCoachOpen(true)} onPremium={setPerk} onGoals={openGoals} onYear={openYear} onWeek={setWeekOpen} onMonth={openMonth} onMessage={setToast} />}
        {tab === 'records' && <Records snap={snap} today={today} yesterday={yesterday} onPremium={() => setPerk('HISTORY')} />}
        {tab === 'insights' && (premium ? <Insights snap={snap} today={today} yesterday={yesterday} onGo={goTab} startSummary={monthSummary} /> : <Locked perk="INSIGHTS" onPlans={() => setPerk('INSIGHTS')} />)}
        {tab === 'budget' && <Budget snap={snap} today={today} onGoals={() => openGoals()} />}
        {tab === 'account' && <Account snap={snap} onMessage={setToast} onPremium={() => setPerk('PLAN')} onYear={openYear} onWeek={setWeekOpen} onMonth={openMonth} onHome={() => goTab('home')} />}
      </main>

      {tab !== 'account' && (
        <button type="button" className="fab" aria-label={L('Add spending', 'Ongeza matumizi')} onClick={() => setAdding(true)}>
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 5v14M5 12h14" />
          </svg>
          <span>{L('Add', 'Ongeza')}</span>
        </button>
      )}

      <nav className="tabs" aria-label="Main">
        {TABS.map((t) => (
          <button key={t.id} type="button" className={tab === t.id ? 'on' : ''} aria-current={tab === t.id ? 'page' : undefined} onClick={() => goTab(t.id)}>
            <span className="pill">
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d={t.icon} />
              </svg>
            </span>
            {t.label()}
          </button>
        ))}
      </nav>

      {adding && (
        <AddSpending
          snap={snap}
          today={today}
          yesterday={yesterday}
          onDone={(m) => {
            setAdding(false)
            setToast(m)
          }}
          onClose={() => setAdding(false)}
        />
      )}

      {setup && (
        <Setup
          snap={snap}
          today={today}
          onDone={(m) => {
            setSetup(false)
            setToast(m)
          }}
          onClose={() => setSetup(false)}
        />
      )}

      {perk && <PremiumSheet perk={perk} onClose={() => setPerk(null)} onMessage={(m) => { setPerk(null); setToast(m) }} />}
      {goals && premium && (
        <Goals snap={snap} today={today} start={goals.id === undefined ? undefined : { id: goals.id }} onMessage={setToast} onClose={() => setGoals(null)} />
      )}
      {weekOpen && <WeekSheet snap={snap} today={today} mon={weekOpen} onClose={() => setWeekOpen(null)} />}
      {yearOpen && premium && <YearSheet snap={snap} today={today} y={yearOpen} onClose={() => setYearOpen(null)} />}
      {coachOpen && premium && (
        <Coach
          snap={snap}
          today={today}
          onGo={(g) => {
            setCoachOpen(false)
            if (g === 'add') setAdding(true)
            else goTab(g)
          }}
          onClose={() => setCoachOpen(false)}
        />
      )}

      <div className="toast" role="status" aria-live="polite">
        {toast && <span key={toast}>{toast}</span>}
      </div>
    </div>
  )
}
