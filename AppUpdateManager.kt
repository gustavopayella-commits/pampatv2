package com.pampatv.player.data.remote

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val fileId: String,
    val fileName: String,
    val downloadUrl: String
)

sealed class ApkDownloadResult {
    data class ReadyToInstall(
        val apkFile: File,
        val remoteVersionName: String?,
        val remoteVersionCode: Long?
    ) : ApkDownloadResult()

    data class AlreadyUpToDate(val remoteVersionCode: Long) : ApkDownloadResult()
    data class Failed(val message: String) : ApkDownloadResult()
}

object AppUpdateManager {
    private const val PREFS_NAME = "pampatv_update_v1"
    private const val KEY_COMPLETED_KEY = "completed_update_key"
    private const val KEY_COMPLETED_FILE_ID = "completed_file_id"
    private const val KEY_COMPLETED_FILE_NAMES = "completed_apk_file_names"
    private const val KEY_PENDING_KEY = "pending_update_key"
    private const val KEY_PENDING_FILE_NAME = "pending_apk_file_name"
    private const val KEY_PENDING_FROM_VERSION = "pending_from_version_code"
    private const val KEY_PENDING_LAST_UPDATE_TIME = "pending_last_update_time"

    private const val UPDATES_DIR = "updates"
    private const val DEFAULT_APK_FILE_NAME = "pampatv1.apk"
    private const val MIN_VALID_APK_BYTES = 100_000L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    fun normalizeApkName(fileName: String): String =
        fileName.trim().lowercase()

    fun updateIdentityKey(info: AppUpdateInfo): String =
        "${info.fileId.trim()}::${info.fileName.trim()}"

    fun sanitizeApkFileName(rawName: String): String {
        val cleaned = rawName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").trimStart('_')
        if (cleaned.isBlank()) return DEFAULT_APK_FILE_NAME
        return if (cleaned.lowercase().endsWith(".apk")) cleaned else "$cleaned.apk"
    }

