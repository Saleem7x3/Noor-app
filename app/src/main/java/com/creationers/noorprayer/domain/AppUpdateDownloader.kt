package com.creationers.noorprayer.domain

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
sealed class AppUpdateDownloadState {
    @Immutable
    data object Idle : AppUpdateDownloadState()

    @Immutable
    data class Downloading(
        val downloadId: Long,
        val fileName: String,
        val progressPercent: Int, // -1 if total bytes not yet known
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateDownloadState()

    @Immutable
    data class Completed(
        val downloadId: Long,
        val fileName: String,
        val savedLocationLabel: String
    ) : AppUpdateDownloadState()

    @Immutable
    data class Failed(
        val reason: String,
        val fallbackUrl: String
    ) : AppUpdateDownloadState()
}

/**
 * Policy-compliant in-app APK downloader backed by Android's system [DownloadManager].
 *
 * - Requires ZERO storage permissions and ZERO REQUEST_INSTALL_PACKAGES permissions.
 * - On Android 10+ (API 29+), saves directly to the public Downloads folder via DownloadManager.
 * - On Android 7-9 (API 24-28), saves to the app-scoped external Downloads folder.
 * - Does not self-execute or auto-install the downloaded APK; Android posts a standard
 *   "Download complete" notification so the user remains in full control.
 */
object AppUpdateDownloader {

    private val UNSAFE_FILENAME_CHARS = Regex("[^A-Za-z0-9._-]")

    fun sanitizeApkFileName(rawName: String?, fallbackTag: String): String {
        val base = rawName?.trim().orEmpty().substringAfterLast('/').substringAfterLast('\\')
        val candidate = if (base.isNotBlank()) base else "NoorPrayer-$fallbackTag.apk"
        val cleaned = UNSAFE_FILENAME_CHARS.replace(candidate, "_").trim('_')
        val nonEmpty = cleaned.ifBlank { "NoorPrayer-update.apk" }
        return if (nonEmpty.endsWith(".apk", ignoreCase = true)) nonEmpty else "$nonEmpty.apk"
    }

    fun formatBytesProgress(downloadedBytes: Long, totalBytes: Long): String {
        val dlMb = downloadedBytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
        return if (totalBytes > 0L) {
            val totalMb = totalBytes / (1024.0 * 1024.0)
            String.format(Locale.US, "%.1f / %.1f MB", dlMb, totalMb)
        } else if (downloadedBytes > 0L) {
            String.format(Locale.US, "%.1f MB", dlMb)
        } else {
            "Starting…"
        }
    }

    fun computeProgressPercent(downloadedBytes: Long, totalBytes: Long): Int {
        if (totalBytes <= 0L) return -1
        return ((downloadedBytes.coerceAtLeast(0L) * 100L) / totalBytes).toInt().coerceIn(0, 100)
    }

    fun startDownload(
        context: Context,
        info: AppUpdateInfo
    ): Result<Pair<Long, String>> {
        val apkUrl = info.apkDownloadUrl?.trim()
        if (apkUrl.isNullOrBlank() || !apkUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(
                IllegalStateException("No direct APK asset is attached to ${info.latestVersionTag}.")
            )
        }

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return Result.failure(IllegalStateException("Android Download Manager is unavailable on this device."))

        val fileName = info.resolvedApkFileName
        return runCatching {
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("Noor Prayer ${info.latestVersionTag}")
                .setDescription("Downloading $fileName")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            } else {
                request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
            }

            val downloadId = downloadManager.enqueue(request)
            downloadId to fileName
        }
    }

    fun queryDownloadState(
        context: Context,
        downloadId: Long,
        fileName: String,
        fallbackUrl: String
    ): AppUpdateDownloadState {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return AppUpdateDownloadState.Failed(
                reason = "Download Manager unavailable.",
                fallbackUrl = fallbackUrl
            )

        val query = DownloadManager.Query().setFilterById(downloadId)
        return runCatching {
            downloadManager.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    return AppUpdateDownloadState.Failed(
                        reason = "Download was cancelled or removed.",
                        fallbackUrl = fallbackUrl
                    )
                }

                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))

                when (status) {
                    DownloadManager.STATUS_PENDING,
                    DownloadManager.STATUS_RUNNING,
                    DownloadManager.STATUS_PAUSED -> {
                        AppUpdateDownloadState.Downloading(
                            downloadId = downloadId,
                            fileName = fileName,
                            progressPercent = computeProgressPercent(downloaded, total),
                            downloadedBytes = downloaded.coerceAtLeast(0L),
                            totalBytes = total.coerceAtLeast(0L)
                        )
                    }
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val location = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            "Downloads"
                        } else {
                            "App Downloads"
                        }
                        AppUpdateDownloadState.Completed(
                            downloadId = downloadId,
                            fileName = fileName,
                            savedLocationLabel = location
                        )
                    }
                    DownloadManager.STATUS_FAILED -> {
                        val reasonCode = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        AppUpdateDownloadState.Failed(
                            reason = mapFailureReason(reasonCode),
                            fallbackUrl = fallbackUrl
                        )
                    }
                    else -> AppUpdateDownloadState.Idle
                }
            } ?: AppUpdateDownloadState.Failed(
                reason = "Unable to inspect download progress.",
                fallbackUrl = fallbackUrl
            )
        }.getOrElse {
            AppUpdateDownloadState.Failed(
                reason = "Could not query download status.",
                fallbackUrl = fallbackUrl
            )
        }
    }

    fun cancelDownload(context: Context, downloadId: Long) {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        runCatching { downloadManager.remove(downloadId) }
    }

    internal fun mapFailureReason(reasonCode: Int): String = when (reasonCode) {
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough storage space to save the APK."
        DownloadManager.ERROR_HTTP_DATA_ERROR,
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Network error while downloading the release."
        DownloadManager.ERROR_CANNOT_RESUME -> "Download interrupted and could not resume."
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many redirects from download server."
        else -> "Download could not complete. You can open the GitHub Release page instead."
    }
}
