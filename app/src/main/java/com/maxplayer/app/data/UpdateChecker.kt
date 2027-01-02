package com.maxplayer.app.data

import android.Manifest
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.maxplayer.app.MainActivity
import com.maxplayer.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class ReleaseNoteBlockType {
    HEADING,
    BULLET,
    PARAGRAPH
}

data class ReleaseNoteBlock(
    val type: ReleaseNoteBlockType,
    val text: String
)

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val releasePageUrl: String
)

object UpdateChecker {

    private const val LATEST_RELEASE_API = "https://api.github.com/repos/vinayA5-nabhas/MaxPlayer/releases/latest"
    private const val FALLBACK_RELEASES_URL = "https://github.com/vinayA5-nabhas/MaxPlayer/releases/latest"
    const val UPDATE_CHANNEL_ID = "max_player_updates"
    private const val UPDATE_NOTIFICATION_ID = 4091

    /**
     * Returns [AppUpdateInfo] if a newer GitHub release is available than [currentVersionName],
     * or null if up-to-date or unreachable.
     */
    suspend fun checkForUpdate(currentVersionName: String): AppUpdateInfo? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MaxPlayer-Android/$currentVersionName")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return@withContext null

            val remoteVersion = tagName.removePrefix("v").removePrefix("V")
            if (!isNewerVersion(remoteVersion, currentVersionName)) {
                return@withContext null
            }

            val releasePageUrl = json.optString("html_url", FALLBACK_RELEASES_URL).ifBlank { FALLBACK_RELEASES_URL }
            val rawNotes = json.optString("body", "").trim()
            val cleanedNotes = extractReadableNotes(rawNotes)

