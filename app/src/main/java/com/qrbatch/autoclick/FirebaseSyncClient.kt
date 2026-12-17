package com.qrbatch.autoclick

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

object FirebaseSyncClient {

    private const val PREFS_NAME = "qrbatch_firebase_sync_prefs"
    private const val KEY_CHANNEL_ID = "sync_channel_id"
    private const val KEY_AUTO_SYNC = "auto_sync_enabled"
    private const val KEY_KEEP_POINTS = "keep_local_points"
    private const val KEY_LAST_UPDATE_TIME = "last_update_time"

    private const val PROJECT_ID = "stone-buttress-w98sv"
    private const val DATABASE_ID = "ai-studio-qrbatchtochymqrt-4579174c-266d-43cb-9fcc-008eaf0b8c19"
    private const val API_KEY = "AIzaSyCRfRCOWuNHwZyMm45HzXPDIPXfjy3Xlu0"
    const val DEFAULT_CHANNEL_ID = ""

    private val executor = Executors.newSingleThreadExecutor()
    private val liveSignalExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    data class SyncResult(
        val success: Boolean,
        val changed: Boolean,
        val productCount: Int = 0,
        val syncedAtLabel: String = "",
        val message: String = "",
        val apkRepo: String = "",
        val apkVersionName: String = "",
        val apkVersionCode: Int = 0,
        val apkDownloadUrl: String = ""
    )

    data class EmailAuthResult(
        val success: Boolean,
        val channelId: String = "",
        val apkRepo: String = "",
        val email: String = "",
        val ownerSecret: String = "",
        val message: String = ""
    )

