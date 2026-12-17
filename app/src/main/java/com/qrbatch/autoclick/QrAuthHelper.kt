package com.qrbatch.autoclick

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import java.net.URLEncoder

object QrAuthHelper {

    const val DEFAULT_WEB_APP_URL = "https://ais-pre-fcsmxjaum4qqcebmo3hzva-816846408329.asia-southeast1.run.app"

    private const val PREFS_NAME = "qrbatch_qr_auth_prefs"
    private const val KEY_ACCOUNT_LABEL = "qr_account_label"
    private const val KEY_LOGGED_IN = "qr_logged_in"
    private const val KEY_AUTH_PROVIDER = "qr_auth_provider"
    private const val KEY_OWNER_SECRET = "qr_owner_secret"
    private const val KEY_PERSONAL_CHANNEL = "qr_personal_channel_id"
    private const val KEY_PERSONAL_REPO = "qr_personal_apk_repo"
    private const val KEY_JOINED_SESSION_ACTIVE = "qr_joined_session_active"
    private const val KEY_JOINED_SESSION_ID = "qr_joined_session_id"
    private const val KEY_JOINED_SESSION_NAME = "qr_joined_session_name"
    private const val KEY_JOINED_SESSION_OWNER = "qr_joined_session_owner"

    data class QrAccountData(
        val channelId: String,
        val apkRepo: String = "",
        val accountLabel: String = "",
        val provider: String = "qr",
        val ownerSecret: String = ""
    )

    data class JoinedSessionData(
        val channelId: String,
        val sessionId: String = "",
        val sessionName: String = "Phiên kiểm chung",
        val ownerName: String = "",
        val apkRepo: String = ""
    )

    private val channelRegex = Regex("^[a-zA-Z0-9_-]{16,64}$")
    private val webSessionRegex = Regex("^qrs_[a-zA-Z0-9_-]{20,60}$")
    private val ownerSecretRegex = Regex("^own_[a-zA-Z0-9_-]{24,60}$")
    private val checkSessionIdRegex = Regex("^chk_[a-zA-Z0-9_-]{18,48}$")

    fun buildGoogleAuthUrl(): String {
        val base = DEFAULT_WEB_APP_URL.trim().trimEnd('/')
        return "$base/?mobile_auth=google"
    }

    fun isValidChannelId(id: String): Boolean = channelRegex.matches(id.trim())

    fun isValidWebSessionId(id: String): Boolean = webSessionRegex.matches(id.trim())

    fun isValidOwnerSecret(secret: String): Boolean = ownerSecretRegex.matches(secret.trim())

    fun isValidCheckSessionId(id: String): Boolean = checkSessionIdRegex.matches(id.trim())

