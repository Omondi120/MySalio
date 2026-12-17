import { useEffect, useSyncExternalStore } from 'react'
import { localToday } from '../data/budget'
import { billsNote, dailyNote, type Note } from '../data/reminders'
import { store } from './services'

/** localStorage can be full or blocked (private modes, embedded pages): a failed write must never stop the app. */
function save(key: string, value: string) {
  try {
    localStorage.setItem(key, value)
  } catch {
    /* kept in memory for this visit */
  }
}

/*
 * The morning reminders in the browser. A web page can only run while it is open (in a tab, even one in the
 * background, or installed to the home screen), so the reminder comes at the chosen hour if MySalio is open then,
 * or the first time it is opened after that hour, once a day. Kept on this device only, like the Android app.
 * Notifications go through a tiny service worker (public/sw.js), which phones need; nothing is sent anywhere.
 */
export interface ReminderPrefs {
  daily: boolean
  bills: boolean
  hour: number
}

export const HOURS = [6, 7, 8, 9]
const KEY = 'mysalio.reminders'
const LAST = 'mysalio.reminders.last'
const DEFAULTS: ReminderPrefs = { daily: true, bills: true, hour: 7 }

let prefs: ReminderPrefs = load()
const listeners = new Set<() => void>()

function load(): ReminderPrefs {
  try {
    return { ...DEFAULTS, ...(JSON.parse(localStorage.getItem(KEY) ?? '{}') as Partial<ReminderPrefs>) }
  } catch {
    return DEFAULTS
  }
}

export function setReminders(p: Partial<ReminderPrefs>) {
  prefs = { ...prefs, ...p }
  save(KEY, JSON.stringify(prefs))
  listeners.forEach((l) => l())
}

export const useReminderPrefs = (): ReminderPrefs =>
  useSyncExternalStore((l) => (listeners.add(l), () => listeners.delete(l)), () => prefs)

/** 'unsupported' on plain http (not localhost) and in browsers without notifications. */
export type Permission = NotificationPermission | 'unsupported'
export const permission = (): Permission =>
  typeof Notification === 'undefined' || !window.isSecureContext ? 'unsupported' : Notification.permission

export async function askPermission(): Promise<Permission> {
  if (permission() === 'unsupported') return 'unsupported'
  const p = await Notification.requestPermission()
  if (p === 'granted') void worker()
  return p
}

function worker(): Promise<ServiceWorkerRegistration | null> {
  if (!('serviceWorker' in navigator)) return Promise.resolve(null)
  return navigator.serviceWorker.register('/sw.js').catch(() => null)
}

async function show(n: Note) {
  const options: NotificationOptions = { body: n.body, tag: `mysalio-${n.id}`, icon: '/icon-192.png' }
  const reg = await worker()
  if (reg) {
    await reg.showNotification(n.title, options)
    return
  }
  new Notification(n.title, options) // desktop browsers without service workers
}

/** Today's reminders as switched on ([all] = both, for "Show now"). */
export function todaysNotes(all = false): Note[] {
  const today = localToday()
  const s = store.snap
  if (s.meta.sample) return [] // the test data is for looking around, not for reminders (as on Android)
  return [
    all || prefs.daily ? dailyNote(s, today) : null,
    all || prefs.bills ? billsNote(s, today) : null,
  ].filter((n): n is Note => n != null)
}

/** Shows today's reminders now. Returns how many there were, or -1 when notifications aren't allowed. */
export async function showNow(): Promise<number> {
  if (permission() !== 'granted') return -1
  const notes = todaysNotes(true)
  for (const n of notes) await show(n)
  return notes.length
}

/** Due: switched on, allowed, the hour has come, and not shown yet today. */
function check() {
  if ((!prefs.daily && !prefs.bills) || permission() !== 'granted') return
  const now = new Date()
  const today = localToday(now)
  if (now.getHours() < prefs.hour || localStorage.getItem(LAST) === today) return
  save(LAST, today)
  for (const n of todaysNotes()) void show(n).catch(() => {})
}

/** Checks on start, every minute, and when the app comes back into view. */
export function useReminders() {
  useEffect(() => {
    check()
    const id = setInterval(check, 60_000)
    const onShow = () => document.visibilityState === 'visible' && check()
    document.addEventListener('visibilitychange', onShow)
    return () => {
      clearInterval(id)
      document.removeEventListener('visibilitychange', onShow)
    }
  }, [])
}
