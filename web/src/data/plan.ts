/*
 * MySalio Free and Premium, the same as the Android app's PlanRules.kt: a 30-day free trial from first use, then Free
 * or Premium. Always free: Safe to spend, logging, Records (this month and last), Budget and bills, reminders, account sync, data download.
 * Premium: Insights, the payday forecast, Money Coach and every older month. Payments aren't connected yet, so nobody
 * is charged.
 */
export type Tier = 'TRIAL' | 'FREE' | 'PAID'

export const TRIAL_DAYS = 30
export const MONTHLY = 199
export const YEARLY = 1990
const DAY_MS = 86_400_000

export const trialEnds = (trialStart: number): number => trialStart + TRIAL_DAYS * DAY_MS

export function tier(trialStart: number, until: number | null, now: number): Tier {
  if (until != null && until > now) return 'PAID'
  return now < trialEnds(trialStart) ? 'TRIAL' : 'FREE'
}

/** Whole days left in the trial, counting a part day as one. */
export const trialDaysLeft = (trialStart: number, now: number): number => Math.max(0, Math.ceil((trialEnds(trialStart) - now) / DAY_MS))

/** The yearly plan per month, and what it saves against paying monthly. */
export const yearlyPerMonth = Math.round(YEARLY / 12)
export const yearlySaving = Math.round((1 - YEARLY / (MONTHLY * 12)) * 100)
