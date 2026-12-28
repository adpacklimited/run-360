package com.example.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val version: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String,
)

/**
 * Checks GitHub Releases for a newer version of RUN 360.
 * Uses only HTTPS calls to `adpacklimited/run-360` and validates release URLs strictly.
 *
 * Play Creator Program compliant: opens the verified HTTPS release link via Android's
 * zero-permission browser intent rather than declaring REQUEST_INSTALL_PACKAGES or PackageInstaller.
 */
object AppUpdateChecker {

    const val RELEASE_API_URL = "https://api.github.com/repos/adpacklimited/run-360/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/adpacklimited/run-360/releases/latest"
    const val ALLOWED_REPO_HTTPS_PREFIX = "https://github.com/adpacklimited/run-360/"
    const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // 12 hours

    fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .trim()
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(".").map { part ->
            part.trim().takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    /**
     * Compares two version strings part by part as integers.
     * Example: `compareVersions("1.0.10", "1.0.9") > 0`, `compareVersions("1.2", "1.2.0") == 0`.
     */
    fun compareVersions(a: String, b: String): Int {
        val pa = parseVersionParts(a)
        val pb = parseVersionParts(b)
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isNewerVersion(installedVersion: String, remoteVersion: String): Boolean {
        if (remoteVersion.isBlank()) return false
        return compareVersions(remoteVersion, installedVersion) > 0
    }

    fun shouldCheckAutomatically(lastCheckMs: Long, nowMs: Long): Boolean {
        if (lastCheckMs <= 0L) return true
        return (nowMs - lastCheckMs) >= CHECK_INTERVAL_MS
    }

    fun isAllowedDownloadUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith(ALLOWED_REPO_HTTPS_PREFIX, ignoreCase = false)
    }

    fun parseLatestReleaseJson(jsonText: String): ReleaseInfo? {
        return try {
            val root = JSONObject(jsonText)
            val tagName = root.optString("tag_name").trim()
            if (tagName.isBlank()) return null
            val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
            val htmlUrlRaw = root.optString("html_url").trim()
            val releasePageUrl = if (isAllowedDownloadUrl(htmlUrlRaw)) htmlUrlRaw else RELEASES_PAGE_URL

            val expectedVersionedName = "RUN-360-v$cleanVersion.apk"
            var versionedUrl = ""
            var fallbackApkUrl = ""
            val assets = root.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").trim()
                    val dlUrl = asset.optString("browser_download_url").trim()
                    if (!isAllowedDownloadUrl(dlUrl)) continue
                    if (name.equals(expectedVersionedName, ignoreCase = true)) {
                        versionedUrl = dlUrl
                        break
                    } else if (name.equals("RUN-360.apk", ignoreCase = true) || name.endsWith(".apk", ignoreCase = true)) {
                        if (fallbackApkUrl.isBlank()) fallbackApkUrl = dlUrl
                    }
                }
            }
            val chosenUrl = versionedUrl.ifBlank { fallbackApkUrl }.ifBlank { releasePageUrl }
            if (!isAllowedDownloadUrl(chosenUrl)) return null
            ReleaseInfo(
                version = cleanVersion,
                releasePageUrl = releasePageUrl,
                apkDownloadUrl = chosenUrl,
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchLatestRelease(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(RELEASE_API_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "RUN-360-Android")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            Result.success(parseLatestReleaseJson(body))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
