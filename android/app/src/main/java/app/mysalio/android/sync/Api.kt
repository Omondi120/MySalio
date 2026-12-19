package app.mysalio.android.sync

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A failed call: [status] is the HTTP status (0 = no connection); [message] is ready to show. */
class ApiException(val status: Int, message: String, val retryAfter: Int? = null) : Exception(message)

/** The MySalio backend (see backend/README.md). Blocking: call from a background thread. */
/** Open so tests can stand in a fake server. */
open class Api(private val base: String) {
    open val configured: Boolean get() = base.isNotBlank()

    fun requestCode(phone: String): JSONObject =
        call("POST", "auth/request-code", null, JSONObject().put("phone", phone))

    fun verify(phone: String, code: String, device: String): JSONObject =
        call("POST", "auth/verify", null, JSONObject().put("phone", phone).put("code", code).put("device_name", device))

    /* Username and password (docs/auth-password.md) */
    /** [termsVersion] = the privacy policy and terms the person has just accepted; the server records it. */
    fun register(username: String, password: String, device: String, termsVersion: String): JSONObject =
        call("POST", "auth/register", null, JSONObject().put("username", username).put("password", password).put("device_name", device)
            .put("terms_version", termsVersion))

    fun login(username: String, password: String, device: String): JSONObject =
        call("POST", "auth/login", null, JSONObject().put("username", username).put("password", password).put("device_name", device))

    /** Sends a reset code to the account's phones as a notification. */
    fun forgot(username: String): JSONObject = call("POST", "auth/forgot", null, JSONObject().put("username", username))

    /** With the 6-digit [code] from the notification, or else the [recovery] code. */
    fun reset(username: String, code: String?, recovery: String?, newPassword: String, device: String): JSONObject =
        call("POST", "auth/reset", null, JSONObject().put("username", username).put("new_password", newPassword).put("device_name", device)
            .apply { if (code != null) put("code", code) else put("recovery_code", recovery) })

    fun changePassword(token: String, current: String, new: String): JSONObject =
        call("POST", "auth/password", token, JSONObject().put("current_password", current).put("new_password", new))

    fun newRecoveryCode(token: String, current: String): JSONObject =
        call("POST", "auth/recovery-code", token, JSONObject().put("current_password", current))

    /** Links this phone to the account, so reset codes reach it as notifications. */
    fun registerDevice(token: String, pushToken: String): JSONObject =
        call("POST", "devices", token, JSONObject().put("push_token", pushToken).put("platform", "android"))

    fun logout(token: String, pushToken: String? = null) =
        call("POST", "auth/logout", token, pushToken?.let { JSONObject().put("push_token", it) })

    open fun sync(token: String, body: JSONObject): JSONObject = call("POST", "sync", token, body).also {
        // A proxy or maintenance page can answer 200 with something else: treat it as "not reached", so nothing is marked sent
        if (it.opt("cursor") !is Number || it.optJSONObject("changes") == null)
            throw ApiException(0, "MySalio didn't answer properly. Your changes are kept and will be sent again.")
    }

    /** [confirm] is the account's username (or, for an older phone account, its number). */
    fun deleteAccount(token: String, confirm: String) =
        call("DELETE", "me", token, JSONObject().put("confirm", confirm))

    private fun call(method: String, path: String, token: String?, body: JSONObject?): JSONObject {
        if (!configured) throw ApiException(0, "Cloud sync isn't set up in this version of the app.")
        val c = try {
            URL(base + path).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw ApiException(0, "Can't reach MySalio. Check your connection.")
        }
        try {
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            c.setRequestProperty("Accept", "application/json")
            if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = c.responseCode
            val stream = if (status < 400) c.inputStream else c.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = if (text.isBlank()) JSONObject() else runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (status >= 400) throw ApiException(status, messageOf(json, status), json.optInt("retry_after").takeIf { it > 0 })
            return json
        } catch (e: IOException) {
            throw ApiException(0, "Can't reach MySalio. Check your connection.")
        } finally {
            c.disconnect()
        }
    }

    /** The first field error if there is one (Laravel's {"errors": {"field": ["…"]}}), else the message. */
    private fun messageOf(json: JSONObject, status: Int): String {
        json.optJSONObject("errors")?.let { errors ->
            for (k in errors.keys()) errors.optJSONArray(k)?.optString(0)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return json.optString("message").takeIf { it.isNotBlank() } ?: when (status) {
            401 -> "Please sign in again."
            429 -> "Too many tries. Wait a moment and try again."
            else -> "Something went wrong ($status). Try again."
        }
    }
}
