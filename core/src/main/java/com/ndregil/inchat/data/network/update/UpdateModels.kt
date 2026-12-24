package com.ndregil.inchat.data.network.update

import com.squareup.moshi.Json
import java.io.File

data class GitHubReleaseAssetDto(
    @Json(name = "name") val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "content_type") val contentType: String? = null,
    @Json(name = "size") val size: Long = 0L,
    @Json(name = "digest") val digest: String? = null
)

data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    @Json(name = "name") val name: String? = null,
    @Json(name = "body") val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null,
    @Json(name = "prerelease") val prerelease: Boolean = false,
    @Json(name = "draft") val draft: Boolean = false,
    @Json(name = "published_at") val publishedAt: String? = null,
    @Json(name = "assets") val assets: List<GitHubReleaseAssetDto> = emptyList()
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: GitHubReleaseDto? = null,
    val showDialog: Boolean = false,
    val isUpToDate: Boolean = false,
    val hasCheckedOnce: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedApkFile: File? = null,
    val needsUnknownAppsPermission: Boolean = false,
    val errorMessage: String? = null,
    val lastCheckedTimestampMs: Long = 0L,
    val autoCheckEnabled: Boolean = true
)

object AppVersionComparator {

    fun stripLeadingV(version: String): String {
        return version.trim().removePrefix("v").removePrefix("V").trim()
    }

    fun isNewerVersion(remoteTag: String, installedVersionName: String): Boolean {
        val cleanRemote = stripLeadingV(remoteTag)
        val cleanInstalled = stripLeadingV(installedVersionName)
        if (cleanRemote.isBlank()) return false
        if (cleanInstalled.isBlank()) return true

        val (remoteCore, remotePre) = splitCoreAndPreRelease(cleanRemote)
        val (installedCore, installedPre) = splitCoreAndPreRelease(cleanInstalled)

        val remoteParts = parseNumericParts(remoteCore)
        val installedParts = parseNumericParts(installedCore)

        if (remoteParts.isEmpty()) return false
        if (installedParts.isEmpty()) return true

        val maxLen = maxOf(remoteParts.size, installedParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = installedParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }

        if (remotePre == null && installedPre != null) return true
        if (remotePre != null && installedPre == null) return false
        if (remotePre != null && installedPre != null) {
            return comparePreRelease(remotePre, installedPre) > 0
        }
        return false
    }

    private fun splitCoreAndPreRelease(version: String): Pair<String, String?> {
        val withoutBuildMeta = version.substringBefore("+")
        val dashIndex = withoutBuildMeta.indexOf('-')
        return if (dashIndex >= 0) {
            withoutBuildMeta.substring(0, dashIndex) to
                withoutBuildMeta.substring(dashIndex + 1).ifBlank { null }
        } else {
            withoutBuildMeta to null
        }
    }

    private fun parseNumericParts(core: String): List<Int> {
        return core.split(".")
            .mapNotNull { segment ->
                val digits = segment.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
    }

    private fun comparePreRelease(remotePre: String, installedPre: String): Int {
        val rParts = remotePre.split(".")
        val iParts = installedPre.split(".")
        val maxLen = maxOf(rParts.size, iParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrNull(i) ?: return -1
            val c = iParts.getOrNull(i) ?: return 1
            val rNum = r.toIntOrNull()
            val cNum = c.toIntOrNull()
            val cmp = when {
                rNum != null && cNum != null -> rNum.compareTo(cNum)
                rNum != null -> -1
                cNum != null -> 1
                else -> r.compareTo(c, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}
