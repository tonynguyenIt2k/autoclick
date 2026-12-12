package com.qrbatch.autoclick

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object AppUpdater {

    const val CURRENT_VERSION_NAME = "1.10.12"
    const val CURRENT_VERSION_CODE = 33
    const val DEFAULT_GITHUB_REPO = "tonynguyenit2k/autoclick"

    private const val PREFS_NAME = "qrbatch_updater_prefs"
    private const val KEY_GITHUB_REPO = "github_repo"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    data class UpdateInfo(
        val hasUpdate: Boolean,
        val latestVersion: String = CURRENT_VERSION_NAME,
        val downloadUrl: String = "",
        val releaseNotes: String = "",
        val statusMessage: String = "",
        val assetSizeBytes: Long = 0L
    )

    fun getGithubRepo(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_GITHUB_REPO, DEFAULT_GITHUB_REPO).orEmpty().trim()
        return if (saved.contains("/")) saved else DEFAULT_GITHUB_REPO
    }

    fun saveGithubRepo(context: Context, repo: String) {
        val cleaned = repo.trim()
        if (cleaned.contains("/")) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_GITHUB_REPO, cleaned)
                .apply()
        }
    }

    fun compareVersions(remote: String, current: String): Int {
        val a = remote.trim().removePrefix("v").removePrefix("V").split(".")
            .map { it.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0 }
        val b = current.trim().removePrefix("v").removePrefix("V").split(".")
            .map { it.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0 }
        val maxLen = maxOf(a.size, b.size, 3)
        for (i in 0 until maxLen) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun checkForUpdate(
        context: Context,
        fbVersionName: String = "",
        fbVersionCode: Int = 0,
        fbDownloadUrl: String = "",
        onResult: (UpdateInfo) -> Unit
    ) {
        val appCtx = context.applicationContext
        val repo = getGithubRepo(appCtx)

        executor.execute {
            var bestInfo: UpdateInfo? = null

            // 1. Check Firebase-synced release info first if provided
            if (fbDownloadUrl.startsWith("https://")) {
                val fbNewer = if (fbVersionName.isNotBlank()) {
                    compareVersions(fbVersionName, CURRENT_VERSION_NAME) > 0
                } else {
                    fbVersionCode > CURRENT_VERSION_CODE
                }
                if (fbNewer) {
                    bestInfo = UpdateInfo(
                        hasUpdate = true,
                        latestVersion = fbVersionName.ifBlank { "v$fbVersionCode" },
                        downloadUrl = fbDownloadUrl,
                        releaseNotes = "Phiên bản mới đã được phát hành cho QRBatch Auto Click.",
                        statusMessage = "Có phiên bản mới ${fbVersionName.ifBlank { "v$fbVersionCode" }}"
                    )
                }
            }

            // 2. Check GitHub Releases latest API
            val ghInfo = fetchGithubLatest(repo)
            if (ghInfo != null && ghInfo.hasUpdate) {
                if (bestInfo == null || compareVersions(ghInfo.latestVersion, bestInfo.latestVersion) >= 0) {
                    bestInfo = ghInfo
                }
            } else if (bestInfo == null && ghInfo != null) {
                bestInfo = ghInfo
            }

            val finalInfo = bestInfo ?: UpdateInfo(
                hasUpdate = false,
                latestVersion = CURRENT_VERSION_NAME,
                statusMessage = "Bạn đang dùng bản mới nhất (v$CURRENT_VERSION_NAME)."
            )
            mainHandler.post { onResult(finalInfo) }
        }
    }

    private fun fetchGithubLatest(repo: String): UpdateInfo? {
        if (!repo.contains("/")) return null
        var conn: HttpURLConnection? = null
        val apiResult = try {
            val url = URL("https://api.github.com/repos/$repo/releases/latest")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "QRBatchAutoClick/$CURRENT_VERSION_NAME")
            }
            if (conn.responseCode != 200) {
                null
            } else {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val cleanVer = tag.removePrefix("v").removePrefix("V")
                val notes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets")

                var apkUrl = ""
                var apkSizeBytes = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val dl = asset.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                            apkUrl = dl
                            apkSizeBytes = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (apkUrl.isEmpty()) {
                    null
                } else {
                    val isNewer = compareVersions(cleanVer, CURRENT_VERSION_NAME) > 0
                    UpdateInfo(
                        hasUpdate = isNewer,
                        latestVersion = cleanVer.ifBlank { CURRENT_VERSION_NAME },
                        downloadUrl = apkUrl,
                        releaseNotes = notes,
                        statusMessage = if (isNewer) {
                            "Có phiên bản mới v$cleanVer (hiện tại v$CURRENT_VERSION_NAME)"
                        } else {
                            "Bạn đang dùng bản mới nhất (v$CURRENT_VERSION_NAME)."
                        },
                        assetSizeBytes = apkSizeBytes
                    )
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
        return apiResult ?: fetchGithubLatestViaRedirect(repo)
    }

    private fun fetchGithubLatestViaRedirect(repo: String): UpdateInfo? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://github.com/$repo/releases/latest")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "QRBatchAutoClick/$CURRENT_VERSION_NAME")
            }
            val code = conn.responseCode
            val location = conn.getHeaderField("Location").orEmpty()
            if (code !in 301..308 || !location.contains("/releases/tag/")) {
                return null
            }
            val tag = location.substringAfter("/releases/tag/").substringBefore("?").substringBefore("#").trim()
            if (tag.isEmpty()) return null
            val cleanVer = tag.removePrefix("v").removePrefix("V")
            val apkUrl = "https://github.com/$repo/releases/download/$tag/QRBatch-AutoClick.apk"
            val isNewer = compareVersions(cleanVer, CURRENT_VERSION_NAME) > 0
            UpdateInfo(
                hasUpdate = isNewer,
                latestVersion = cleanVer.ifBlank { CURRENT_VERSION_NAME },
                downloadUrl = apkUrl,
                releaseNotes = "Phiên bản v$cleanVer đã phát hành trên GitHub Releases.",
                statusMessage = if (isNewer) {
                    "Có phiên bản mới v$cleanVer (hiện tại v$CURRENT_VERSION_NAME)"
                } else {
                    "Bạn đang dùng bản mới nhất (v$CURRENT_VERSION_NAME)."
                }
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun formatMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    fun launchApkInstaller(activity: Activity, outFile: File): Pair<Boolean, String> {
        if (!outFile.exists()) {
            return Pair(false, "Không tìm thấy tệp APK đã tải. Vui lòng tải lại.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(
                activity,
                "Hãy bật “Cho phép từ nguồn này” rồi quay lại bấm Cài đặt ngay.",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivity(intent)
            return Pair(false, "Vui lòng bật quyền cài đặt từ nguồn này rồi bấm Cài đặt ngay.")
        }

        return try {
            val apkUri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                outFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("apk", apkUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                @Suppress("DEPRECATION")
                val resList = activity.packageManager.queryIntentActivities(
                    installIntent,
                    PackageManager.MATCH_DEFAULT_ONLY
                )
                for (ri in resList) {
                    activity.grantUriPermission(
                        ri.activityInfo.packageName,
                        apkUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            } catch (_: Exception) {
            }
            try {
                activity.startActivity(installIntent)
            } catch (_: Exception) {
                @Suppress("DEPRECATION")
                val fallbackIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                    data = apkUri
                    clipData = ClipData.newRawUri("apk", apkUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                activity.startActivity(fallbackIntent)
            }
            Pair(true, "Đã mở trình cài đặt hệ thống!")
        } catch (installErr: Exception) {
            val errMsg = installErr.message ?: "Không mở được trình cài đặt."
            Pair(false, "Lỗi mở trình cài đặt: $errMsg")
        }
    }

    fun downloadAndInstallApk(
        activity: Activity,
        apkUrl: String,
        onProgress: (Int, Long, Long) -> Unit,
        onFinished: (Boolean, File?, String) -> Unit
    ) {
        if (!apkUrl.startsWith("https://")) {
            onFinished(false, null, "Liên kết APK không hợp lệ.")
            return
        }

        executor.execute {
            try {
                val extDownloads = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                val updatesDir = if (extDownloads != null) {
                    extDownloads.apply { mkdirs() }
                } else {
                    File(activity.cacheDir, "updates").apply { mkdirs() }
                }
                val outFile = File(updatesDir, "QRBatch-AutoClick-update.apk")
                if (outFile.exists()) outFile.delete()

                var currentUrl = apkUrl.trim()
                var conn: HttpURLConnection? = null
                var redirects = 0

                while (redirects < 10) {
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = 15000
                        readTimeout = 60000
                        setRequestProperty("Accept", "application/octet-stream, */*")
                        setRequestProperty("User-Agent", "QRBatchAutoClick/$CURRENT_VERSION_NAME")
                    }
                    val code = conn.responseCode
                    if (code in 301..303 || code == 307 || code == 308) {
                        val nextLoc = conn.getHeaderField("Location") ?: break
                        conn.disconnect()
                        currentUrl = URL(URL(currentUrl), nextLoc).toString()
                        redirects++
                    } else {
                        break
                    }
                }

                val activeConn = conn ?: throw Exception("Không mở được kết nối tải APK.")
                if (activeConn.responseCode != 200) {
                    val errCode = activeConn.responseCode
                    activeConn.disconnect()
                    throw Exception("Máy chủ trả về lỗi HTTP $errCode")
                }

                val totalBytes = activeConn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(16384)
                var lastPct = -1
                var lastEmitBytes = 0L

                activeConn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val pct = if (totalBytes > 0) {
                                ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (pct != lastPct || downloaded - lastEmitBytes >= 65536L) {
                                lastPct = pct
                                lastEmitBytes = downloaded
                                val snapDone = downloaded
                                val snapTotal = if (totalBytes > 0) totalBytes else snapDone
                                mainHandler.post { onProgress(pct, snapDone, snapTotal) }
                            }
                        }
                        output.flush()
                    }
                }
                activeConn.disconnect()

                if (!outFile.exists() || outFile.length() < 200_000L) {
                    throw Exception("Tệp APK tải về chưa đầy đủ (${outFile.length()} bytes). Hãy thử lại hoặc tải bằng trình duyệt.")
                }

                // Verify APK starts with ZIP magic bytes ('P','K')
                val header = ByteArray(2)
                FileInputStream(outFile).use { it.read(header) }
                if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
                    throw Exception("Tệp tải về không phải định dạng .apk hợp lệ.")
                }

                val pkgInfo = try {
                    @Suppress("DEPRECATION")
                    activity.packageManager.getPackageArchiveInfo(outFile.absolutePath, 0)
                } catch (_: Exception) {
                    null
                }
                if (pkgInfo == null) {
                    throw Exception("Không đọc được gói cài đặt APK. Hãy thử tải trực tiếp bằng trình duyệt.")
                }

                val finalSize = outFile.length()
                mainHandler.post {
                    onProgress(100, finalSize, finalSize)
                    onFinished(true, outFile, "Đã tải xong bản cập nhật!")
                }
            } catch (e: Exception) {
                val errMsg = e.message ?: "Không tải được tệp APK."
                mainHandler.post {
                    onFinished(false, null, "Tải cập nhật thất bại: $errMsg")
                }
            }
        }
    }
}