    fun generateOwnerSecret(): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val rnd = java.security.SecureRandom()
        val sb = StringBuilder("own_")
        repeat(28) {
            sb.append(alphabet[rnd.nextInt(alphabet.length)])
        }
        return sb.toString()
    }

    fun getOwnerSecret(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_OWNER_SECRET, "").orEmpty().trim()
        return if (isValidOwnerSecret(raw)) raw else ""
    }

    fun getOrCreateOwnerSecret(context: Context): String {
        val existing = getOwnerSecret(context)
        if (existing.isNotEmpty()) return existing
        val created = generateOwnerSecret()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OWNER_SECRET, created)
            .apply()
        return created
    }

    fun parseSessionJoinPayload(raw: String): JoinedSessionData? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (!text.startsWith("qrbatch://join", ignoreCase = true)) return null
        return try {
            val uri = Uri.parse(text)
            val channel = (uri.getQueryParameter("c") ?: uri.getQueryParameter("channel") ?: "").trim()
            if (!isValidChannelId(channel)) return null
            val rawSid = (uri.getQueryParameter("sid") ?: "").trim()
            val sid = if (isValidCheckSessionId(rawSid)) rawSid else ""
            val sessionName = (uri.getQueryParameter("s") ?: "").trim().take(60).ifBlank { "Phiên kiểm chung" }
            val ownerName = (uri.getQueryParameter("o") ?: "").trim().take(60)
            val repo = (uri.getQueryParameter("r") ?: "").trim()
            JoinedSessionData(
                channelId = channel,
                sessionId = sid,
                sessionName = sessionName,
                ownerName = ownerName,
                apkRepo = repo
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseWebLoginSessionId(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (isValidWebSessionId(text)) return text
        if (text.startsWith("qrbatch://weblogin") || text.contains("weblogin")) {
            return try {
                val uri = Uri.parse(text)
                val s = (uri.getQueryParameter("s") ?: uri.getQueryParameter("session") ?: "").trim()
                if (isValidWebSessionId(s)) s else null
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    fun parseQrPayload(raw: String): QrAccountData? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // 1. Direct raw channel ID
        if (isValidChannelId(text)) {
            return QrAccountData(channelId = text)
        }

        // 2. URI format: qrbatch://pair?c=...&r=...&n=...&k=...&provider=google
        if (text.startsWith("qrbatch://") || text.startsWith("http://") || text.startsWith("https://")) {
            return try {
                val uri = Uri.parse(text)
                val channel = (uri.getQueryParameter("c") ?: uri.getQueryParameter("channel") ?: "").trim()
                if (!isValidChannelId(channel)) return null
                val repo = (uri.getQueryParameter("r") ?: "").trim()
                val label = (uri.getQueryParameter("n") ?: "").trim().take(80)
                val provider = (uri.getQueryParameter("provider") ?: "qr").trim().lowercase()
                val rawSecret = (uri.getQueryParameter("k") ?: "").trim()
                val secret = if (isValidOwnerSecret(rawSecret)) rawSecret else ""
                QrAccountData(
                    channelId = channel,
                    apkRepo = repo,
                    accountLabel = label,
                    provider = if (provider == "google") "google" else "qr",
                    ownerSecret = secret
                )
            } catch (_: Exception) {
                null
            }
        }

        // 3. JSON format
        if (text.startsWith("{") && text.endsWith("}")) {
            return try {
                val obj = JSONObject(text)
                val channel = obj.optString("c", obj.optString("channelId", obj.optString("syncChannelId", ""))).trim()
                if (!isValidChannelId(channel)) return null
                val repo = obj.optString("r", obj.optString("apkRepo", "")).trim()
                val label = obj.optString("n", obj.optString("accountLabel", "")).trim().take(80)
                val provider = obj.optString("provider", "qr").trim().lowercase()
                val rawSecret = obj.optString("k", obj.optString("ownerSecret", "")).trim()
                val secret = if (isValidOwnerSecret(rawSecret)) rawSecret else ""
                QrAccountData(
                    channelId = channel,
                    apkRepo = repo,
                    accountLabel = label,
                    provider = if (provider == "google") "google" else "qr",
                    ownerSecret = secret
                )
            } catch (_: Exception) {
                null
            }
        }

        return null
    }

    fun saveAccount(context: Context, data: QrAccountData) {
        val prevChannel = FirebaseSyncClient.getChannelId(context).trim()
        val nextChannel = data.channelId.trim()
        if (prevChannel != nextChannel) {
            BarcodeQueueStore.clearQueue(context)
        }
        FirebaseSyncClient.saveChannelId(context, nextChannel)
        if (data.apkRepo.contains("/")) {
            AppUpdater.saveGithubRepo(context, data.apkRepo)
        }
        val label = data.accountLabel.ifBlank { "Tài khoản QRBatch (${nextChannel.take(10)})" }
        val normalizedProvider = when (data.provider.trim().lowercase()) {
            "google" -> "google"
            "password" -> "password"
            else -> "qr"
        }
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_ACCOUNT_LABEL, label)
            .putString(KEY_AUTH_PROVIDER, normalizedProvider)
            .putBoolean(KEY_JOINED_SESSION_ACTIVE, false)
            .remove(KEY_JOINED_SESSION_ID)
            .remove(KEY_JOINED_SESSION_NAME)
            .remove(KEY_JOINED_SESSION_OWNER)
            .remove(KEY_PERSONAL_CHANNEL)
            .remove(KEY_PERSONAL_REPO)
        if (isValidOwnerSecret(data.ownerSecret)) {
            editor.putString(KEY_OWNER_SECRET, data.ownerSecret.trim())
        } else if (prevChannel != nextChannel) {
            editor.remove(KEY_OWNER_SECRET)
        }
        editor.apply()
    }

    fun enterJoinedSession(context: Context, data: JoinedSessionData) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val alreadyJoined = prefs.getBoolean(KEY_JOINED_SESSION_ACTIVE, false)
        val currentChannel = FirebaseSyncClient.getChannelId(context).trim()
        val nextChannel = data.channelId.trim()
        if (currentChannel != nextChannel) {
            BarcodeQueueStore.clearQueue(context)
        }
        val editor = prefs.edit()
        if (!alreadyJoined) {
            if (isValidChannelId(currentChannel) && currentChannel != nextChannel) {
                editor.putString(KEY_PERSONAL_CHANNEL, currentChannel)
                editor.putString(KEY_PERSONAL_REPO, AppUpdater.getGithubRepo(context))
            }
        }
        val existingLabel = prefs.getString(KEY_ACCOUNT_LABEL, "").orEmpty().trim()
        if (existingLabel.isEmpty()) {
            editor.putString(KEY_ACCOUNT_LABEL, "Thành viên (Android)")
            editor.putString(KEY_AUTH_PROVIDER, "qr")
        }
        editor
            .putBoolean(KEY_LOGGED_IN, true)
            .putBoolean(KEY_JOINED_SESSION_ACTIVE, true)
            .putString(KEY_JOINED_SESSION_ID, if (isValidCheckSessionId(data.sessionId)) data.sessionId.trim() else "")
            .putString(KEY_JOINED_SESSION_NAME, data.sessionName.ifBlank { "Phiên kiểm chung" })
            .putString(KEY_JOINED_SESSION_OWNER, data.ownerName)
            .apply()

        FirebaseSyncClient.saveChannelId(context, nextChannel)
        if (data.apkRepo.contains("/")) {
            AppUpdater.saveGithubRepo(context, data.apkRepo)
        }
    }

    fun leaveJoinedSession(context: Context): Boolean {
        BarcodeQueueStore.clearQueue(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val personalChannel = prefs.getString(KEY_PERSONAL_CHANNEL, "").orEmpty().trim()
        val personalRepo = prefs.getString(KEY_PERSONAL_REPO, "").orEmpty().trim()
        val editor = prefs.edit()
            .putBoolean(KEY_JOINED_SESSION_ACTIVE, false)
            .remove(KEY_JOINED_SESSION_ID)
            .remove(KEY_JOINED_SESSION_NAME)
            .remove(KEY_JOINED_SESSION_OWNER)
            .remove(KEY_PERSONAL_CHANNEL)
            .remove(KEY_PERSONAL_REPO)

        return if (isValidChannelId(personalChannel)) {
            editor.apply()
            FirebaseSyncClient.saveChannelId(context, personalChannel)
            if (personalRepo.contains("/")) {
                AppUpdater.saveGithubRepo(context, personalRepo)
            }
            true
        } else {
            editor
                .putBoolean(KEY_LOGGED_IN, false)
                .remove(KEY_ACCOUNT_LABEL)
                .remove(KEY_AUTH_PROVIDER)
                .remove(KEY_OWNER_SECRET)
                .apply()
            FirebaseSyncClient.saveChannelId(context, "")
            false
        }
    }

    fun isInJoinedSession(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_JOINED_SESSION_ACTIVE, false) &&
            isValidChannelId(FirebaseSyncClient.getChannelId(context))
    }

    fun getPersonalChannelId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_JOINED_SESSION_ACTIVE, false)) {
            val savedPersonal = prefs.getString(KEY_PERSONAL_CHANNEL, "").orEmpty().trim()
            return if (isValidChannelId(savedPersonal)) savedPersonal else ""
        }
        val ch = FirebaseSyncClient.getChannelId(context)
        return if (isValidChannelId(ch)) ch else ""
    }

    fun getJoinedSessionId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JOINED_SESSION_ID, "").orEmpty().trim()
        return if (isValidCheckSessionId(raw)) raw else ""
    }

    fun getJoinedSessionName(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_JOINED_SESSION_NAME, "").orEmpty().trim().ifBlank { "Phiên kiểm chung" }
    }

    fun getJoinedSessionOwner(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_JOINED_SESSION_OWNER, "").orEmpty().trim()
    }

    fun getAuthProvider(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_AUTH_PROVIDER, "password").orEmpty().ifBlank { "password" }
    }

    fun getAccountLabel(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_ACCOUNT_LABEL, "").orEmpty().trim()
        if (saved.isNotEmpty()) return saved
        val channel = FirebaseSyncClient.getChannelId(context)
        return if (isValidChannelId(channel)) "Phiên đồng bộ (${channel.take(10)})" else ""
    }

    fun isLoggedIn(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val flag = prefs.getBoolean(KEY_LOGGED_IN, false)
        return flag && isValidChannelId(FirebaseSyncClient.getChannelId(context))
    }

    fun clearAccount(context: Context) {
        BarcodeQueueStore.clearQueue(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .putBoolean(KEY_JOINED_SESSION_ACTIVE, false)
            .remove(KEY_ACCOUNT_LABEL)
            .remove(KEY_AUTH_PROVIDER)
            .remove(KEY_OWNER_SECRET)
            .remove(KEY_JOINED_SESSION_ID)
            .remove(KEY_JOINED_SESSION_NAME)
            .remove(KEY_JOINED_SESSION_OWNER)
            .remove(KEY_PERSONAL_CHANNEL)
            .remove(KEY_PERSONAL_REPO)
            .apply()
        FirebaseSyncClient.saveChannelId(context, "")
    }

    fun buildPairUri(context: Context): String {
        val channel = FirebaseSyncClient.getChannelId(context)
        if (!isValidChannelId(channel)) return ""
        val repo = AppUpdater.getGithubRepo(context)
        val label = getAccountLabel(context)
        val sb = StringBuilder("qrbatch://pair?c=")
            .append(URLEncoder.encode(channel, "UTF-8"))
        if (repo.contains("/")) {
            sb.append("&r=").append(URLEncoder.encode(repo, "UTF-8"))
        }
        if (label.isNotBlank()) {
            sb.append("&n=").append(URLEncoder.encode(label, "UTF-8"))
        }
        if (!isInJoinedSession(context)) {
            val secret = getOwnerSecret(context)
            if (isValidOwnerSecret(secret)) {
                sb.append("&k=").append(URLEncoder.encode(secret, "UTF-8"))
            }
        }
        return sb.toString()
    }

    fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }
}