            val assets = json.optJSONArray("assets")
            val apkCandidates = mutableListOf<Pair<String, String>>() // name -> url
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dlUrl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.isNotBlank()) {
                        apkCandidates.add(name to dlUrl)
                    }
                }
            }

            val chosenApk = pickBestApkForDevice(apkCandidates)

            AppUpdateInfo(
                tagName = tagName,
                versionName = remoteVersion,
                releaseNotes = cleanedNotes,
                apkDownloadUrl = chosenApk?.second,
                apkFileName = chosenApk?.first,
                releasePageUrl = releasePageUrl
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)\\]\\([^)]+\\)")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val NUMBERED_LIST_REGEX = Regex("^\\d+\\.\\s+")

    private fun extractReadableNotes(raw: String): String {
        if (raw.isBlank()) return "A newer version of Max Player is ready to download."
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val cutMarkers = listOf("### Downloads", "## Downloads", "**Full Changelog**")
        var cutIdx = normalized.length
        for (marker in cutMarkers) {
            val found = normalized.indexOf(marker, ignoreCase = true)
            if (found in 1 until cutIdx) cutIdx = found
        }
        val trimmed = normalized.substring(0, cutIdx).trim()
        return trimmed.ifBlank { "Bug fixes, UI polish, and playback improvements." }
    }

    private fun decodeBasicEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
    }

    /**
     * Removes all Markdown/HTML formatting tokens for plain-text contexts like notifications.
     */
    fun stripMarkdown(raw: String): String {
        var text = decodeBasicEntities(raw)
        text = HTML_TAG_REGEX.replace(text, "")
        text = MARKDOWN_LINK_REGEX.replace(text, "$1")
        text = text.replace("**", "")
            .replace("__", "")
            .replace("~~", "")
            .replace("`", "")
        // Remove standalone italic markers while keeping words intact
        text = text.replace(Regex("(^|\\s)\\*([^\\s*][^*]*?)\\*(?=\\s|[.,;:!?)]|$)"), "$1$2")
        return text.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Parses raw GitHub release notes into clean structured blocks (headings, bullets, paragraphs).
     * Inline **bold** / `code` markers are normalized for rich rendering, while HTML & links are cleaned.
     */
    fun parseReleaseNotes(raw: String): List<ReleaseNoteBlock> {
        val cleanedRaw = extractReadableNotes(raw)
        val result = mutableListOf<ReleaseNoteBlock>()

        for (rawLine in cleanedRaw.lines()) {
            val line = decodeBasicEntities(rawLine).trim()
            if (line.isEmpty() || line == "---" || line == "***") continue

            val withoutHtml = HTML_TAG_REGEX.replace(line, "").trim()
            if (withoutHtml.isEmpty()) continue
            val withCleanLinks = MARKDOWN_LINK_REGEX.replace(withoutHtml, "$1")

            when {
                withCleanLinks.startsWith("#") -> {
                    val headingText = stripMarkdown(withCleanLinks.trimStart('#').trim())
                    if (headingText.isNotEmpty()) {
                        result.add(ReleaseNoteBlock(ReleaseNoteBlockType.HEADING, headingText))
                    }
                }
                withCleanLinks.startsWith("- ") ||
                    withCleanLinks.startsWith("* ") ||
                    withCleanLinks.startsWith("• ") -> {
                    val bulletText = withCleanLinks.substring(2).trim()
                    if (bulletText.isNotEmpty()) {
                        result.add(ReleaseNoteBlock(ReleaseNoteBlockType.BULLET, bulletText))
                    }
                }
                NUMBERED_LIST_REGEX.containsMatchIn(withCleanLinks) -> {
                    val bulletText = NUMBERED_LIST_REGEX.replaceFirst(withCleanLinks, "").trim()
                    if (bulletText.isNotEmpty()) {
                        result.add(ReleaseNoteBlock(ReleaseNoteBlockType.BULLET, bulletText))
                    }
                }
                else -> {
                    result.add(ReleaseNoteBlock(ReleaseNoteBlockType.PARAGRAPH, withCleanLinks))
                }
            }
        }

        if (result.isEmpty()) {
            result.add(
                ReleaseNoteBlock(
                    ReleaseNoteBlockType.PARAGRAPH,
                    "A newer version of Max Player is ready to download."
                )
            )
        }
        return result
    }

    private fun pickBestApkForDevice(candidates: List<Pair<String, String>>): Pair<String, String>? {
        if (candidates.isEmpty()) return null
        val abis = Build.SUPPORTED_ABIS.map { it.lowercase() }
        for (abi in abis) {
            candidates.firstOrNull { it.first.lowercase().contains(abi) }?.let { return it }
        }
        return candidates.firstOrNull { it.first.lowercase().contains("universal") }
            ?: candidates.firstOrNull()
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = parseVersionNumbers(remote)
        val cParts = parseVersionNumbers(current)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    private fun parseVersionNumbers(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return clean.split(".").mapNotNull { it.toIntOrNull() }
    }

    fun postUpdateNotification(context: Context, update: AppUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when a new version of Max Player is released on GitHub"
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_SHOW_UPDATE_DIALOG, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            4091,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val directUrl = update.apkDownloadUrl ?: update.releasePageUrl
        val downloadBrowserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(directUrl))
        val downloadPendingIntent = PendingIntent.getActivity(
            context,
            4092,
            downloadBrowserIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val blocks = parseReleaseNotes(update.releaseNotes)
        val summary = blocks
            .firstOrNull { it.type == ReleaseNoteBlockType.BULLET || it.type == ReleaseNoteBlockType.PARAGRAPH }
            ?.let { stripMarkdown(it.text) }
            ?.takeIf { it.isNotBlank() }
            ?: "Tap to download the latest version of Max Player."

        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_max_logo)
            .setContentTitle("Update available: Max Player ${update.tagName}")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Download", downloadPendingIntent)
            .build()

        runCatching {
            manager.notify(UPDATE_NOTIFICATION_ID, notification)
        }
    }

    /**
     * Downloads the APK directly via Android DownloadManager into Downloads/ (falls back to browser).
     */
    fun downloadUpdateApk(context: Context, update: AppUpdateInfo): Boolean {
        val url = update.apkDownloadUrl
        if (!url.isNullOrBlank()) {
            val fileName = update.apkFileName ?: "MaxPlayer-${update.tagName}.apk"
            val queued = runCatching {
                val req = DownloadManager.Request(Uri.parse(url))
                    .setTitle("Max Player ${update.tagName}")
                    .setDescription("Downloading update APK...")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(req)
                true
            }.getOrDefault(false)
            if (queued) return true
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releasePageUrl)))
        }
        return false
    }
}
