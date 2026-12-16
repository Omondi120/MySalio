package app.mysalio.android.data

/**
 * MySalio Free and Premium, as in the one-file app: a 30-day free trial from first use, then Free or Premium.
 * Always free: Safe to spend, logging, Records, Budget and bills, backup and export. Premium: Insights and the payday
 * forecast, the year in review, savings goals. Payments aren't connected yet, so nobody is charged.
 */
enum class Tier { TRIAL, FREE, PAID }

object PlanRules {
    const val TRIAL_DAYS = 30
    const val MONTHLY = 199L
    const val YEARLY = 1990L
    private const val DAY_MS = 86_400_000L

    fun trialEnds(trialStart: Long): Long = trialStart + TRIAL_DAYS * DAY_MS

    fun tier(trialStart: Long, until: Long?, now: Long): Tier = when {
        until != null && until > now -> Tier.PAID
        now < trialEnds(trialStart) -> Tier.TRIAL
        else -> Tier.FREE
    }

    fun daysLeft(trialStart: Long, now: Long): Int =
        maxOf(0L, (trialEnds(trialStart) - now + DAY_MS - 1) / DAY_MS).toInt()

    /** The yearly plan per month, and what it saves against paying monthly. */
    val yearlyPerMonth: Long get() = Math.round(YEARLY / 12.0)
    val yearlySaving: Int get() = Math.round((1 - YEARLY.toDouble() / (MONTHLY * 12)) * 100).toInt()
}
