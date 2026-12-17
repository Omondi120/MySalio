package app.mysalio.android.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.mysalio.android.MainActivity
import app.mysalio.android.MySalioApplication
import app.mysalio.android.R
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Lang
import app.mysalio.android.data.ReminderRules
import app.mysalio.core.MySalioCore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The morning reminders: one alarm a day at the chosen hour, which posts today's Safe to spend and any bill due
 * today or tomorrow. Everything is worked out on the phone. The switches are kept on this phone only (like
 * Appearance), since another phone may want different ones. The alarm is inexact, so it may come a few minutes late,
 * which needs no special permission and spares the battery.
 */
object Reminders {
    const val CHANNEL = "reminders"
    private const val PREFS = "mysalio.device"
    val HOURS = listOf(6, 7, 8, 9)

    var daily by mutableStateOf(true)
        private set
    var bills by mutableStateOf(true)
        private set
    var hour by mutableStateOf(7)
        private set
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        daily = p.getBoolean("remind_daily", true)
        bills = p.getBoolean("remind_bills", true)
        hour = p.getInt("remind_hour", 7)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Daily and bill reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Each morning: what's safe to spend today, and bills due today or tomorrow"
            })
        schedule(context)
    }

    fun set(context: Context, daily: Boolean = this.daily, bills: Boolean = this.bills, hour: Int = this.hour) {
        this.daily = daily; this.bills = bills; this.hour = hour
        prefs?.edit()?.putBoolean("remind_daily", daily)?.putBoolean("remind_bills", bills)?.putInt("remind_hour", hour)?.apply()
        schedule(context)
    }

    fun allowed(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun alarm(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Sets the next morning's alarm (today's if the hour hasn't come yet), or clears it when both are off. */
    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarm(context)
        if (!daily && !bills) { am.cancel(pi); return }
        val now = LocalDateTime.now()
        var at = now.toLocalDate().atTime(hour, 0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    /**
     * Posts this morning's reminders. Once a day only (a late alarm and a reboot can't repeat them), unless [now]
     * is asked for from Account. Returns how many were posted.
     */
    fun post(app: MySalioApplication, now: Boolean = false): Int {
        val today = LocalDate.now().toString()
        val p = prefs ?: app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!now && p.getString("remind_last", null) == today) return 0
        val snap = app.store.snap
        if (snap.meta.sample) return 0 // the sample month is for looking around, not for reminders
        Lang.set(snap.setting("lang") == "sw")
        val core = MySalioCore(BudgetMapper.toBudget(snap), today)
        val notes = listOfNotNull(
            if (daily || now) ReminderRules.daily(snap, core, today) else null,
            if (bills || now) ReminderRules.bills(snap, core, today) else null,
        )
        notes.forEach { show(app, it) }
        if (!now) p.edit().putString("remind_last", today).apply()
        return notes.size
    }

    private fun show(context: Context, n: ReminderRules.Note) {
        val open = PendingIntent.getActivity(context, n.id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val built = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(n.title)
            .setContentText(n.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // Ids 100+ keep them apart from reset codes (1); SecurityException when notifications are off
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        runCatching { NotificationManagerCompat.from(context).notify(100 + n.id, built) }
    }

    const val ACTION = "app.mysalio.REMIND"
}

/** The morning alarm went off, or the phone restarted or its clock changed (alarms are lost then): post and/or re-set. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MySalioApplication ?: return
        if (intent.action == Reminders.ACTION) Reminders.post(app)
        Reminders.schedule(app)
    }
}
