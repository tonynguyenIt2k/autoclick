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

    private const val PREFS_NAME = "qrbatch_qr_auth_prefs"
    private const val KEY_ACCOUNT_LABEL = "qr_account_label"
    private const val KEY_LOGGED_IN = "qr_logged_in"

    data class QrAccountData(
        val channelId: String,
        val apkRepo: String = "",
        val accountLabel: String = ""
    )

    private val channelRegex = Regex("^[a-zA-Z0-9_-]{16,64}$")
    private val webSessionRegex = Regex("^qrs_[a-zA-Z0-9_-]{20,60}$")

    fun isValidChannelId(id: String): Boolean = channelRegex.matches(id.trim())

    fun isValidWebSessionId(id: String): Boolean = webSessionRegex.matches(id.trim())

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

        // 2. URI format: qrbatch://pair?c=...&r=...&n=...
        if (text.startsWith("qrbatch://") || text.startsWith("http://") || text.startsWith("https://")) {
            return try {
                val uri = Uri.parse(text)
                val channel = (uri.getQueryParameter("c") ?: uri.getQueryParameter("channel") ?: "").trim()
                if (!isValidChannelId(channel)) return null
                val repo = (uri.getQueryParameter("r") ?: "").trim()
                val label = (uri.getQueryParameter("n") ?: "").trim().take(80)
                QrAccountData(channelId = channel, apkRepo = repo, accountLabel = label)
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
                QrAccountData(channelId = channel, apkRepo = repo, accountLabel = label)
            } catch (_: Exception) {
                null
            }
        }

        return null
    }

    fun saveAccount(context: Context, data: QrAccountData) {
        FirebaseSyncClient.saveChannelId(context, data.channelId)
        if (data.apkRepo.contains("/")) {
            AppUpdater.saveGithubRepo(context, data.apkRepo)
        }
        val label = data.accountLabel.ifBlank { "Tài khoản QR (${data.channelId.take(10)})" }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_ACCOUNT_LABEL, label)
            .apply()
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
        return flag || isValidChannelId(FirebaseSyncClient.getChannelId(context))
    }

    fun clearAccount(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .remove(KEY_ACCOUNT_LABEL)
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
