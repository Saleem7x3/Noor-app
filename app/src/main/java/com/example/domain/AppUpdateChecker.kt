package com.example.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersionTag: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val publishedAt: String
) {
    val preferredOpenUrl: String
        get() = apkDownloadUrl?.takeIf { it.isNotBlank() } ?: releasePageUrl
}

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult()
    data class UpToDate(val latestTag: String, val currentVersion: String) : AppUpdateCheckResult()
    data class NotFound(val repoSlug: String) : AppUpdateCheckResult()
    data class Error(val message: String) : AppUpdateCheckResult()
}

sealed class UpdateCheckUiState {
    data object Idle : UpdateCheckUiState()
    data object Checking : UpdateCheckUiState()
    data class UpToDate(val latestTag: String) : UpdateCheckUiState()
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckUiState()
    data class Error(val message: String) : UpdateCheckUiState()
}

/**
 * Lightweight GitHub Releases update checker that compares published release tags against the
 * installed app version and opens the browser download/release page on user confirmation.
 */
object AppUpdateChecker {

    const val DEFAULT_REPO_SLUG = "noor-app/noor-prayer"
    const val WEEKLY_CHECK_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
    const val APP_OPEN_CHECK_COOLDOWN_MS = 12L * 60L * 60L * 1000L

    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val BUILD_NUMBER_REGEX = Regex("build[._-]?(\\d+)", RegexOption.IGNORE_CASE)

    /**
     * Accepts "owner/repo", "github.com/owner/repo", or "https://github.com/owner/repo/releases"
     * and normalizes it to "owner/repo". Returns null if invalid.
     */
    fun normalizeRepoSlug(rawInput: String): String? {
        var cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return null

        cleaned = cleaned
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .trim('/')

        if (cleaned.endsWith(".git", ignoreCase = true)) {
            cleaned = cleaned.dropLast(4)
        }

        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val candidate = "${parts[0]}/${parts[1]}"
        return if (REPO_SLUG_REGEX.matches(candidate)) candidate else null
    }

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

    internal fun parseGitHubReleaseJson(
        jsonText: String,
        repoSlug: String
    ): AppUpdateInfo? {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isBlank()) return null

        val releaseTitle = root.optString("name", "").trim().ifBlank { "Noor Prayer $tagName" }
        val rawBody = root.optString("body", "").trim()
        val htmlUrl = root.optString("html_url", "").trim()
            .ifBlank { "https://github.com/$repoSlug/releases/latest" }
        val publishedAt = root.optString("published_at", "").trim()

        var apkUrl: String? = null
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkUrl = downloadUrl
                    break
                }
            }
        }

        return AppUpdateInfo(
            latestVersionTag = tagName,
            releaseTitle = releaseTitle,
            releaseNotes = summarizeReleaseNotes(rawBody),
            releasePageUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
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

    suspend fun fetchLatestRelease(
        repoSlug: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        val normalized = normalizeRepoSlug(repoSlug)
            ?: return@withContext AppUpdateCheckResult.Error("Invalid GitHub repository format. Use owner/repo.")

        val endpoint = "https://api.github.com/repos/$normalized/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "NoorPrayer-Android/$currentVersionName")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val info = parseGitHubReleaseJson(body, normalized)
                        ?: return@withContext AppUpdateCheckResult.Error("Could not parse release metadata.")

                    if (isRemoteVersionNewer(info.latestVersionTag, currentVersionName, currentVersionCode)) {
                        AppUpdateCheckResult.UpdateAvailable(info)
                    } else {
                        AppUpdateCheckResult.UpToDate(
                            latestTag = info.latestVersionTag,
                            currentVersion = currentVersionName
                        )
                    }
                }
                HttpURLConnection.HTTP_NOT_FOUND -> AppUpdateCheckResult.NotFound(normalized)
                403, 429 -> AppUpdateCheckResult.Error("GitHub API rate limit reached. Try again later.")
                else -> AppUpdateCheckResult.Error("Update server returned HTTP $code.")
            }
        } catch (e: Exception) {
            AppUpdateCheckResult.Error("Unable to reach GitHub Releases right now.")
        } finally {
            connection?.disconnect()
        }
    }
}
