package com.nessuno6.spotlight.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nessuno6.spotlight.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("name") val name: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("assets") val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
    @SerialName("name") val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    @SerialName("size") val size: Long = 0L,
)

data class UpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val releasePageUrl: String,
    val isUpdateAvailable: Boolean,
)

object GitHubUpdater {
    const val REPO_OWNER = "Nessuno6"
    const val REPO_NAME = "android-spotlight"
    const val REPO_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(currentVersion: String = BuildConfig.VERSION_NAME): Result<UpdateInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Android-Spotlight/$currentVersion")
                }

                val code = connection.responseCode
                if (code == 404) {
                    return@runCatching UpdateInfo(
                        currentVersion = currentVersion,
                        latestVersion = currentVersion,
                        releaseName = "v$currentVersion",
                        releaseNotes = "No published releases yet.",
                        apkDownloadUrl = null,
                        releasePageUrl = REPO_URL,
                        isUpdateAvailable = false,
                    )
                }
                if (code !in 200..299) {
                    throw IllegalStateException("GitHub API returned HTTP $code")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val release = json.decodeFromString<GitHubRelease>(body)
                val latestClean = normalizeVersion(release.tagName)
                val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }

                UpdateInfo(
                    currentVersion = currentVersion,
                    latestVersion = latestClean,
                    releaseName = release.name.ifBlank { release.tagName },
                    releaseNotes = release.body.ifBlank { "Bug fixes and improvements." },
                    apkDownloadUrl = apkAsset?.browserDownloadUrl,
                    releasePageUrl = release.htmlUrl.ifBlank { REPO_URL },
                    isUpdateAvailable = isNewerVersion(latestClean, currentVersion),
                )
            }
        }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        version: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "spotlight-$version.apk")
            if (outFile.exists()) outFile.delete()

            val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Android-Spotlight/${BuildConfig.VERSION_NAME}")
            }

            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("APK download failed (HTTP ${connection.responseCode})")
            }

            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            connection.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            onProgress(1f)
            outFile
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    fun normalizeVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V")

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val candParts = normalizeVersion(candidate).split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val curParts = normalizeVersion(current).split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(candParts.size, curParts.size)
        for (i in 0 until maxLen) {
            val c = candParts.getOrElse(i) { 0 }
            val cur = curParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        return false
    }
}