    fun installedVersionCode(context: Context): Long =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        }.getOrDefault(1L)

    fun installedVersionName(context: Context): String =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")

    private fun installedLastUpdateTime(context: Context): Long =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)

    private fun loadCompletedNames(prefs: android.content.SharedPreferences): MutableSet<String> {
        val set = prefs.getStringSet(KEY_COMPLETED_FILE_NAMES, emptySet())
            .orEmpty()
            .map { normalizeApkName(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val legacyKey = prefs.getString(KEY_COMPLETED_KEY, null)
        if (!legacyKey.isNullOrBlank() && legacyKey.contains("::")) {
            val legacyName = normalizeApkName(legacyKey.substringAfter("::"))
            if (legacyName.isNotEmpty()) set.add(legacyName)
        }
        return set
    }

    fun confirmPendingInstallIfUpdated(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingKey = prefs.getString(KEY_PENDING_KEY, null) ?: return false
        val pendingFileName = prefs.getString(KEY_PENDING_FILE_NAME, null)
            ?.takeIf { it.isNotBlank() }
            ?: pendingKey.substringAfter("::", "")
        val fromVersion = prefs.getLong(KEY_PENDING_FROM_VERSION, -1L)
        val fromLastUpdate = prefs.getLong(KEY_PENDING_LAST_UPDATE_TIME, -1L)
        val curVersion = installedVersionCode(context)
        val curLastUpdate = installedLastUpdateTime(context)

        val wasUpdated = (fromVersion > 0L && curVersion > fromVersion) ||
            (fromLastUpdate > 0L && curLastUpdate > fromLastUpdate)

        if (wasUpdated) {
            val names = loadCompletedNames(prefs)
            val normName = normalizeApkName(pendingFileName)
            if (normName.isNotEmpty()) names.add(normName)

            prefs.edit()
                .putString(KEY_COMPLETED_KEY, pendingKey)
                .putString(KEY_COMPLETED_FILE_ID, pendingKey.substringBefore("::"))
                .putStringSet(KEY_COMPLETED_FILE_NAMES, names)
                .remove(KEY_PENDING_KEY)
                .remove(KEY_PENDING_FILE_NAME)
                .remove(KEY_PENDING_FROM_VERSION)
                .remove(KEY_PENDING_LAST_UPDATE_TIME)
                .apply()
            return true
        }
        return false
    }

    fun shouldPromptUpdate(context: Context, info: AppUpdateInfo): Boolean {
        confirmPendingInstallIfUpdated(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val targetName = normalizeApkName(info.fileName)
        if (targetName.isEmpty()) return false
        val completedNames = loadCompletedNames(prefs)
        return targetName !in completedNames
    }

    fun markUpdateNotNeeded(context: Context, info: AppUpdateInfo) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val names = loadCompletedNames(prefs)
        val normName = normalizeApkName(info.fileName)
        if (normName.isNotEmpty()) names.add(normName)

        prefs.edit()
            .putString(KEY_COMPLETED_KEY, updateIdentityKey(info))
            .putString(KEY_COMPLETED_FILE_ID, info.fileId)
            .putStringSet(KEY_COMPLETED_FILE_NAMES, names)
            .remove(KEY_PENDING_KEY)
            .remove(KEY_PENDING_FILE_NAME)
            .remove(KEY_PENDING_FROM_VERSION)
            .remove(KEY_PENDING_LAST_UPDATE_TIME)
            .apply()
    }

    fun markPendingInstall(context: Context, info: AppUpdateInfo) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_KEY, updateIdentityKey(info))
            .putString(KEY_PENDING_FILE_NAME, normalizeApkName(info.fileName))
            .putLong(KEY_PENDING_FROM_VERSION, installedVersionCode(context))
            .putLong(KEY_PENDING_LAST_UPDATE_TIME, installedLastUpdateTime(context))
            .apply()
    }

    fun canInstallPackages(context: Context): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    fun openUnknownSourcesSettings(context: Context): Boolean = runCatching {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun launchInstaller(context: Context, apkFile: File): String? {
        if (!apkFile.exists() || apkFile.length() < MIN_VALID_APK_BYTES) {
            return "El archivo APK descargado no existe o está incompleto."
        }
        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
        }.getOrElse {
            return "No se pudo preparar el archivo para el instalador (${it.message ?: "FileProvider"})."
        }

        val mime = "application/vnd.android.package-archive"
        val candidates = listOf(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                clipData = ClipData.newRawUri("APK", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, mime)
                clipData = ClipData.newRawUri("APK", uri)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in candidates) {
            val resolved = runCatching {
                context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
            resolved.forEach { info ->
                val pkg = info.activityInfo?.packageName
                if (!pkg.isNullOrBlank()) {
                    runCatching {
                        context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return null
        }

        return "No se encontró un instalador compatible en el dispositivo."
    }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (percent: Int?, status: String) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val safeFileName = sanitizeApkFileName(info.fileName)
        val dir = File(context.filesDir, UPDATES_DIR)
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext ApkDownloadResult.Failed("No se pudo preparar la carpeta de actualización.")
        }
        // Clean older APKs inside updates/
        dir.listFiles()?.forEach { f ->
            if (f.name != safeFileName) runCatching { f.delete() }
        }

        val targetFile = File(dir, safeFileName)
        val tempFile = File(dir, "$safeFileName.part")
        if (tempFile.exists()) tempFile.delete()

        val result = downloadUrlToFile(info.downloadUrl, info.fileName, tempFile, onProgress, allowHtmlConfirm = true)
        if (result != null) {
            tempFile.delete()
            return@withContext ApkDownloadResult.Failed(result)
        }

        if (!isValidZipHeader(tempFile) || tempFile.length() < MIN_VALID_APK_BYTES) {
            tempFile.delete()
            return@withContext ApkDownloadResult.Failed(
                "El archivo ${info.fileName} no pudo descargarse completo o Google Drive bloqueó el acceso."
            )
        }

        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        val archiveInfo = runCatching {
            context.packageManager.getPackageArchiveInfo(targetFile.absolutePath, 0)
        }.getOrNull()

        if (archiveInfo != null) {
            if (archiveInfo.packageName != context.packageName) {
                targetFile.delete()
                return@withContext ApkDownloadResult.Failed(
                    "El archivo ${info.fileName} no corresponde a PaMpA-TV."
                )
            }
            val remoteCode = archiveInfo.longVersionCode
            val currentCode = installedVersionCode(context)
            if (remoteCode in 1L until currentCode) {
                targetFile.delete()
                return@withContext ApkDownloadResult.AlreadyUpToDate(remoteCode)
            }
            return@withContext ApkDownloadResult.ReadyToInstall(
                apkFile = targetFile,
                remoteVersionName = archiveInfo.versionName,
                remoteVersionCode = remoteCode
            )
        }

        ApkDownloadResult.ReadyToInstall(
            apkFile = targetFile,
            remoteVersionName = null,
            remoteVersionCode = null
        )
    }

    private fun downloadUrlToFile(
        url: String,
        displayFileName: String,
        outputFile: File,
        onProgress: (percent: Int?, status: String) -> Unit,
        allowHtmlConfirm: Boolean
    ): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (compatible; PaMpA-TV/1.0)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return "Error al descargar $displayFileName (HTTP ${response.code})."
                }
                val body = response.body ?: return "Respuesta vacía del servidor."
                val contentType = response.header("Content-Type").orEmpty().lowercase()

                if (contentType.contains("text/html")) {
                    val html = body.string()
                    if (html.contains("accounts.google.com", ignoreCase = true) ||
                        html.contains("ServiceLogin", ignoreCase = true)
                    ) {
                        return "El archivo $displayFileName es privado en Google Drive. Cambiá el permiso a público."
                    }
                    if (allowHtmlConfirm) {
                        val confirmUrl = extractDriveConfirmUrl(url, html)
                        if (confirmUrl != null) {
                            return downloadUrlToFile(confirmUrl, displayFileName, outputFile, onProgress, allowHtmlConfirm = false)
                        }
                    }
                    return "Google Drive no entregó el archivo APK directamente."
                }

                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastReported = -1
                var lastStatusAt = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(outputFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReported && (pct == 100 || now - lastStatusAt >= 120L)) {
                                    lastReported = pct
                                    lastStatusAt = now
                                    val mbDone = downloaded / (1024f * 1024f)
                                    val mbTotal = totalBytes / (1024f * 1024f)
                                    onProgress(pct, String.format("Descargando... %.1f / %.1f MB (%d%%)", mbDone, mbTotal, pct))
                                }
                            } else if (now - lastStatusAt >= 250L) {
                                lastStatusAt = now
                                val mbDone = downloaded / (1024f * 1024f)
                                onProgress(null, String.format("Descargando... %.1f MB", mbDone))
                            }
                        }
                        output.flush()
                    }
                }
                null
            }
        } catch (e: Exception) {
            e.message ?: "No se pudo descargar la actualización."
        }
    }

    private fun extractDriveConfirmUrl(originalUrl: String, html: String): String? {
        val actionMatch = Regex("<form[^>]*action=\"([^\"]+)\"").find(html)
        val inputRegex = Regex("<input[^>]*name=\"([^\"]+)\"[^>]*value=\"([^\"]*)\"")
        val params = mutableMapOf<String, String>()
        inputRegex.findAll(html).forEach { match ->
            params[match.groupValues[1]] = match.groupValues[2]
        }

        if (actionMatch != null && params.containsKey("confirm")) {
            val base = actionMatch.groupValues[1].replace("&amp;", "&").toHttpUrlOrNull()
            if (base != null) {
                val builder = base.newBuilder()
                params.forEach { (k, v) -> builder.setQueryParameter(k, v) }
                return builder.build().toString()
            }
        }

        val confirmToken = Regex("""confirm=([0-9A-Za-z_-]+)""").find(html)?.groupValues?.get(1)
        val uuidToken = Regex("""uuid=([0-9A-Za-z_-]+)""").find(html)?.groupValues?.get(1)
        if (confirmToken != null) {
            val base = originalUrl.toHttpUrlOrNull() ?: return null
            val builder = base.newBuilder().setQueryParameter("confirm", confirmToken)
            if (uuidToken != null) builder.setQueryParameter("uuid", uuidToken)
            return builder.build().toString()
        }
        return null
    }

    private fun isValidZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { input ->
                val b0 = input.read()
                val b1 = input.read()
                b0 == 0x50 && b1 == 0x4B
            }
        }.getOrDefault(false)
    }
}
