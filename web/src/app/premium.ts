import { useSyncExternalStore } from 'react'
import { tier, trialDaysLeft, trialEnds, type Tier } from '../data/plan'
import { L } from './lang'

/** localStorage can be full or blocked (private modes, embedded pages): a failed write must never stop the app. */
function save(key: string, value: string) {
  try {
    localStorage.setItem(key, value)
  } catch {
    /* kept in memory for this visit */
  }
}

/*
 * The plan as kept in this browser, like the Android app's Device: when the trial started (first use), Premium until,
 * and whether the trial cards were dismissed. "Preview" lets a test build see the app as Trial, Free or Paid; it is
 * never saved and only exists in development, so nobody can switch themselves to Premium.
 */
interface Saved {
  trialStart: number
  until: number | null
  snooze: number
  endSeen: boolean
}

const KEY = 'mysalio.plan'
const listeners = new Set<() => void>()
let saved: Saved = load()
let preview: Tier | null = null
let snapshot = make()

function load(): Saved {
  let s: Partial<Saved> = {}
  try {
    s = JSON.parse(localStorage.getItem(KEY) ?? '{}') as Partial<Saved>
  } catch {
    /* start again */
  }
  const out: Saved = { trialStart: s.trialStart ?? Date.now(), until: s.until ?? null, snooze: s.snooze ?? 0, endSeen: s.endSeen ?? false }
  if (s.trialStart == null) save(KEY, JSON.stringify(out)) // the trial starts on first use
  return out
}

export interface Plan {
  tier: Tier
  realTier: Tier
  premium: boolean
  daysLeft: number
  trialEnds: number
  until: number | null
  snooze: number
  endSeen: boolean
  preview: Tier | null
}

function make(): Plan {
  const now = Date.now()
  const real = tier(saved.trialStart, saved.until, now)
  const t = preview ?? real
  return {
    tier: t, realTier: real, premium: t !== 'FREE', daysLeft: trialDaysLeft(saved.trialStart, now), trialEnds: trialEnds(saved.trialStart),
    until: saved.until, snooze: saved.snooze, endSeen: saved.endSeen, preview,
  }
}

function changed(next?: Partial<Saved>) {
  if (next) {
    saved = { ...saved, ...next }
    save(KEY, JSON.stringify(saved))
  }
  snapshot = make()
  listeners.forEach((l) => l())
}

// The day can roll over into Free while the app is open
setInterval(() => {
  const next = make()
  if (next.tier !== snapshot.tier || next.daysLeft !== snapshot.daysLeft) changed()
}, 60_000)

export const usePlan = (): Plan => useSyncExternalStore((l) => (listeners.add(l), () => listeners.delete(l)), () => snapshot)
export const planNow = (): Plan => snapshot

export const snoozeTrial = (untilMs: number) => changed({ snooze: untilMs })
export const seeTrialEnd = () => changed({ endSeen: true })
export function setPreview(t: Tier | null) {
  preview = t
  changed()
}

/** What each Premium entry point offers, so the sheet speaks to what was tapped. Same words as Android's Perk. */
export type Perk = 'PLAN' | 'INSIGHTS' | 'FORECAST' | 'HISTORY' | 'COACH' | 'GOALS' | 'YEAR'

/** Which year's review was opened or dismissed from Home, so January shows it once. */
export const yearSeen = (): string | null => {
  try {
    return localStorage.getItem('mysalio.yearSeen')
  } catch {
    return null
  }
}
export const seeYear = (y: string) => save('mysalio.yearSeen', y)
/** Which week's review (its Monday) was opened or dismissed from Home, so Monday to Wednesday shows it once. */
export const weekSeen = (): string | null => {
  try {
    return localStorage.getItem('mysalio.weekSeen')
  } catch {
    return null
  }
}
export const seeWeek = (mon: string) => save('mysalio.weekSeen', mon)
export function perkText(p: Perk): { title: string; text: string } {
  switch (p) {
    case 'PLAN':
      return {
        title: L('Get the full picture', 'Pata picha kamili'),
        text: L('Money Coach, Insights, a payday forecast, savings goals, your year in review and every past month, on top of everything that’s free.',
          'Kocha wa Pesa, uchambuzi, utabiri wa mshahara, malengo ya akiba, mwaka wako kwa muhtasari na kila mwezi uliopita, juu ya kila kilicho bure.'),
      }
    case 'INSIGHTS':
      return {
        title: L('See where your money really goes', 'Ona pesa yako inakoenda'),
        text: L('Spending trends, every category against its limit, and how this month compares with the last.',
          'Mwenendo wa matumizi, kila kategoria dhidi ya kikomo chake, na mwezi huu ukilinganishwa na uliopita.'),
      }
    case 'FORECAST':
      return {
        title: L('Know if you’ll make it to payday', 'Jua kama utafika siku ya mshahara'),
        text: L('A forecast from your own spending pace: whether this month’s money lasts until payday, and the daily amount that gets you there.',
          'Utabiri kutokana na kasi yako ya matumizi: kama pesa ya mwezi huu itatosha hadi mshahara, na kiasi cha kila siku kitakachokufikisha.'),
      }
    case 'HISTORY':
      return {
        title: L('Look back at every month', 'Angalia kila mwezi uliopita'),
        text: L('Last month stays free. Premium opens every month before it: what you spent, day by day.',
          'Mwezi uliopita ni bure. Premium hufungua kila mwezi kabla yake: ulichotumia, siku kwa siku.'),
      }
    case 'GOALS':
      return {
        title: L('Save towards what matters', 'Weka akiba kwa yaliyo muhimu'),
        text: L('An emergency fund, school fees, a new phone: set a target and a date, and see each month how close you are and what it takes to get there.',
          'Akiba ya dharura, karo, simu mpya: weka lengo na tarehe, na uone kila mwezi umekaribia kiasi gani na kinachohitajika kufika.'),
      }
    case 'YEAR':
      return {
        title: L('See your whole year', 'Ona mwaka wako wote'),
        text: L('Every month side by side against its plan, what you earned, saved and paid in bills, and where the money went.',
          'Kila mwezi bega kwa bega dhidi ya mpango wake, ulichopata, ulichoweka akiba na ulicholipa kwa bili, na pesa ilikoenda.'),
      }
    case 'COACH':
      return {
        title: L('Your own Money Coach', 'Kocha wako wa Pesa'),
        text: L('Recommendations from how you actually spend: what to try, what it frees up a month, and what’s already working. You decide; nothing changes by itself.',
          'Mapendekezo kutokana na jinsi unavyotumia: cha kujaribu, kinachookoa kwa mwezi, na kinachofanya kazi tayari. Wewe ndiye unaamua; hakuna kinachobadilika chenyewe.'),
      }
  }
}