    fun getChannelId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CHANNEL_ID, DEFAULT_CHANNEL_ID).orEmpty().trim()
    }

    fun saveChannelId(context: Context, channelId: String) {
        val cleaned = channelId.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prev = prefs.getString(KEY_CHANNEL_ID, "").orEmpty()
        val editor = prefs.edit().putString(KEY_CHANNEL_ID, cleaned)
        if (prev != cleaned) {
            editor.remove(KEY_LAST_UPDATE_TIME)
        }
        editor.apply()
    }

    fun isAutoSyncEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_SYNC, true)
    }

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_SYNC, enabled)
            .apply()
    }

    fun isKeepLocalPoints(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_KEEP_POINTS, false)
    }

    fun setKeepLocalPoints(context: Context, keep: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_KEEP_POINTS, keep)
            .apply()
    }

    fun fetchLatest(
        context: Context,
        forceApply: Boolean,
        onResult: (SyncResult) -> Unit
    ) {
        val appCtx = context.applicationContext
        val channelId = getChannelId(appCtx)
        if (channelId.length < 16) {
            mainHandler.post {
                onResult(
                    SyncResult(
                        success = false,
                        changed = false,
                        message = "Chưa có Mã kênh đồng bộ hợp lệ. Hãy đăng nhập Google trên web QRBatch rồi chép Mã kênh vào đây."
                    )
                )
            }
            return
        }

        executor.execute {
            val result = performHttpFetch(appCtx, channelId, forceApply)
            mainHandler.post { onResult(result) }
        }
    }

    private fun performHttpFetch(
        context: Context,
        channelId: String,
        forceApply: Boolean
    ): SyncResult {
        var conn: HttpURLConnection? = null
        return try {
            val encodedChannel = URLEncoder.encode(channelId, "UTF-8")
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents/syncChannels/$encodedChannel?key=$encodedKey"

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/json")
            }

            val code = conn.responseCode
            if (code == 404) {
                return SyncResult(
                    success = false,
                    changed = false,
                    message = "Chưa tìm thấy kênh này trên Firebase. Hãy mở web QRBatch và bấm Đồng bộ ngay."
                )
            }
            if (code != 200) {
                return SyncResult(
                    success = false,
                    changed = false,
                    message = "Không thể đọc Firebase (HTTP $code)."
                )
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val updateTime = root.optString("updateTime", "")
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastSeen = prefs.getString(KEY_LAST_UPDATE_TIME, "").orEmpty()

            val fields = root.optJSONObject("fields")
                ?: return SyncResult(
                    success = false,
                    changed = false,
                    message = "Dữ liệu Firebase trống."
                )

            val productCount = readInt(fields, "productCount", 0)
            val apkRepo = readString(fields, "apkRepo", "")
            val apkVersionName = readString(fields, "apkVersionName", "")
            val apkVersionCode = readInt(fields, "apkVersionCode", 0)
            val apkDownloadUrl = readString(fields, "apkDownloadUrl", "")
            if (apkRepo.contains("/")) {
                AppUpdater.saveGithubRepo(context, apkRepo)
            }

            val timeLabel = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

            if (!forceApply && updateTime.isNotEmpty() && updateTime == lastSeen && BarcodeQueueStore.hasSavedQueue(context)) {
                return SyncResult(
                    success = true,
                    changed = false,
                    productCount = productCount,
                    syncedAtLabel = timeLabel,
                    message = "Đã khớp bản mới nhất trên Firebase",
                    apkRepo = apkRepo,
                    apkVersionName = apkVersionName,
                    apkVersionCode = apkVersionCode,
                    apkDownloadUrl = apkDownloadUrl
                )
            }

            val parsedItems = mutableListOf<ProductBarcodeItem>()
            val itemsArrayObj = fields
                .optJSONObject("items")
                ?.optJSONObject("arrayValue")
            val itemValues = itemsArrayObj?.optJSONArray("values")
            if (itemValues != null) {
                for (i in 0 until itemValues.length()) {
                    val itemFields = itemValues
                        .optJSONObject(i)
                        ?.optJSONObject("mapValue")
                        ?.optJSONObject("fields") ?: continue
                    val itemCode = readString(itemFields, "code", "").trim()
                    if (itemCode.isEmpty()) continue
                    val itemQty = readInt(itemFields, "quantity", 1).coerceAtLeast(1)
                    val itemName = readString(itemFields, "name", "").trim()
                    parsedItems.add(
                        ProductBarcodeItem(
                            code = itemCode,
                            quantity = itemQty,
                            name = itemName
                        )
                    )
                }
            }
            val rowStep = readInt(fields, "rowStep", 1).coerceAtLeast(1)
            val qtyStep = readInt(fields, "qtyStep", 1).coerceAtLeast(1)
            val repeatByQty = readBoolean(fields, "repeatByQuantity", true)
            val runnerCfgFields = fields
                .optJSONObject("runnerConfig")
                ?.optJSONObject("mapValue")
                ?.optJSONObject("fields")
            val formatMode = if (runnerCfgFields != null) {
                readString(runnerCfgFields, "formatMode", "code_only")
            } else {
                "code_only"
            }
            val delimiter = if (runnerCfgFields != null) {
                readString(runnerCfgFields, "delimiter", "|")
            } else {
                "|"
            }
            if (parsedItems.isNotEmpty() || itemsArrayObj != null) {
                BarcodeQueueStore.saveSyncedItems(
                    context = context,
                    items = parsedItems,
                    rowStep = rowStep,
                    qtyStep = qtyStep,
                    repeatByQuantity = repeatByQty,
                    formatMode = formatMode,
                    delimiter = delimiter
                )
            }

            val intervalMs = readLong(fields, "intervalMs", AutoClickConfig.current.intervalMs).coerceAtLeast(200L)
            val totalClicks = readInt(fields, "totalClicks", AutoClickConfig.current.totalCycles).coerceAtLeast(1)
            val startDelayMs = readLong(fields, "startDelayMs", AutoClickConfig.current.startDelayMs).coerceAtLeast(0L)
            val offsetAfterQrMs = readLong(fields, "offsetAfterQrMs", AutoClickConfig.current.offsetAfterQrMs).coerceAtLeast(0L)
            val randomJitterPx = readInt(fields, "randomJitterPx", AutoClickConfig.current.randomJitterPx).coerceAtLeast(0)

            val keepLocalPoints = isKeepLocalPoints(context)
            val nextPoints = mutableListOf<TapPoint>()
            if (!keepLocalPoints) {
                val metrics = context.resources.displayMetrics
                val screenW = metrics.widthPixels.toFloat().coerceAtLeast(320f)
                val screenH = metrics.heightPixels.toFloat().coerceAtLeast(480f)
                val arrValues = fields
                    .optJSONObject("points")
                    ?.optJSONObject("arrayValue")
                    ?.optJSONArray("values")

                if (arrValues != null) {
                    for (i in 0 until arrValues.length()) {
                        val ptFields = arrValues
                            .optJSONObject(i)
                            ?.optJSONObject("mapValue")
                            ?.optJSONObject("fields") ?: continue

                        val label = readString(ptFields, "label", "Điểm ${i + 1}")
                        val xPct = readDouble(ptFields, "xPercent", 50.0).coerceIn(2.0, 98.0)
                        val yPct = readDouble(ptFields, "yPercent", 85.0).coerceIn(2.0, 98.0)
                        val holdMs = readLong(ptFields, "holdMs", 60L).coerceAtLeast(25L)
                        val afterDelayMs = readLong(ptFields, "afterDelayMs", 0L).coerceAtLeast(0L)

                        nextPoints.add(
                            TapPoint(
                                label = label,
                                x = (xPct / 100.0 * screenW).toFloat(),
                                y = (yPct / 100.0 * screenH).toFloat(),
                                holdMs = holdMs,
                                afterDelayMs = afterDelayMs
                            )
                        )
                    }
                }
            }

            AutoClickConfig.current = AutoClickConfig(
                intervalMs = intervalMs,
                totalCycles = totalClicks,
                startDelayMs = startDelayMs,
                offsetAfterQrMs = offsetAfterQrMs,
                randomJitterPx = randomJitterPx,
                points = if (!keepLocalPoints && nextPoints.isNotEmpty()) nextPoints else AutoClickConfig.current.points
            )

            if (updateTime.isNotEmpty()) {
                prefs.edit().putString(KEY_LAST_UPDATE_TIME, updateTime).apply()
            }

            SyncResult(
                success = true,
                changed = true,
                productCount = productCount,
                syncedAtLabel = timeLabel,
                message = "Đã cập nhật từ Firebase lúc $timeLabel",
                apkRepo = apkRepo,
                apkVersionName = apkVersionName,
                apkVersionCode = apkVersionCode,
                apkDownloadUrl = apkDownloadUrl
            )
        } catch (e: Exception) {
            val errMsg = e.message ?: "Không xác định"
            SyncResult(
                success = false,
                changed = false,
                message = "Lỗi kết nối mạng: $errMsg"
            )
        } finally {
            conn?.disconnect()
        }
    }

    fun approveWebQrLogin(
        context: Context,
        sessionId: String,
        accountLabel: String,
        apkRepo: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val appCtx = context.applicationContext
        val channelId = QrAuthHelper.getPersonalChannelId(appCtx)
        if (!QrAuthHelper.isValidChannelId(channelId)) {
            mainHandler.post {
                onResult(
                    false,
                    "Bạn đang ở chế độ khách tham gia phiên kiểm hoặc chưa đăng nhập tài khoản cá nhân."
                )
            }
            return
        }
        val ownerSecret = QrAuthHelper.getOrCreateOwnerSecret(appCtx)

        executor.execute {
            val res = performApproveWebQrLogin(
                sessionId = sessionId.trim(),
                channelId = channelId,
                accountLabel = accountLabel.trim().ifBlank { "QRBatch Mobile" }.take(80),
                apkRepo = apkRepo.trim().take(120),
                ownerSecret = ownerSecret
            )
            mainHandler.post { onResult(res.first, res.second) }
        }
    }

    private fun performApproveWebQrLogin(
        sessionId: String,
        channelId: String,
        accountLabel: String,
        apkRepo: String,
        ownerSecret: String
    ): Pair<Boolean, String> {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val fieldsObj = JSONObject().apply {
                put("channelId", JSONObject().put("stringValue", channelId))
                put("accountLabel", JSONObject().put("stringValue", accountLabel))
                put("apkRepo", JSONObject().put("stringValue", apkRepo))
                if (QrAuthHelper.isValidOwnerSecret(ownerSecret)) {
                    put("ownerSecret", JSONObject().put("stringValue", ownerSecret.trim()))
                }
                put("status", JSONObject().put("stringValue", "approved"))
            }

            val updateObj = JSONObject().apply {
                put(
                    "name",
                    "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/qrLoginSessions/$sessionId"
                )
                put("fields", fieldsObj)
            }

            val transformObj = JSONObject().apply {
                put("fieldPath", "createdAt")
                put("setToServerValue", "REQUEST_TIME")
            }

            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put("updateTransforms", JSONArray().put(transformObj))
                put("currentDocument", JSONObject().put("exists", false))
            }

            val bodyStr = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
            val bodyBytes = bodyStr.toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }

            val code = conn.responseCode
            if (code in 200..299) {
                Pair(true, "Đã xác nhận đăng nhập trên Web QRBatch thành công!")
            } else if (code == 400 || code == 409) {
                Pair(false, "Mã QR trên Web đã được sử dụng hoặc hết hạn. Hãy làm mới mã QR trên Web.")
            } else if (code == 403) {
                Pair(false, "Kênh đồng bộ chưa tồn tại trên Firebase. Hãy đảm bảo tài khoản gốc đã đồng bộ dữ liệu.")
            } else {
                Pair(false, "Không thể xác nhận đăng nhập Web (HTTP $code).")
            }
        } catch (e: Exception) {
            val errMsg = e.message ?: "Không xác định"
            Pair(false, "Lỗi kết nối mạng: $errMsg")
        } finally {
            conn?.disconnect()
        }
    }

    fun publishLiveRunSignal(
        context: Context,
        runId: String,
        action: String,
        stepIndex: Int,
        intervalMs: Long,
        startDelayMs: Long,
        offsetAfterQrMs: Long,
        totalCycles: Int,
        onDone: ((Boolean, Long) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        val channelId = getChannelId(appCtx).trim()
        if (!QrAuthHelper.isValidChannelId(channelId)) {
            if (onDone != null) {
                mainHandler.post { onDone(false, 0L) }
            }
            return
        }

        val cleanRunId = runId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(48).ifBlank {
            "run_${System.currentTimeMillis()}"
        }
        val safeAction = when (action) {
            "start", "step", "stop" -> action
            else -> "stop"
        }
        val safeStep = stepIndex.coerceIn(0, 100000)
        val safeInterval = intervalMs.coerceIn(200L, 60000L)
        val safeDelay = startDelayMs.coerceIn(0L, 60000L)
        val safeOffset = offsetAfterQrMs.coerceIn(0L, 10000L)
        val safeTotal = totalCycles.coerceIn(1, 100000)

        liveSignalExecutor.execute {
            val startedAt = System.currentTimeMillis()
            val ok = sendLiveRunSignalCommit(
                channelId = channelId,
                runId = cleanRunId,
                action = safeAction,
                stepIndex = safeStep,
                intervalMs = safeInterval,
                startDelayMs = safeDelay,
                offsetAfterQrMs = safeOffset,
                totalCycles = safeTotal
            )
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            if (onDone != null) {
                mainHandler.post { onDone(ok, elapsed) }
            }
        }
    }

    private fun sendLiveRunSignalCommit(
        channelId: String,
        runId: String,
        action: String,
        stepIndex: Int,
        intervalMs: Long,
        startDelayMs: Long,
        offsetAfterQrMs: Long,
        totalCycles: Int
    ): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val fieldsObj = JSONObject().apply {
                put("runId", JSONObject().put("stringValue", runId))
                put("action", JSONObject().put("stringValue", action))
                put("stepIndex", JSONObject().put("integerValue", stepIndex.toString()))
                put("intervalMs", JSONObject().put("integerValue", intervalMs.toString()))
                put("startDelayMs", JSONObject().put("integerValue", startDelayMs.toString()))
                put("offsetAfterQrMs", JSONObject().put("integerValue", offsetAfterQrMs.toString()))
                put("totalCycles", JSONObject().put("integerValue", totalCycles.toString()))
                put("source", JSONObject().put("stringValue", "android"))
            }

            val updateObj = JSONObject().apply {
                put(
                    "name",
                    "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId/live/run"
                )
                put("fields", fieldsObj)
            }

            val transformObj = JSONObject().apply {
                put("fieldPath", "updatedAt")
                put("setToServerValue", "REQUEST_TIME")
            }

            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put("updateTransforms", JSONArray().put(transformObj))
            }

            val bodyBytes = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    data class RemoteCheckProgress(
        val cursorIndex: Int,
        val totalSteps: Int,
        val status: String,
        val lastCode: String,
        val updatedByLabel: String,
        val updatedBySource: String
    )

    fun pushCheckProgress(
        context: Context,
        cursorIndex: Int,
        totalSteps: Int,
        status: String,
        lastCode: String = ""
    ) {
        val appCtx = context.applicationContext
        val channelId = getChannelId(appCtx).trim()
        if (channelId.length < 16) return
        val label = QrAuthHelper.getAccountLabel(appCtx).trim().ifBlank { "Android" }.take(80)
        val safeStatus = when (status) {
            "idle", "running", "paused", "completed" -> status
            else -> "paused"
        }
        val safeCursor = cursorIndex.coerceIn(0, 100000)
        val safeTotal = totalSteps.coerceIn(0, 100000)
        val safeCode = lastCode.trim().take(200)
        executor.execute {
            sendCheckProgressCommit(
                channelId = channelId,
                cursorIndex = safeCursor,
                totalSteps = safeTotal,
                status = safeStatus,
                lastCode = safeCode,
                updatedByLabel = label
            )
        }
    }

    private fun sendCheckProgressCommit(
        channelId: String,
        cursorIndex: Int,
        totalSteps: Int,
        status: String,
        lastCode: String,
        updatedByLabel: String
    ): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val fieldsObj = JSONObject().apply {
                put("cursorIndex", JSONObject().put("integerValue", cursorIndex.toString()))
                put("totalSteps", JSONObject().put("integerValue", totalSteps.toString()))
                put("status", JSONObject().put("stringValue", status))
                put("lastCode", JSONObject().put("stringValue", lastCode))
                put("updatedByLabel", JSONObject().put("stringValue", updatedByLabel))
                put("updatedBySource", JSONObject().put("stringValue", "android"))
            }

            val updateObj = JSONObject().apply {
                put(
                    "name",
                    "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId/live/progress"
                )
                put("fields", fieldsObj)
            }

            val transformObj = JSONObject().apply {
                put("fieldPath", "updatedAt")
                put("setToServerValue", "REQUEST_TIME")
            }

            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put("updateTransforms", JSONArray().put(transformObj))
            }

            val bodyBytes = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3000
                readTimeout = 3000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun fetchCheckProgress(
        context: Context,
        onResult: (RemoteCheckProgress?) -> Unit
    ) {
        val appCtx = context.applicationContext
        val channelId = getChannelId(appCtx).trim()
        if (channelId.length < 16) {
            mainHandler.post { onResult(null) }
            return
        }
        executor.execute {
            val result = fetchCheckProgressBlocking(channelId)
            mainHandler.post { onResult(result) }
        }
    }

    private fun fetchCheckProgressBlocking(channelId: String): RemoteCheckProgress? {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedCh = URLEncoder.encode(channelId, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents/syncChannels/$encodedCh/live/progress?key=$encodedKey"
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val fields = JSONObject(body).optJSONObject("fields") ?: return null
            RemoteCheckProgress(
                cursorIndex = readInt(fields, "cursorIndex", 0).coerceAtLeast(0),
                totalSteps = readInt(fields, "totalSteps", 0).coerceAtLeast(0),
                status = readString(fields, "status", "paused"),
                lastCode = readString(fields, "lastCode", ""),
                updatedByLabel = readString(fields, "updatedByLabel", "Thiết bị khác"),
                updatedBySource = readString(fields, "updatedBySource", "web")
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    data class CheckSessionItem(
        val id: String,
        val channelId: String,
        val name: String,
        val description: String,
        val status: String,
        val createdByLabel: String,
        val createdBySource: String,
        val totalSteps: Int,
        val completedSteps: Int,
        val members: List<String>,
        val createdAtIso: String,
        val updatedAtIso: String,
        val endedAtIso: String
    )

    private fun randomSessionSuffix(len: Int): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val rng = SecureRandom()
        val sb = StringBuilder(len)
        for (i in 0 until len) {
            sb.append(alphabet[rng.nextInt(alphabet.length)])
        }
        return sb.toString()
    }

    private fun readStringList(fields: JSONObject, key: String): List<String> {
        val out = mutableListOf<String>()
        val arr = fields.optJSONObject(key)
            ?.optJSONObject("arrayValue")
            ?.optJSONArray("values") ?: return out
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i)?.optString("stringValue", "").orEmpty().trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private fun readTimestampIso(fields: JSONObject, key: String): String {
        return fields.optJSONObject(key)?.optString("timestampValue", "").orEmpty()
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(64)
        for (b in digest) {
            sb.append(String.format(Locale.US, "%02x", b.toInt() and 0xff))
        }
        return sb.toString()
    }

    private fun computeEndProof(ownerSecret: String, sessionId: String): String {
        return sha256Hex("$ownerSecret:$sessionId")
    }

    private fun computeEndKeyHash(ownerSecret: String, sessionId: String): String {
        return sha256Hex(computeEndProof(ownerSecret, sessionId))
    }

    private fun parseCheckSessionDocument(
        docObj: JSONObject,
        fallbackChannelId: String
    ): CheckSessionItem? {
        val fullName = docObj.optString("name", "")
        val docId = fullName.substringAfterLast("/", "")
        val fields = docObj.optJSONObject("fields") ?: return null
        val sessionName = readString(fields, "name", "").trim()
        if (docId.isEmpty() || sessionName.isEmpty()) return null
        val creator = readString(fields, "createdByLabel", "Chủ phiên").ifBlank { "Chủ phiên" }
        val rawMembers = readStringList(fields, "members")
        return CheckSessionItem(
            id = docId,
            channelId = readString(fields, "channelId", fallbackChannelId),
            name = sessionName,
            description = readString(fields, "description", ""),
            status = if (readString(fields, "status", "active") == "completed") "completed" else "active",
            createdByLabel = creator,
            createdBySource = readString(fields, "createdBySource", "web"),
            totalSteps = readInt(fields, "totalSteps", 0).coerceAtLeast(0),
            completedSteps = readInt(fields, "completedSteps", 0).coerceAtLeast(0),
            members = if (rawMembers.isNotEmpty()) rawMembers else listOf(creator),
            createdAtIso = readTimestampIso(fields, "createdAt"),
            updatedAtIso = readTimestampIso(fields, "updatedAt"),
            endedAtIso = readTimestampIso(fields, "endedAt")
        )
    }

    fun fetchCheckSessions(
        context: Context,
        onResult: (List<CheckSessionItem>, String?) -> Unit
    ) {
        val appCtx = context.applicationContext
        val channelId = getChannelId(appCtx).trim()
        if (!QrAuthHelper.isValidChannelId(channelId)) {
            mainHandler.post { onResult(emptyList(), "Chưa có kênh phiên kiểm.") }
            return
        }
        val isJoined = QrAuthHelper.isInJoinedSession(appCtx)
        val joinedSessionId = QrAuthHelper.getJoinedSessionId(appCtx)
        val ownerSecret = QrAuthHelper.getOwnerSecret(appCtx)

        executor.execute {
            val (list, err) = if (isJoined) {
                if (QrAuthHelper.isValidCheckSessionId(joinedSessionId)) {
                    val (single, singleErr) = fetchSingleCheckSessionBlocking(channelId, joinedSessionId)
                    Pair(if (single != null) listOf(single) else emptyList(), singleErr)
                } else {
                    Pair(emptyList(), null)
                }
            } else {
                if (QrAuthHelper.isValidOwnerSecret(ownerSecret)) {
                    fetchOpenerCheckSessionsBlocking(channelId, ownerSecret)
                } else {
                    Pair(emptyList(), null)
                }
            }
            mainHandler.post { onResult(list, err) }
        }
    }

    private fun fetchSingleCheckSessionBlocking(
        channelId: String,
        sessionId: String
    ): Pair<CheckSessionItem?, String?> {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedCh = URLEncoder.encode(channelId, "UTF-8")
            val encodedSid = URLEncoder.encode(sessionId, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents/syncChannels/$encodedCh/sessions/$encodedSid?key=$encodedKey"
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code == 404) {
                return Pair(null, null)
            }
            val respText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return Pair(null, "Không thể tải phiên kiểm này (HTTP $code).")
            }
            val docObj = JSONObject(respText)
            Pair(parseCheckSessionDocument(docObj, channelId), null)
        } catch (e: Exception) {
            Pair(null, "Không thể tải phiên kiểm: ${e.message ?: "lỗi mạng"}")
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchSessionRegistryIdsBlocking(ownerSecret: String): Pair<List<String>, String?> {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedSecret = URLEncoder.encode(ownerSecret, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents/sessionRegistries/$encodedSecret?key=$encodedKey"
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code == 404) {
                return Pair(emptyList(), null)
            }
            val respText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return Pair(emptyList(), "Lỗi tải danh sách phiên của bạn (HTTP $code).")
            }
            val fields = JSONObject(respText).optJSONObject("fields") ?: return Pair(emptyList(), null)
            val ids = readStringList(fields, "sessionIds").filter { QrAuthHelper.isValidCheckSessionId(it) }
            Pair(ids, null)
        } catch (e: Exception) {
            Pair(emptyList(), "Không thể tải danh sách phiên kiểm: ${e.message ?: "lỗi mạng"}")
        } finally {
            conn?.disconnect()
        }
    }

    private fun syncSessionRegistryBlocking(
        ownerSecret: String,
        channelId: String,
        newSessionId: String
    ) {
        if (!QrAuthHelper.isValidOwnerSecret(ownerSecret) || !QrAuthHelper.isValidCheckSessionId(newSessionId)) return
        var conn: HttpURLConnection? = null
        try {
            val (existingIds, _) = fetchSessionRegistryIdsBlocking(ownerSecret)
            val merged = mutableListOf(newSessionId)
            for (id in existingIds) {
                if (id != newSessionId && merged.size < 50) {
                    merged.add(id)
                }
            }
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"
            val idValues = JSONArray()
            for (id in merged) {
                idValues.put(JSONObject().put("stringValue", id))
            }
            val fieldsObj = JSONObject().apply {
                put("channelId", JSONObject().put("stringValue", channelId))
                put("sessionIds", JSONObject().put("arrayValue", JSONObject().put("values", idValues)))
            }
            val updateObj = JSONObject().apply {
                put("name", "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/sessionRegistries/$ownerSecret")
                put("fields", fieldsObj)
            }
            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put(
                    "updateTransforms",
                    JSONArray().put(
                        JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME")
                    )
                )
            }
            val bodyBytes = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            conn.responseCode
        } catch (_: Exception) {
            // Non-blocking registry update
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchOpenerCheckSessionsBlocking(
        channelId: String,
        ownerSecret: String
    ): Pair<List<CheckSessionItem>, String?> {
        val (sessionIds, regErr) = fetchSessionRegistryIdsBlocking(ownerSecret)
        if (regErr != null) {
            return Pair(emptyList(), regErr)
        }
        if (sessionIds.isEmpty()) {
            return Pair(emptyList(), null)
        }
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:batchGet?key=$encodedKey"
            val docPaths = JSONArray()
            for (sid in sessionIds.take(50)) {
                docPaths.put("projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId/sessions/$sid")
            }
            val bodyBytes = JSONObject()
                .put("documents", docPaths)
                .toString()
                .toByteArray(Charsets.UTF_8)
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            val code = conn.responseCode
            val respText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val fallback = mutableListOf<CheckSessionItem>()
                for (sid in sessionIds.take(50)) {
                    val (single, _) = fetchSingleCheckSessionBlocking(channelId, sid)
                    if (single != null) fallback.add(single)
                }
                fallback.sortWith(
                    compareBy<CheckSessionItem> { if (it.status == "active") 0 else 1 }
                        .thenByDescending { it.updatedAtIso.ifBlank { it.createdAtIso } }
                )
                return Pair(fallback, null)
            }
            val rows = JSONArray(respText)
            val parsed = mutableListOf<CheckSessionItem>()
            for (i in 0 until rows.length()) {
                val docObj = rows.optJSONObject(i)?.optJSONObject("found") ?: continue
                val item = parseCheckSessionDocument(docObj, channelId)
                if (item != null) parsed.add(item)
            }
            parsed.sortWith(
                compareBy<CheckSessionItem> { if (it.status == "active") 0 else 1 }
                    .thenByDescending { it.updatedAtIso.ifBlank { it.createdAtIso } }
            )
            Pair(parsed, null)
        } catch (e: Exception) {
            Pair(emptyList(), "Không thể tải danh sách phiên kiểm: ${e.message ?: "lỗi mạng"}")
        } finally {
            conn?.disconnect()
        }
    }

    fun createCheckSession(
        context: Context,
        name: String,
        description: String,
        totalSteps: Int,
        allowedEmailsRaw: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        val appCtx = context.applicationContext
        if (QrAuthHelper.isInJoinedSession(appCtx)) {
            mainHandler.post { onResult(false, "Hãy rời phiên chung để tạo phiên mới trên tài khoản của bạn.") }
            return
        }
        val channelId = getChannelId(appCtx).trim()
        val cleanName = name.trim().take(80)
        val cleanDesc = description.trim().take(300)
        if (!QrAuthHelper.isValidChannelId(channelId)) {
            mainHandler.post { onResult(false, "Chưa đăng nhập hoặc chưa có kênh đồng bộ.") }
            return
        }
        if (cleanName.isEmpty()) {
            mainHandler.post { onResult(false, "Vui lòng nhập tên phiên kiểm.") }
            return
        }
        val creator = QrAuthHelper.getAccountLabel(appCtx).trim().ifBlank { "Android" }.take(80)
        val ownerSecret = QrAuthHelper.getOrCreateOwnerSecret(appCtx)
        val safeTotal = totalSteps.coerceIn(0, 100000)
        val sessionId = "chk_${System.currentTimeMillis().toString(36)}_${randomSessionSuffix(16)}"
        val allowedEmails = allowedEmailsRaw
            .split(",", ";", " ", "\n")
            .map { it.trim().lowercase(Locale.US).take(120) }
            .filter { it.length >= 3 && it.contains("@") }
            .distinct()
            .take(30)

        executor.execute {
            val (ok, msg) = createCheckSessionBlocking(
                channelId = channelId,
                sessionId = sessionId,
                ownerSecret = ownerSecret,
                name = cleanName,
                description = cleanDesc,
                creator = creator,
                totalSteps = safeTotal,
                allowedEmails = allowedEmails
            )
            if (ok) {
                syncSessionRegistryBlocking(ownerSecret, channelId, sessionId)
            }
            mainHandler.post { onResult(ok, msg) }
        }
    }

    private fun createCheckSessionBlocking(
        channelId: String,
        sessionId: String,
        ownerSecret: String,
        name: String,
        description: String,
        creator: String,
        totalSteps: Int,
        allowedEmails: List<String>
    ): Pair<Boolean, String> {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val memberValues = JSONArray().put(JSONObject().put("stringValue", creator))
            for (em in allowedEmails) {
                val shortLabel = em.substringBefore("@").ifBlank { em }.take(80)
                if (!shortLabel.equals(creator, ignoreCase = true) && memberValues.length() < 30) {
                    memberValues.put(JSONObject().put("stringValue", shortLabel))
                }
            }
            val emailValues = JSONArray()
            for (em in allowedEmails) {
                emailValues.put(JSONObject().put("stringValue", em))
            }
            val endKeyHash = computeEndKeyHash(ownerSecret, sessionId)

            val fieldsObj = JSONObject().apply {
                put("channelId", JSONObject().put("stringValue", channelId))
                put("name", JSONObject().put("stringValue", name))
                put("description", JSONObject().put("stringValue", description))
                put("status", JSONObject().put("stringValue", "active"))
                put("createdByLabel", JSONObject().put("stringValue", creator))
                put("createdBySource", JSONObject().put("stringValue", "android"))
                put("totalSteps", JSONObject().put("integerValue", totalSteps.toString()))
                put("completedSteps", JSONObject().put("integerValue", "0"))
                put("members", JSONObject().put("arrayValue", JSONObject().put("values", memberValues)))
                put(
                    "allowedEmails",
                    JSONObject().put(
                        "arrayValue",
                        if (emailValues.length() > 0) JSONObject().put("values", emailValues) else JSONObject()
                    )
                )
                put("endKeyHash", JSONObject().put("stringValue", endKeyHash))
            }

            val updateObj = JSONObject().apply {
                put(
                    "name",
                    "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId/sessions/$sessionId"
                )
                put("fields", fieldsObj)
            }

            val transforms = JSONArray().apply {
                put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
                put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
            }

            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put("updateTransforms", transforms)
            }

            val bodyBytes = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            val code = conn.responseCode
            if (code in 200..299) {
                Pair(true, "Đã tạo phiên kiểm: $name")
            } else {
                Pair(false, "Không thể tạo phiên kiểm (HTTP $code). Hãy chắc chắn tài khoản đã đồng bộ ít nhất 1 lần.")
            }
        } catch (e: Exception) {
            Pair(false, "Lỗi tạo phiên kiểm: ${e.message ?: "lỗi mạng"}")
        } finally {
            conn?.disconnect()
        }
    }

    fun endCheckSession(
        context: Context,
        sessionId: String,
        completedSteps: Int,
        totalSteps: Int,
        onResult: (Boolean, String) -> Unit
    ) {
        val appCtx = context.applicationContext
        if (QrAuthHelper.isInJoinedSession(appCtx)) {
            mainHandler.post { onResult(false, "Chỉ người mở phiên mới có quyền kết thúc phiên kiểm này.") }
            return
        }
        val channelId = getChannelId(appCtx).trim()
        val ownerSecret = QrAuthHelper.getOwnerSecret(appCtx)
        if (!QrAuthHelper.isValidChannelId(channelId) || sessionId.isBlank()) {
            mainHandler.post { onResult(false, "Thiếu thông tin phiên kiểm.") }
            return
        }
        if (!QrAuthHelper.isValidOwnerSecret(ownerSecret)) {
            mainHandler.post { onResult(false, "Chỉ thiết bị người mở phiên mới có thể kết thúc phiên này.") }
            return
        }
        val safeDone = completedSteps.coerceIn(0, 100000)
        val safeTotal = totalSteps.coerceIn(0, 100000)
        val endProof = computeEndProof(ownerSecret, sessionId)
        executor.execute {
            val (ok, msg) = endCheckSessionBlocking(channelId, sessionId, safeDone, safeTotal, endProof)
            mainHandler.post { onResult(ok, msg) }
        }
    }

    private fun endCheckSessionBlocking(
        channelId: String,
        sessionId: String,
        completedSteps: Int,
        totalSteps: Int,
        endProof: String
    ): Pair<Boolean, String> {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val fieldsObj = JSONObject().apply {
                put("status", JSONObject().put("stringValue", "completed"))
                put("completedSteps", JSONObject().put("integerValue", completedSteps.toString()))
                put("totalSteps", JSONObject().put("integerValue", totalSteps.toString()))
                put("endProof", JSONObject().put("stringValue", endProof))
            }

            val updateObj = JSONObject().apply {
                put(
                    "name",
                    "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId/sessions/$sessionId"
                )
                put("fields", fieldsObj)
            }

            val maskPaths = JSONArray().apply {
                put("status")
                put("completedSteps")
                put("totalSteps")
                put("endProof")
            }

            val transforms = JSONArray().apply {
                put(JSONObject().put("fieldPath", "endedAt").put("setToServerValue", "REQUEST_TIME"))
                put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
            }

            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put("updateMask", JSONObject().put("fieldPaths", maskPaths))
                put("updateTransforms", transforms)
            }

            val bodyBytes = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            val code = conn.responseCode
            if (code in 200..299) {
                Pair(true, "Đã kết thúc phiên kiểm.")
            } else {
                Pair(false, "Chỉ người mở phiên mới có quyền kết thúc phiên này (HTTP $code).")
            }
        } catch (e: Exception) {
            Pair(false, "Lỗi kết thúc phiên: ${e.message ?: "lỗi mạng"}")
        } finally {
            conn?.disconnect()
        }
    }

    fun appendMemberToSpecificSession(context: Context, sessionId: String, rawLabel: String) {
        val appCtx = context.applicationContext
        val channelId = getChannelId(appCtx).trim()
        val cleanLabel = rawLabel.trim().take(80)
        if (
            !QrAuthHelper.isValidChannelId(channelId) ||
            !QrAuthHelper.isValidCheckSessionId(sessionId) ||
            cleanLabel.isEmpty()
        ) {
            return
        }
        executor.execute {
            val (sess, _) = fetchSingleCheckSessionBlocking(channelId, sessionId)
            if (sess == null || sess.status != "active") return@execute
            val alreadyIn = sess.members.any { it.equals(cleanLabel, ignoreCase = true) }
            if (alreadyIn || sess.members.size >= 30) return@execute
            val nextMembers = (sess.members + cleanLabel).take(30)
            updateSessionMembersBlocking(channelId, sess.id, nextMembers)
        }
    }

    private fun updateSessionMembersBlocking(
        channelId: String,
        sessionId: String,
        members: List<String>
    ): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val urlStr =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val memberValues = JSONArray()
            for (m in members) {
                val clean = m.trim().take(80)
                if (clean.isNotEmpty()) {
                    memberValues.put(JSONObject().put("stringValue", clean))
                }
            }
            val fieldsObj = JSONObject().put(
                "members",
                JSONObject().put("arrayValue", JSONObject().put("values", memberValues))
            )
            val updateObj = JSONObject().apply {
                put(
                    "name",
                    "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId/sessions/$sessionId"
                )
                put("fields", fieldsObj)
            }
            val writeObj = JSONObject().apply {
                put("update", updateObj)
                put("updateMask", JSONObject().put("fieldPaths", JSONArray().put("members")))
                put(
                    "updateTransforms",
                    JSONArray().put(
                        JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME")
                    )
                )
            }
            val bodyBytes = JSONObject()
                .put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 4000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(bodyBytes) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun authenticateWithEmailPassword(
        context: Context,
        email: String,
        password: String,
        isSignUp: Boolean,
        onResult: (EmailAuthResult) -> Unit
    ) {
        val appCtx = context.applicationContext
        val cleanEmail = email.trim()
        val defaultRepo = AppUpdater.getGithubRepo(appCtx).trim()
        executor.execute {
            val res = performEmailPasswordAuth(cleanEmail, password, isSignUp, defaultRepo)
            mainHandler.post { onResult(res) }
        }
    }

    private fun performEmailPasswordAuth(
        email: String,
        password: String,
        isSignUp: Boolean,
        defaultRepo: String
    ): EmailAuthResult {
        var conn: HttpURLConnection? = null
        return try {
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val endpoint = if (isSignUp) "signUp" else "signInWithPassword"
            val urlStr =
                "https://identitytoolkit.googleapis.com/v1/accounts:$endpoint?key=$encodedKey"

            val payload = JSONObject().apply {
                put("email", email)
                put("password", password)
                put("returnSecureToken", true)
            }.toString().toByteArray(Charsets.UTF_8)

            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 9000
                readTimeout = 9000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(payload) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            conn = null

            if (code !in 200..299) {
                val rawErr = try {
                    JSONObject(body).optJSONObject("error")?.optString("message", "").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                return EmailAuthResult(
                    success = false,
                    message = mapFirebaseAuthError(rawErr, isSignUp)
                )
            }

            val root = JSONObject(body)
            val idToken = root.optString("idToken", "").trim()
            val uid = root.optString("localId", "").trim()
            val signedEmail = root.optString("email", email).trim().ifBlank { email }

            if (idToken.isEmpty() || uid.isEmpty()) {
                return EmailAuthResult(
                    success = false,
                    message = "Không nhận được mã phiên xác thực từ Firebase."
                )
            }

            fetchOrCreateUserSyncChannel(uid, idToken, signedEmail, defaultRepo)
        } catch (e: Exception) {
            val errMsg = e.message ?: "Không xác định"
            EmailAuthResult(
                success = false,
                message = "Lỗi kết nối mạng: $errMsg"
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun mapFirebaseAuthError(rawCode: String, isSignUp: Boolean): String {
        val code = rawCode.uppercase(Locale.US)
        return when {
            code.contains("INVALID_LOGIN_CREDENTIALS") ||
                code.contains("EMAIL_NOT_FOUND") ||
                code.contains("INVALID_PASSWORD") ->
                "Email hoặc mật khẩu không chính xác."
            code.contains("EMAIL_EXISTS") ->
                "Email này đã được đăng ký. Hãy chuyển sang tab Đăng nhập."
            code.contains("WEAK_PASSWORD") ->
                "Mật khẩu quá yếu. Vui lòng nhập tối thiểu 6 ký tự."
            code.contains("INVALID_EMAIL") ->
                "Địa chỉ email không hợp lệ."
            code.contains("OPERATION_NOT_ALLOWED") ->
                "Chưa bật phương thức Email/Mật khẩu trong Firebase Console."
            code.contains("TOO_MANY_ATTEMPTS") ->
                "Thử quá nhiều lần. Vui lòng đợi ít phút rồi thử lại."
            code.contains("USER_DISABLED") ->
                "Tài khoản này đã bị vô hiệu hóa."
            rawCode.isNotBlank() ->
                (if (isSignUp) "Đăng ký thất bại: " else "Đăng nhập thất bại: ") + rawCode
            else ->
                if (isSignUp) "Không thể tạo tài khoản. Vui lòng thử lại." else "Không thể đăng nhập. Vui lòng thử lại."
        }
    }

    private fun fetchOrCreateUserSyncChannel(
        uid: String,
        idToken: String,
        email: String,
        defaultRepo: String
    ): EmailAuthResult {
        var conn: HttpURLConnection? = null
        try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedUid = URLEncoder.encode(uid, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val getUrl =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents/workspaces/$encodedUid?key=$encodedKey"

            conn = (URL(getUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Accept", "application/json")
            }

            val code = conn.responseCode
            if (code == 200) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                conn = null
                val fields = JSONObject(body).optJSONObject("fields")
                if (fields != null) {
                    val existingChannel = readString(fields, "syncChannelId", "")
                    val existingRepo = readString(fields, "apkRepo", defaultRepo)
                    val existingOwnerSecret = readString(fields, "ownerSecret", "")
                    if (QrAuthHelper.isValidChannelId(existingChannel)) {
                        ensureSyncChannelMirrorsWorkspace(
                            uid = uid,
                            idToken = idToken,
                            channelId = existingChannel,
                            workspaceFields = fields,
                            fallbackRepo = existingRepo
                        )
                        return EmailAuthResult(
                            success = true,
                            channelId = existingChannel,
                            apkRepo = existingRepo,
                            email = email,
                            ownerSecret = existingOwnerSecret,
                            message = "Đăng nhập thành công!"
                        )
                    }
                }
            } else if (code != 404) {
                conn.disconnect()
                conn = null
                return EmailAuthResult(
                    success = false,
                    message = "Không thể tải không gian đồng bộ trên Firebase (HTTP $code)."
                )
            } else {
                conn.disconnect()
                conn = null
            }

            // Brand-new account: create both /workspaces/{uid} and /syncChannels/{channelId} atomically
            val newChannelId = generateRandomChannelId()
            val newOwnerSecret = QrAuthHelper.generateOwnerSecret()
            val safeRepo = defaultRepo.replace(Regex("[^a-zA-Z0-9_./-]"), "").take(120)
            val commitUrl =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"

            val defaultTapPoint = JSONObject().put(
                "mapValue",
                JSONObject().put(
                    "fields",
                    JSONObject().apply {
                        put("id", JSONObject().put("stringValue", "tap-default-1"))
                        put("label", JSONObject().put("stringValue", "Nút Xác nhận"))
                        put("xPercent", JSONObject().put("doubleValue", 50.0))
                        put("yPercent", JSONObject().put("doubleValue", 86.0))
                        put("holdMs", JSONObject().put("integerValue", "60"))
                        put("afterDelayMs", JSONObject().put("integerValue", "0"))
                    }
                )
            )
            val pointsArray = JSONObject().put(
                "arrayValue",
                JSONObject().put("values", JSONArray().put(defaultTapPoint))
            )

            val runnerConfigMap = JSONObject().put(
                "mapValue",
                JSONObject().put(
                    "fields",
                    JSONObject().apply {
                        put("intervalMs", JSONObject().put("integerValue", "1200"))
                        put("rowStep", JSONObject().put("integerValue", "1"))
                        put("repeatByQuantity", JSONObject().put("booleanValue", true))
                        put("qtyStep", JSONObject().put("integerValue", "1"))
                        put("blankFlashMs", JSONObject().put("integerValue", "150"))
                        put("formatMode", JSONObject().put("stringValue", "code_only"))
                        put("delimiter", JSONObject().put("stringValue", "|"))
                        put("loop", JSONObject().put("booleanValue", false))
                        put("beepEnabled", JSONObject().put("booleanValue", true))
                        put("qrSize", JSONObject().put("integerValue", "250"))
                        put("errorCorrection", JSONObject().put("stringValue", "M"))
                    }
                )
            )

            val autoClickProfileMap = JSONObject().put(
                "mapValue",
                JSONObject().put(
                    "fields",
                    JSONObject().apply {
                        put("screenWidth", JSONObject().put("integerValue", "1080"))
                        put("screenHeight", JSONObject().put("integerValue", "2400"))
                        put("syncWithQr", JSONObject().put("booleanValue", true))
                        put("customIntervalMs", JSONObject().put("integerValue", "1200"))
                        put("customTotalClicks", JSONObject().put("integerValue", "15"))
                        put("startDelayMs", JSONObject().put("integerValue", "3000"))
                        put("offsetAfterQrMs", JSONObject().put("integerValue", "250"))
                        put("randomJitterPx", JSONObject().put("integerValue", "3"))
                        put("points", pointsArray)
                    }
                )
            )

            val wsFields = JSONObject().apply {
                put("ownerId", JSONObject().put("stringValue", uid))
                put("syncChannelId", JSONObject().put("stringValue", newChannelId))
                put("apkRepo", JSONObject().put("stringValue", safeRepo))
                put("ownerSecret", JSONObject().put("stringValue", newOwnerSecret))
                put("items", JSONObject().put("arrayValue", JSONObject()))
                put("runnerConfig", runnerConfigMap)
                put("autoClickProfile", autoClickProfileMap)
            }

            val chFields = JSONObject().apply {
                put("ownerId", JSONObject().put("stringValue", uid))
                put("intervalMs", JSONObject().put("integerValue", "1200"))
                put("totalClicks", JSONObject().put("integerValue", "15"))
                put("startDelayMs", JSONObject().put("integerValue", "3000"))
                put("offsetAfterQrMs", JSONObject().put("integerValue", "250"))
                put("randomJitterPx", JSONObject().put("integerValue", "3"))
                put("screenWidth", JSONObject().put("integerValue", "1080"))
                put("screenHeight", JSONObject().put("integerValue", "2400"))
                put("productCount", JSONObject().put("integerValue", "0"))
                put("rowStep", JSONObject().put("integerValue", "1"))
                put("qtyStep", JSONObject().put("integerValue", "1"))
                put("repeatByQuantity", JSONObject().put("booleanValue", true))
                put("points", pointsArray)
                put("apkRepo", JSONObject().put("stringValue", safeRepo))
                put("items", JSONObject().put("arrayValue", JSONObject()))
                put("runnerConfig", runnerConfigMap)
                put("autoClickProfile", autoClickProfileMap)
            }

            val timestamps = JSONArray()
                .put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
                .put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))

            val wsWrite = JSONObject().apply {
                put(
                    "update",
                    JSONObject()
                        .put("name", "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/workspaces/$uid")
                        .put("fields", wsFields)
                )
                put("updateTransforms", timestamps)
            }

            val chWrite = JSONObject().apply {
                put(
                    "update",
                    JSONObject()
                        .put("name", "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$newChannelId")
                        .put("fields", chFields)
                )
                put("updateTransforms", timestamps)
            }

            val commitBytes = JSONObject()
                .put("writes", JSONArray().put(wsWrite).put(chWrite))
                .toString()
                .toByteArray(Charsets.UTF_8)

            conn = (URL(commitUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 9000
                readTimeout = 9000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(commitBytes) }

            val commitCode = conn.responseCode
            return if (commitCode in 200..299) {
                EmailAuthResult(
                    success = true,
                    channelId = newChannelId,
                    apkRepo = safeRepo,
                    email = email,
                    ownerSecret = newOwnerSecret,
                    message = "Khởi tạo tài khoản & đăng nhập thành công!"
                )
            } else {
                EmailAuthResult(
                    success = false,
                    message = "Không thể khởi tạo kênh đồng bộ trên Firebase (HTTP $commitCode)."
                )
            }
        } catch (e: Exception) {
            val errMsg = e.message ?: "Không xác định"
            return EmailAuthResult(
                success = false,
                message = "Lỗi khởi tạo kênh đồng bộ: $errMsg"
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun ensureSyncChannelMirrorsWorkspace(
        uid: String,
        idToken: String,
        channelId: String,
        workspaceFields: JSONObject,
        fallbackRepo: String
    ) {
        var checkConn: HttpURLConnection? = null
        var commitConn: HttpURLConnection? = null
        try {
            val encodedDb = URLEncoder.encode(DATABASE_ID, "UTF-8")
            val encodedCh = URLEncoder.encode(channelId, "UTF-8")
            val encodedKey = URLEncoder.encode(API_KEY, "UTF-8")
            val chGetUrl =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents/syncChannels/$encodedCh?key=$encodedKey"

            checkConn = (URL(chGetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Accept", "application/json")
            }
            val code = checkConn.responseCode
            val existingFields = if (code == 200) {
                val body = checkConn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body).optJSONObject("fields")
            } else {
                null
            }
            checkConn.disconnect()
            checkConn = null

            val alreadyHasItems = existingFields != null && existingFields.has("items")
            if (code == 200 && alreadyHasItems) {
                return
            }

            // Mirror authoritative workspace items/config into syncChannels so Web QR Login always loads identical data
            val itemsVal = workspaceFields.optJSONObject("items")
                ?: JSONObject().put("arrayValue", JSONObject())
            val itemsArr = itemsVal.optJSONObject("arrayValue")?.optJSONArray("values")
            val itemCount = itemsArr?.length() ?: 0

            val runnerMap = workspaceFields.optJSONObject("runnerConfig")
            val runnerFields = runnerMap?.optJSONObject("mapValue")?.optJSONObject("fields")
            val profileMap = workspaceFields.optJSONObject("autoClickProfile")
            val profileFields = profileMap?.optJSONObject("mapValue")?.optJSONObject("fields")

            val intervalMs = if (runnerFields != null) readLong(runnerFields, "intervalMs", 1200L) else 1200L
            val rowStep = if (runnerFields != null) readInt(runnerFields, "rowStep", 1) else 1
            val qtyStep = if (runnerFields != null) readInt(runnerFields, "qtyStep", 1) else 1
            val repeatByQty = runnerFields?.optJSONObject("repeatByQuantity")?.optBoolean("booleanValue", true) ?: true

            val startDelayMs = if (profileFields != null) readLong(profileFields, "startDelayMs", 3000L) else 3000L
            val offsetAfterQrMs = if (profileFields != null) readLong(profileFields, "offsetAfterQrMs", 250L) else 250L
            val randomJitterPx = if (profileFields != null) readInt(profileFields, "randomJitterPx", 3) else 3
            val screenWidth = if (profileFields != null) readInt(profileFields, "screenWidth", 1080) else 1080
            val screenHeight = if (profileFields != null) readInt(profileFields, "screenHeight", 2400) else 2400
            val customTotal = if (profileFields != null) readInt(profileFields, "customTotalClicks", 15) else 15
            val pointsVal = profileFields?.optJSONObject("points")
                ?: existingFields?.optJSONObject("points")
                ?: JSONObject().put(
                    "arrayValue",
                    JSONObject().put(
                        "values",
                        JSONArray().put(
                            JSONObject().put(
                                "mapValue",
                                JSONObject().put(
                                    "fields",
                                    JSONObject().apply {
                                        put("id", JSONObject().put("stringValue", "tap-default-1"))
                                        put("label", JSONObject().put("stringValue", "Nút Xác nhận"))
                                        put("xPercent", JSONObject().put("doubleValue", 50.0))
                                        put("yPercent", JSONObject().put("doubleValue", 86.0))
                                        put("holdMs", JSONObject().put("integerValue", "60"))
                                        put("afterDelayMs", JSONObject().put("integerValue", "0"))
                                    }
                                )
                            )
                        )
                    )
                )

            val safeRepo = readString(workspaceFields, "apkRepo", fallbackRepo)
                .replace(Regex("[^a-zA-Z0-9_./-]"), "")
                .take(120)

            val docPath = "projects/$PROJECT_ID/databases/$DATABASE_ID/documents/syncChannels/$channelId"
            val writeObj = if (code == 404) {
                val chFields = JSONObject().apply {
                    put("ownerId", JSONObject().put("stringValue", uid))
                    put("intervalMs", JSONObject().put("integerValue", intervalMs.coerceIn(200L, 60000L).toString()))
                    put("totalClicks", JSONObject().put("integerValue", customTotal.coerceIn(1, 100000).toString()))
                    put("startDelayMs", JSONObject().put("integerValue", startDelayMs.toString()))
                    put("offsetAfterQrMs", JSONObject().put("integerValue", offsetAfterQrMs.toString()))
                    put("randomJitterPx", JSONObject().put("integerValue", randomJitterPx.toString()))
                    put("screenWidth", JSONObject().put("integerValue", screenWidth.toString()))
                    put("screenHeight", JSONObject().put("integerValue", screenHeight.toString()))
                    put("productCount", JSONObject().put("integerValue", itemCount.toString()))
                    put("rowStep", JSONObject().put("integerValue", rowStep.toString()))
                    put("qtyStep", JSONObject().put("integerValue", qtyStep.toString()))
                    put("repeatByQuantity", JSONObject().put("booleanValue", repeatByQty))
                    put("points", pointsVal)
                    put("apkRepo", JSONObject().put("stringValue", safeRepo))
                    put("items", itemsVal)
                    if (runnerMap != null) put("runnerConfig", runnerMap)
                    if (profileMap != null) put("autoClickProfile", profileMap)
                }
                val ts = JSONArray()
                    .put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
                    .put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
                JSONObject().apply {
                    put("update", JSONObject().put("name", docPath).put("fields", chFields))
                    put("updateTransforms", ts)
                    put("currentDocument", JSONObject().put("exists", false))
                }
            } else {
                val patchFields = JSONObject().apply {
                    put("productCount", JSONObject().put("integerValue", itemCount.toString()))
                    put("items", itemsVal)
                    if (runnerMap != null) put("runnerConfig", runnerMap)
                    if (profileMap != null) put("autoClickProfile", profileMap)
                }
                val maskPaths = JSONArray().put("productCount").put("items")
                if (runnerMap != null) maskPaths.put("runnerConfig")
                if (profileMap != null) maskPaths.put("autoClickProfile")
                val ts = JSONArray()
                    .put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
                JSONObject().apply {
                    put("update", JSONObject().put("name", docPath).put("fields", patchFields))
                    put("updateMask", JSONObject().put("fieldPaths", maskPaths))
                    put("updateTransforms", ts)
                    put("currentDocument", JSONObject().put("exists", true))
                }
            }

            val commitUrl =
                "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/$encodedDb/documents:commit?key=$encodedKey"
            val payload = JSONObject().put("writes", JSONArray().put(writeObj))
                .toString()
                .toByteArray(Charsets.UTF_8)

            commitConn = (URL(commitUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            commitConn.outputStream.use { it.write(payload) }
            commitConn.responseCode
        } catch (_: Exception) {
            // Best-effort mirror; do not block login
        } finally {
            checkConn?.disconnect()
            commitConn?.disconnect()
        }
    }

    private fun generateRandomChannelId(): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val random = SecureRandom()
        val sb = StringBuilder("qrb_")
        repeat(20) {
            sb.append(alphabet[random.nextInt(alphabet.length)])
        }
        return sb.toString()
    }

    private fun readInt(fields: JSONObject, key: String, fallback: Int): Int {
        val obj = fields.optJSONObject(key) ?: return fallback
        if (obj.has("integerValue")) {
            return obj.optString("integerValue").toIntOrNull() ?: fallback
        }
        if (obj.has("doubleValue")) {
            return obj.optDouble("doubleValue", fallback.toDouble()).toInt()
        }
        return fallback
    }

    private fun readLong(fields: JSONObject, key: String, fallback: Long): Long {
        val obj = fields.optJSONObject(key) ?: return fallback
        if (obj.has("integerValue")) {
            return obj.optString("integerValue").toLongOrNull() ?: fallback
        }
        if (obj.has("doubleValue")) {
            return obj.optDouble("doubleValue", fallback.toDouble()).toLong()
        }
        return fallback
    }

    private fun readDouble(fields: JSONObject, key: String, fallback: Double): Double {
        val obj = fields.optJSONObject(key) ?: return fallback
        if (obj.has("doubleValue")) {
            return obj.optDouble("doubleValue", fallback)
        }
        if (obj.has("integerValue")) {
            return obj.optString("integerValue").toDoubleOrNull() ?: fallback
        }
        return fallback
    }

    private fun readString(fields: JSONObject, key: String, fallback: String): String {
        val obj = fields.optJSONObject(key) ?: return fallback
        val str = obj.optString("stringValue", "")
        return if (str.isNotEmpty()) str else fallback
    }

    private fun readBoolean(fields: JSONObject, key: String, fallback: Boolean): Boolean {
        val obj = fields.optJSONObject(key) ?: return fallback
        return if (obj.has("booleanValue")) obj.optBoolean("booleanValue", fallback) else fallback
    }
}
