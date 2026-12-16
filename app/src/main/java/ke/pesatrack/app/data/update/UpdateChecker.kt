package ke.pesatrack.app.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ke.pesatrack.app.BuildConfig

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: List<String>,
    val notesSw: List<String>,
    val publishedAt: String? = null
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

class UpdateSecurityException(message: String) : IOException(message)

/**
 * Reads the small update manifest committed to the public PesaTraQ GitHub repository.
 * Financial data is never sent: the only network requests are this manifest and the
 * signed APK the user chooses to download.
 */
object UpdateManifest {
    fun parse(json: String): UpdateInfo {
        val root = JSONObject(json)
        val versionCode = root.optInt("versionCode", -1)
        require(versionCode > 0) { "The update manifest has an invalid version code" }
        val versionName = root.optString("versionName").trim()
        require(versionName.isNotEmpty()) { "The update manifest has no version name" }
        val apkUrl = root.optString("apkUrl").trim()
        require(apkUrl.startsWith("https://")) { "The update download link must use HTTPS" }
        val sha256 = root.optString("sha256").trim().lowercase()
        require(sha256.matches(Regex("^[a-f0-9]{64}$"))) {
            "The update manifest has an invalid SHA-256 digest"
        }
        val notes = root.optJSONArray("notes").toStringList()
        val notesSw = root.optJSONArray("notesSw").toStringList().ifEmpty { notes }
        return UpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            sha256 = sha256,
            notes = notes,
            notesSw = notesSw,
            publishedAt = root.optString("publishedAt").trim().takeIf { it.isNotEmpty() }
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                optString(index).trim().takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
    }
}

class UpdateChecker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE

    suspend fun check(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val info = fetchManifest()
            if (info.versionCode <= currentVersionCode) {
                UpdateCheckResult.UpToDate
            } else {
                UpdateCheckResult.Available(info)
            }
        } catch (error: Exception) {
            UpdateCheckResult.Failed(error.localizedMessage ?: error.javaClass.simpleName)
        }
    }

    /** True when the user already declined this exact release from the startup prompt. */
    fun isDeclined(versionCode: Int): Boolean =
        preferences().getInt(KEY_DECLINED_VERSION, 0) >= versionCode

    fun decline(versionCode: Int) {
        preferences().edit().putInt(KEY_DECLINED_VERSION, versionCode).apply()
    }

    private fun preferences() =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    suspend fun download(
        info: UpdateInfo,
        onProgress: suspend (received: Long, total: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, UPDATE_DIRECTORY).apply { mkdirs() }
        directory.listFiles()?.forEach { it.delete() }
        val target = File(directory, "PesaTraQ-${info.versionCode}.apk")
        val temporary = File(directory, "PesaTraQ-${info.versionCode}.part")
        val digest = MessageDigest.getInstance("SHA-256")
        var received = 0L
        val connection = openConnection(info.apkUrl)
        try {
            val response = connection.responseCode
            if (response !in 200..299) {
                throw IOException("GitHub returned HTTP $response")
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        received += read
                        if (received > MAX_DOWNLOAD_BYTES) {
                            throw IOException("The update file is too large")
                        }
                        onProgress(received, total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        val actual = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        if (!actual.equals(info.sha256, ignoreCase = true)) {
            temporary.delete()
            throw UpdateSecurityException("The downloaded update did not match the official SHA-256 digest")
        }
        if (!temporary.renameTo(target)) {
            temporary.delete()
            throw IOException("Could not save the downloaded update")
        }
        verifyApk(target, info)
        target
    }

    fun canInstallPackages(): Boolean = try {
        context.packageManager.canRequestPackageInstalls()
    } catch (_: SecurityException) {
        false
    }

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun install(file: File): Boolean {
        if (!canInstallPackages()) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun fetchManifest(): UpdateInfo {
        var lastError: Exception? = null
        for (baseUrl in MANIFEST_URLS) {
            try {
                val url = "$baseUrl?ts=${System.currentTimeMillis()}"
                return UpdateManifest.parse(fetchText(url))
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: IOException("Could not reach the update server")
    }

    private fun fetchText(url: String): String {
        val connection = openConnection(url)
        try {
            val response = connection.responseCode
            if (response !in 200..299) {
                throw IOException("GitHub returned HTTP $response")
            }
            val text = connection.inputStream.bufferedReader().use { reader ->
                reader.readText()
            }
            if (text.length > MAX_MANIFEST_CHARS) {
                throw IOException("The update manifest is too large")
            }
            return text
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json, application/octet-stream")
            setRequestProperty("User-Agent", "PesaTraQ-Android/${BuildConfig.VERSION_NAME}")
        }

    private fun verifyApk(file: File, info: UpdateInfo) {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw UpdateSecurityException("The downloaded file is not a valid APK")
        if (archive.packageName != context.packageName) {
            throw UpdateSecurityException("The downloaded APK belongs to another app")
        }
        val archiveVersion = if (Build.VERSION.SDK_INT >= 28) {
            archive.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archive.versionCode.toLong()
        }
        if (archiveVersion != info.versionCode.toLong()) {
            throw UpdateSecurityException("The downloaded APK version does not match the manifest")
        }
        if (archiveVersion <= currentVersionCode.toLong()) {
            throw UpdateSecurityException("The downloaded APK is not newer than the installed version")
        }
        val installed = packageSignatures(
            context.packageManager.getPackageInfo(context.packageName, flags)
        )
        val downloaded = packageSignatures(archive)
        if (installed.isEmpty() || downloaded.isEmpty() || installed != downloaded) {
            throw UpdateSecurityException("The downloaded APK is not signed by PesaTraQ")
        }
    }

    private fun packageSignatures(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures
            ?.map { signature ->
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { byte -> "%02x".format(byte) }
            }
            ?.toSet()
            .orEmpty()
    }

    private companion object {
        const val PREFERENCES_NAME = "pesatraq_updates"
        const val KEY_DECLINED_VERSION = "declined_version_code"
        const val UPDATE_DIRECTORY = "updates"
        const val MAX_MANIFEST_CHARS = 64 * 1024
        const val MAX_DOWNLOAD_BYTES = 100L * 1024 * 1024
        val MANIFEST_URLS = listOf(
            "https://raw.githubusercontent.com/dakan29/PesaTraq/main/update.json",
            "https://pesatraq.vercel.app/update.json",
            "https://dakan29.github.io/PesaTraq/update.json"
        )
    }
}
