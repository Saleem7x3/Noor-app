package com.creationers.noorprayer.domain

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class AppUpdateInfo(
    val latestVersionTag: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String? = null,
    val publishedAt: String
) {
    val preferredOpenUrl: String
        get() = apkDownloadUrl?.takeIf { it.isNotBlank() } ?: releasePageUrl

    val resolvedApkFileName: String
        get() = AppUpdateDownloader.sanitizeApkFileName(apkFileName, latestVersionTag)
}

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult()
    data class UpToDate(val latestTag: String, val currentVersion: String) : AppUpdateCheckResult()
    data object NoReleasesPublished : AppUpdateCheckResult()
    data class Error(val message: String) : AppUpdateCheckResult()
}

@Immutable
sealed class UpdateCheckUiState {
    @Immutable
    data object Idle : UpdateCheckUiState()
    @Immutable
    data object Checking : UpdateCheckUiState()
    @Immutable
    data class UpToDate(val latestTag: String) : UpdateCheckUiState()
    @Immutable
    data object NoReleasesPublished : UpdateCheckUiState()
    @Immutable
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckUiState()
    @Immutable
    data class Error(val message: String) : UpdateCheckUiState()
}

/**
 * GitHub Releases update checker fixed to the official Saleem7x3/Noor-app stable releases feed
 * (/releases/latest). Compares published release tags against the installed app version and
 * extracts the direct APK asset URL for zero-permission in-app DownloadManager downloads.
 */
object AppUpdateChecker {

    const val OFFICIAL_REPO_SLUG = "Saleem7x3/Noor-app"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$OFFICIAL_REPO_SLUG/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$OFFICIAL_REPO_SLUG/releases"
    const val LATEST_RELEASE_PAGE_URL = "https://github.com/$OFFICIAL_REPO_SLUG/releases/latest"

    const val WEEKLY_CHECK_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
    const val APP_OPEN_CHECK_COOLDOWN_MS = 12L * 60L * 60L * 1000L

    private val BUILD_NUMBER_REGEX = Regex("build[._-]?(\\d+)", RegexOption.IGNORE_CASE)

    /**
     * Compares a GitHub release tag (e.g. "v1.1.0", "1.2", or "v1.0-build.8-abc1234")
     * against the locally installed [currentVersionName] and [currentVersionCode].
     */
    fun isRemoteVersionNewer(
        remoteTag: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): Boolean {
        val remoteSemver = extractSemverTriplet(remoteTag)
        val localSemver = extractSemverTriplet(currentVersionName)

        if (remoteSemver != null && localSemver != null) {
            for (i in 0 until 3) {
                if (remoteSemver[i] > localSemver[i]) return true
                if (remoteSemver[i] < localSemver[i]) return false
            }
            // Same semver: check CI build number if tag follows vX.Y-build.N-sha
            val remoteBuild = BUILD_NUMBER_REGEX.find(remoteTag)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (remoteBuild != null && remoteBuild > currentVersionCode) {
                return true
            }
            return false
        }

        val normalizedRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val normalizedLocal = currentVersionName.trim().removePrefix("v").removePrefix("V")
        return normalizedRemote.isNotBlank() && normalizedRemote != normalizedLocal
    }

    internal fun extractSemverTriplet(versionText: String): IntArray? {
        val stripped = versionText.trim().removePrefix("v").removePrefix("V")
        val match = Regex("^(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?").find(stripped) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        val patch = match.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
        return intArrayOf(major, minor, patch)
    }

    internal fun parseGitHubReleaseJson(jsonText: String): AppUpdateInfo? {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
            return null
        }

        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isBlank()) return null

        val releaseTitle = root.optString("name", "").trim().ifBlank { "Noor Prayer $tagName" }
        val rawBody = root.optString("body", "").trim()
        val htmlUrl = root.optString("html_url", "").trim().ifBlank { LATEST_RELEASE_PAGE_URL }
        val publishedAt = root.optString("published_at", "").trim()

        var apkUrl: String? = null
        var apkName: String? = null
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim()
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    val isLegacyHelper = name.contains("legacy", ignoreCase = true) ||
                        name.contains("exporter", ignoreCase = true)
                    if (isLegacyHelper) continue
                    val isPreferredName = name.startsWith("NoorPrayer", ignoreCase = true)
                    if (apkUrl == null || isPreferredName) {
                        apkUrl = downloadUrl
                        apkName = name
                        if (isPreferredName) break
                    }
                }
            }
        }

        return AppUpdateInfo(
            latestVersionTag = tagName,
            releaseTitle = releaseTitle,
            releaseNotes = summarizeReleaseNotes(rawBody),
            releasePageUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            publishedAt = publishedAt
        )
    }

    internal fun summarizeReleaseNotes(rawMarkdown: String): String {
        if (rawMarkdown.isBlank()) {
            return "Includes the latest prayer engine improvements, fixes, and polish."
        }
        val cleanedLines = rawMarkdown
            .lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("### ")
                    .removePrefix("## ")
                    .removePrefix("# ")
                    .replace("**", "")
                    .replace("`", "")
            }
            .filter { it.isNotBlank() && !it.contains("SHA-256", ignoreCase = true) }
            .take(5)
            .toList()

        val joined = cleanedLines.joinToString("\n")
        return if (joined.length > 340) {
            joined.take(337).trimEnd() + "…"
        } else {
            joined.ifBlank { "Includes the latest prayer engine improvements, fixes, and polish." }
        }
    }

    internal fun interpretHttpResponse(
        httpCode: Int,
        responseBody: String?,
        currentVersionName: String,
        currentVersionCode: Int
    ): AppUpdateCheckResult {
        return when (httpCode) {
            HttpURLConnection.HTTP_OK -> {
                val info = responseBody?.let { parseGitHubReleaseJson(it) }
                    ?: return AppUpdateCheckResult.Error("Could not parse release metadata.")

                if (isRemoteVersionNewer(info.latestVersionTag, currentVersionName, currentVersionCode)) {
                    AppUpdateCheckResult.UpdateAvailable(info)
                } else {
                    AppUpdateCheckResult.UpToDate(
                        latestTag = info.latestVersionTag,
                        currentVersion = currentVersionName
                    )
                }
            }
            HttpURLConnection.HTTP_NOT_FOUND -> AppUpdateCheckResult.NoReleasesPublished
            403, 429 -> AppUpdateCheckResult.Error("GitHub API rate limit reached. Try again later.")
            else -> AppUpdateCheckResult.Error("Update server returned HTTP $httpCode.")
        }
    }

    suspend fun fetchLatestRelease(
        currentVersionName: String,
        currentVersionCode: Int
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "NoorPrayer-Android/$currentVersionName")
            }

            val code = connection.responseCode
            val body = if (code == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
            interpretHttpResponse(code, body, currentVersionName, currentVersionCode)
        } catch (_: Exception) {
            AppUpdateCheckResult.Error("Unable to reach GitHub Releases right now.")
        } finally {
            connection?.disconnect()
        }
    }
}
