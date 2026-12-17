package app.mysalio.android.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.mysalio.android.BuildConfig
import app.mysalio.android.MainActivity
import app.mysalio.android.MySalioApplication
import app.mysalio.android.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Password reset codes arrive as notifications (Firebase Cloud Messaging). Firebase is set up from build settings
 * (-PfcmAppId, -PfcmApiKey, -PfcmProjectId, -PfcmSenderId); a build without them simply has no notifications, and a
 * forgotten password is reset with the recovery code instead.
 */
object Push {
    const val CHANNEL = "reset_codes"
    private var ready = false

    val enabled: Boolean get() = ready

    fun init(context: Context) {
        val m = context.getSystemService(NotificationManager::class.java)
        m.createNotificationChannel(NotificationChannel(CHANNEL, "Password reset codes", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "The code to reset your MySalio password, when you ask for one"
        })
        if (BuildConfig.FCM_APP_ID.isBlank() || BuildConfig.FCM_PROJECT_ID.isBlank()) return
        ready = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FCM_APP_ID)
                    .setApiKey(BuildConfig.FCM_API_KEY)
                    .setProjectId(BuildConfig.FCM_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FCM_SENDER_ID)
                    .build())
            }
            true
        }.getOrElse { Log.w("MySalio", "Push off: ${it.javaClass.simpleName}"); false }
    }

    /** This phone's push token, or null when notifications are off in this build or Firebase can't be reached. */
    suspend fun token(): String? {
        if (!ready) return null
        return runCatching {
            suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }.getOrNull()
    }

    /** Links this phone to the signed-in account so its reset codes come here. Quietly does nothing if it can't. */
    fun register(app: MySalioApplication) {
        if (!ready) return
        app.scope.launch {
            val token = app.store.snap.meta.token ?: return@launch
            val push = token() ?: return@launch
            runCatching { withContext(Dispatchers.IO) { app.api.registerDevice(token, push) } }
        }
    }

    /** Shows a reset code that arrived while the app was open (Android shows it by itself otherwise). */
    fun show(context: Context, title: String, body: String) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        runCatching { NotificationManagerCompat.from(context).notify(1, n) } // SecurityException if turned off meanwhile
    }
}

class MySalioMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val n = message.notification ?: return
        Push.show(this, n.title ?: "MySalio", n.body ?: return)
    }

    /** Firebase gave this phone a new token: tell the server, if someone is signed in. */
    override fun onNewToken(token: String) {
        (application as? MySalioApplication)?.let { Push.register(it) }
    }
}
