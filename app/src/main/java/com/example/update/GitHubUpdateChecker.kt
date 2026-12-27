package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

sealed class UpdateCheckResult {
    data object Idle : UpdateCheckResult()
    data object Checking : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseNotes: String,
        val apkDownloadUrl: String,
        val assetName: String
    ) : UpdateCheckResult()
    data class Downloading(val progress: Int) : UpdateCheckResult()
    data class VerifiedAndReady(val apkFile: File, val latestVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases for a newer APK and verifies the downloaded APK's signing certificate
 * SHA-256 against the currently installed UV.ai APK BEFORE allowing installation.
 */
class GitHubUpdateChecker(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val repository: AppRepository
) {
    fun getCurrentVersionName(): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    suspend fun checkLatestRelease(repoSlug: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val clean = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        if (clean.isBlank() || !clean.contains("/")) {
            return@withContext UpdateCheckResult.Error("Enter a valid GitHub repo (owner/repo) first.")
        }

        val current = getCurrentVersionName()
        val url = "https://api.github.com/repos/$clean/releases/latest"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "UV.ai-Android/$current")
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("GitHub returned HTTP ${resp.code} for $clean")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val tagName = json.optString("tag_name").removePrefix("v").removePrefix("V").trim()
                val body = json.optString("body", "No release notes provided.")
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var assetName = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            assetName = name
                            break
                        }
                    }
                }

                repository.log("INFO", "Updater", "Checked $clean: current=$current, latest=$tagName")
                if (compareVersions(tagName, current) > 0 && apkUrl.isNotBlank()) {
                    UpdateCheckResult.UpdateAvailable(
                        currentVersion = current,
                        latestVersion = tagName,
                        releaseNotes = body,
                        apkDownloadUrl = apkUrl,
                        assetName = assetName
                    )
                } else {
                    UpdateCheckResult.UpToDate(current)
                }
            }
        } catch (e: Exception) {
            repository.log("ERROR", "Updater", "Update check failed: ${e.message}")
            UpdateCheckResult.Error(e.localizedMessage ?: "Failed to check GitHub releases")
        }
    }

    suspend fun downloadAndVerifyApk(
        apkUrl: String,
        latestVersion: String,
        onProgress: (Int) -> Unit
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "uv-ai-$latestVersion.apk")

        try {
            val req = Request.Builder().url(apkUrl).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("APK download failed (HTTP ${resp.code})")
                }
                val body = resp.body ?: return@withContext UpdateCheckResult.Error("Empty download body")
                val total = body.contentLength()
                body.byteStream().use { input ->
                    apkFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var copied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            copied += read
                            if (total > 0) {
                                onProgress(((copied * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }

            // CRITICAL: Verify downloaded APK signing certificate matches currently installed app
            val currentDigests = getInstalledAppSignatureDigests()
            val downloadedDigests = getArchiveSignatureDigests(apkFile.absolutePath)

            if (currentDigests.isEmpty() || downloadedDigests.isEmpty()) {
                apkFile.delete()
                return@withContext UpdateCheckResult.Error("Could not read APK signing certificate. Install aborted.")
            }

            val signatureMatches = downloadedDigests.any { it in currentDigests }
            if (!signatureMatches) {
                apkFile.delete()
                repository.log("ERROR", "Updater", "APK signature mismatch! File deleted.")
                return@withContext UpdateCheckResult.Error("APK signature mismatch with installed app. Update rejected for security.")
            }

            repository.log("INFO", "Updater", "APK v$latestVersion signature verified (SHA-256 matched)")
            UpdateCheckResult.VerifiedAndReady(apkFile, latestVersion)
        } catch (e: Exception) {
            apkFile.delete()
            repository.log("ERROR", "Updater", "Download/verify error: ${e.message}")
            UpdateCheckResult.Error(e.localizedMessage ?: "Failed to download and verify APK")
        }
    }

    fun launchInstaller(apkFile: File): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getInstalledAppSignatureDigests(): Set<String> {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
            extractDigests(info)
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun getArchiveSignatureDigests(apkPath: String): Set<String> {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
            } ?: return emptySet()
            extractDigests(info)
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun extractDigests(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()
        return sigs.map { sig -> sha256Hex(sig.toByteArray()) }.toSet()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun compareVersions(a: String, b: String): Int {
        val partsA = a.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
