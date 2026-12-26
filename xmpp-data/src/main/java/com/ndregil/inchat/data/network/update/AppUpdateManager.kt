package com.ndregil.inchat.data.network.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.data.local.ThemePreferencesManager
import com.ndregil.inchat.ui.i18n.AppStrings
import com.ndregil.inchat.ui.i18n.getAppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

class AppUpdateManager private constructor(
    private val appContext: Context,
    private val releaseService: GitHubReleaseService = GitHubReleaseService.create(),
    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val req = chain.request()
            if (!req.url.isHttps) {
                throw SecurityException("Insecure update download URL blocked: ${req.url.scheme}")
            }
            chain.proceed(req)
        }
        .build(),
    private val enforceStrictVerification: Boolean = true
) {
    companion object {
        private const val TAG = "AppUpdateManager"
        private const val PREFS_NAME = "inchat_update_prefs"
        private const val KEY_AUTO_CHECK_ENABLED = "auto_check_enabled"
        private const val KEY_LAST_CHECK_TS = "last_check_timestamp"
        private const val KEY_CACHED_TAG = "cached_latest_tag"
        private const val KEY_CACHED_BODY = "cached_latest_body"
        private const val KEY_CACHED_APK_URL = "cached_latest_apk_url"
        private const val KEY_CACHED_ASSET_NAME = "cached_latest_asset_name"
        private const val KEY_RATE_LIMIT_UNTIL_TS = "rate_limit_until_timestamp"
        private val AUTO_CHECK_INTERVAL_MS = TimeUnit.HOURS.toMillis(6)
        private val DEFAULT_RATE_LIMIT_BACKOFF_MS = TimeUnit.MINUTES.toMillis(15)

        @Volatile
        private var INSTANCE: AppUpdateManager? = null

        fun getInstance(context: Context): AppUpdateManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appCtx = context.applicationContext
                    AppBuildInfo.resolveVersionName(appCtx)
                    AppUpdateManager(
                        appContext = appCtx,
                        releaseService = GitHubReleaseService.create(
                            okHttpClient = GitHubReleaseService.createOkHttpClient(appCtx.cacheDir)
                        )
                    )
                }.also { INSTANCE = it }
            }
        }

        fun createForTest(
            context: Context,
            releaseService: GitHubReleaseService,
            downloadClient: OkHttpClient = OkHttpClient(),
            enforceStrictVerification: Boolean = false
        ): AppUpdateManager {
            return AppUpdateManager(
                context.applicationContext,
                releaseService,
                downloadClient,
                enforceStrictVerification = enforceStrictVerification
            )
        }
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val _uiState = MutableStateFlow(
        UpdateUiState(
            lastCheckedTimestampMs = prefs.getLong(KEY_LAST_CHECK_TS, 0L),
            autoCheckEnabled = prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)
        )
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    @Volatile
    private var startupCheckStarted = false

    @Volatile
    private var currentLanguageCode: String = "system"

    init {
        scope.launch {
            runCatching {
                ThemePreferencesManager(appContext).themePreferences.collect { prefs ->
                    currentLanguageCode = prefs.appLanguage
                }
            }
        }
    }

    private fun activeStrings(): AppStrings = getAppStrings(currentLanguageCode)

    fun checkOnAppStart(installedVersionName: String = AppBuildInfo.resolveVersionName(appContext)) {
        if (startupCheckStarted) return
        startupCheckStarted = true

        if (prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)) {
            scope.launch {
                runCatching { UpdateCheckWorker.scheduleDaily(appContext) }
                runCatching {
                    checkForUpdates(isManual = false, installedVersionName = installedVersionName)
                }
            }
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_ENABLED, enabled).apply()
        _uiState.update { it.copy(autoCheckEnabled = enabled) }
        scope.launch {
            runCatching {
                if (enabled) {
                    UpdateCheckWorker.scheduleDaily(appContext)
                } else {
                    UpdateCheckWorker.cancelDaily(appContext)
                }
            }
        }
    }

    suspend fun checkForUpdates(
        isManual: Boolean = false,
        installedVersionName: String = AppBuildInfo.resolveVersionName(appContext)
    ): Result<GitHubReleaseDto?> = withContext(Dispatchers.IO) {
        if (_uiState.value.isChecking) {
            return@withContext Result.success(_uiState.value.availableRelease)
        }

        val nowBeforeCheck = System.currentTimeMillis()
        if (!isManual) {
            val rateLimitUntil = prefs.getLong(KEY_RATE_LIMIT_UNTIL_TS, 0L)
            val lastCheckTs = prefs.getLong(KEY_LAST_CHECK_TS, 0L)
            if (nowBeforeCheck < rateLimitUntil) {
                Log.i(TAG, "Skipping auto update check during GitHub rate-limit cooldown.")
                return@withContext Result.success(_uiState.value.availableRelease)
            }
            if (lastCheckTs > 0L && nowBeforeCheck - lastCheckTs < AUTO_CHECK_INTERVAL_MS) {
                Log.i(TAG, "Skipping auto update check; checked recently.")
                return@withContext Result.success(_uiState.value.availableRelease)
            }
        }

        _uiState.update {
            it.copy(
                isChecking = true,
                errorMessage = if (isManual) null else it.errorMessage,
                isUpToDate = if (isManual) false else it.isUpToDate
            )
        }

        currentLanguageCode = runCatching {
            ThemePreferencesManager(appContext).themePreferences.first().appLanguage
        }.getOrDefault(currentLanguageCode)
        val strings = activeStrings()

        try {
            val release = releaseService.getLatestRelease()
            prefs.edit().remove(KEY_RATE_LIMIT_UNTIL_TS).apply()
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_CHECK_TS, now).apply()

            val isNewer = AppVersionComparator.isNewerVersion(
                remoteTag = release.tagName,
                installedVersionName = installedVersionName
            )

            if (isNewer) {
                val primaryAsset = selectApkAsset(release.assets)
                if (primaryAsset == null) {
                    clearCachedRelease()
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            hasCheckedOnce = true,
                            availableRelease = null,
                            showDialog = false,
                            isUpToDate = false,
                            errorMessage = if (isManual) String.format(strings.updateApkNotFoundFormat, release.tagName) else null,
                            lastCheckedTimestampMs = now
                        )
                    }
                    return@withContext Result.success(null)
                }

                prefs.edit()
                    .putString(KEY_CACHED_TAG, release.tagName)
                    .putString(KEY_CACHED_BODY, release.body ?: "")
                    .putString(KEY_CACHED_APK_URL, primaryAsset.browserDownloadUrl)
                    .putString(KEY_CACHED_ASSET_NAME, primaryAsset.name)
                    .apply()

                _uiState.update {
                    it.copy(
                        isChecking = false,
                        hasCheckedOnce = true,
                        availableRelease = release,
                        showDialog = true,
                        isUpToDate = false,
                        errorMessage = null,
                        lastCheckedTimestampMs = now
                    )
                }
            } else {
                clearCachedRelease()
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        hasCheckedOnce = true,
                        availableRelease = null,
                        showDialog = false,
                        isUpToDate = true,
                        errorMessage = null,
                        lastCheckedTimestampMs = now
                    )
                }
            }
            Result.success(if (isNewer) release else null)
        } catch (e: retrofit2.HttpException) {
            val code = e.code()
            val now = System.currentTimeMillis()
            if (code == 403 || code == 429) {
                val resetHeader = e.response()?.headers()?.get("X-RateLimit-Reset")?.toLongOrNull()
                val retryAfterSec = e.response()?.headers()?.get("Retry-After")?.toLongOrNull()
                val backoffUntil = when {
                    resetHeader != null && resetHeader * 1000L > now -> resetHeader * 1000L
                    retryAfterSec != null && retryAfterSec > 0L -> now + retryAfterSec * 1000L
                    else -> now + DEFAULT_RATE_LIMIT_BACKOFF_MS
                }
                prefs.edit().putLong(KEY_RATE_LIMIT_UNTIL_TS, backoffUntil).apply()
                val remaining = e.response()?.headers()?.get("X-RateLimit-Remaining")
                val reason = if (remaining == "0" || code == 429) {
                    "GitHub API rate limit reached (HTTP $code)"
                } else {
                    "GitHub update check forbidden (HTTP $code)"
                }
                Log.w(TAG, "$reason; backing off until $backoffUntil")
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        hasCheckedOnce = true,
                        errorMessage = if (isManual) {
                            String.format(strings.updateRateLimitFormat, code)
                        } else {
                            null
                        }
                    )
                }
            } else {
                Log.e(TAG, "Failed to check for updates: HTTP $code ${e.message()}", e)
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        hasCheckedOnce = true,
                        errorMessage = if (isManual) String.format(strings.updateCheckHttpFailedFormat, code) else null
                    )
                }
            }
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check for updates: ${e.message}", e)
            _uiState.update {
                it.copy(
                    isChecking = false,
                    hasCheckedOnce = true,
                    errorMessage = if (isManual) (e.localizedMessage ?: strings.updateCheckFailedDefault) else null
                )
            }
            Result.failure(e)
        }
    }

    fun openCachedOrShowUpdateDialog() {
        val current = _uiState.value.availableRelease
        if (current != null) {
            _uiState.update { it.copy(showDialog = true) }
            return
        }
        val cachedTag = prefs.getString(KEY_CACHED_TAG, null)
        val cachedUrl = prefs.getString(KEY_CACHED_APK_URL, null)
        if (!cachedTag.isNullOrBlank() &&
            AppVersionComparator.isNewerVersion(cachedTag, AppBuildInfo.resolveVersionName(appContext)) &&
            !cachedUrl.isNullOrBlank()
        ) {
            val cachedRelease = GitHubReleaseDto(
                tagName = cachedTag,
                body = prefs.getString(KEY_CACHED_BODY, ""),
                assets = listOf(
                    GitHubReleaseAssetDto(
                        name = prefs.getString(KEY_CACHED_ASSET_NAME, "InChat.apk") ?: "InChat.apk",
                        browserDownloadUrl = cachedUrl
                    )
                )
            )
            _uiState.update {
                it.copy(
                    availableRelease = cachedRelease,
                    showDialog = true,
                    isUpToDate = false
                )
            }
        } else {
            scope.launch {
                checkForUpdates(isManual = true)
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update {
            it.copy(
                showDialog = false,
                needsUnknownAppsPermission = false,
                errorMessage = null
            )
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun canRequestPackageInstalls(context: Context = appContext): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownAppsSettingsIntent(context: Context = appContext): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun startDownloadAndInstall(context: Context = appContext) {
        val release = _uiState.value.availableRelease ?: return
        if (_uiState.value.isDownloading) return

        val strings = activeStrings()
        val selectedAsset = selectApkAsset(release.assets)
        val downloadUrl = selectedAsset?.browserDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = strings.updateDownloadUrlMissing)
            }
            return
        }

        if (!isAllowedDownloadUrl(downloadUrl)) {
            _uiState.update {
                it.copy(errorMessage = strings.updateUrlRejectedError)
            }
            return
        }

        // If APK is already downloaded for this version, verify and proceed to install check
        val cleanVersion = sanitizeVersionSegment(AppVersionComparator.stripLeadingV(release.tagName))
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "inchat-$cleanVersion.apk")
        if (!isInsideDirectory(targetFile, updatesDir)) {
            _uiState.update {
                it.copy(errorMessage = strings.updateVersionInvalidError)
            }
            return
        }

        val expectedSha256 = parseSha256Digest(selectedAsset.digest)
        val cachedDownloaded = _uiState.value.downloadedApkFile
        if (cachedDownloaded != null && cachedDownloaded == targetFile && targetFile.exists() && targetFile.length() > 0L) {
            if (verifyApkIntegrity(targetFile, expectedSha256)) {
                launchInstallerOrPromptPermission(context, targetFile)
                return
            } else {
                targetFile.delete()
            }
        }

        downloadJob?.cancel()
        downloadJob = scope.launch {
            _uiState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    errorMessage = null,
                    needsUnknownAppsPermission = false
                )
            }

            try {
                // Clean old APKs in cache/updates
                updatesDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".apk")) file.delete()
                }

                val request = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "InChat-Android/${AppBuildInfo.resolveVersionName(appContext)}")
                    .build()

                val sha256Digest = MessageDigest.getInstance("SHA-256")
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code} ${response.message}")
                    }
                    if (!response.request.url.isHttps) {
                        throw SecurityException(strings.updateInsecureRedirectError)
                    }
                    val body = response.body ?: throw IllegalStateException("Empty APK response body")
                    val totalBytes = body.contentLength()

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var bytesCopied = 0L
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } >= 0) {
                                sha256Digest.update(buffer, 0, bytesRead)
                                output.write(buffer, 0, bytesRead)
                                bytesCopied += bytesRead
                                val progress = if (totalBytes > 0L) {
                                    (bytesCopied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    -1f
                                }
                                _uiState.update { state -> state.copy(downloadProgress = progress) }
                            }
                            output.flush()
                        }
                    }
                }

                if (!targetFile.exists() || targetFile.length() == 0L) {
                    throw IllegalStateException("Downloaded APK file is empty")
                }

                val computedHex = sha256Digest.digest().joinToString("") { "%02x".format(it) }
                if (expectedSha256 != null && !computedHex.equals(expectedSha256, ignoreCase = true)) {
                    throw SecurityException(strings.updateChecksumFailedError)
                }

                if (enforceStrictVerification && !verifyApkSignatureMatchesInstalled(targetFile)) {
                    throw SecurityException(strings.updateSignatureFailedError)
                }

                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        downloadedApkFile = targetFile
                    )
                }

                withContext(Dispatchers.Main) {
                    launchInstallerOrPromptPermission(context, targetFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "APK download failed: ${e.message}", e)
                if (targetFile.exists()) targetFile.delete()
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 0f,
                        errorMessage = e.localizedMessage ?: strings.updateDownloadFailedDefault
                    )
                }
            }
        }
    }

    fun onUnknownAppsSettingsReturned(context: Context = appContext) {
        val apkFile = _uiState.value.downloadedApkFile
        if (canRequestPackageInstalls(context)) {
            _uiState.update { it.copy(needsUnknownAppsPermission = false, errorMessage = null) }
            if (apkFile != null && apkFile.exists() && apkFile.length() > 0L) {
                openApkInstaller(context, apkFile)
            }
        }
    }

    fun launchInstallerOrPromptPermission(context: Context = appContext, apkFile: File? = _uiState.value.downloadedApkFile) {
        if (apkFile == null || !apkFile.exists() || apkFile.length() == 0L) {
            startDownloadAndInstall(context)
            return
        }

        if (!canRequestPackageInstalls(context)) {
            _uiState.update {
                it.copy(
                    needsUnknownAppsPermission = true,
                    errorMessage = null
                )
            }
            return
        }

        _uiState.update { it.copy(needsUnknownAppsPermission = false) }
        openApkInstaller(context, apkFile)
    }

    private fun openApkInstaller(context: Context, apkFile: File) {
        try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch APK installer: ${e.message}", e)
            _uiState.update {
                it.copy(errorMessage = e.localizedMessage ?: activeStrings().updateInstallerOpenFailedDefault)
            }
        }
    }

    internal fun selectApkAsset(assets: List<GitHubReleaseAssetDto>): GitHubReleaseAssetDto? {
        return assets.firstOrNull { asset ->
            val urlPath = asset.browserDownloadUrl
                .substringBefore("?")
                .substringBefore("#")
                .trim()
            val isApk = asset.name.trim().endsWith(".apk", ignoreCase = true) ||
                urlPath.endsWith(".apk", ignoreCase = true) ||
                asset.contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
            isApk && asset.browserDownloadUrl.isNotBlank()
        }
    }

    private fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps) return false
        if (!enforceStrictVerification) return true
        val host = parsed.host.lowercase(Locale.ROOT)
        return host == "github.com" ||
            host == "api.github.com" ||
            host == "objects.githubusercontent.com" ||
            host == "release-assets.githubusercontent.com" ||
            host.endsWith(".github.com") ||
            host.endsWith(".githubusercontent.com")
    }

    private fun sanitizeVersionSegment(raw: String): String {
        val sanitized = raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return sanitized.ifBlank { "update" }
    }

    private fun isInsideDirectory(file: File, dir: File): Boolean {
        return try {
            val dirPath = dir.canonicalPath + File.separator
            file.canonicalPath.startsWith(dirPath)
        } catch (e: Exception) {
            Log.w(TAG, "Failed canonical path check: ${e.message}")
            false
        }
    }

    private fun parseSha256Digest(rawDigest: String?): String? {
        val trimmed = rawDigest?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val hex = trimmed.removePrefix("sha256:").removePrefix("SHA256:").trim()
        return if (hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            hex.lowercase(Locale.ROOT)
        } else {
            null
        }
    }

    private fun verifyApkIntegrity(apkFile: File, expectedSha256: String?): Boolean {
        if (expectedSha256 != null) {
            val computed = try {
                val digest = MessageDigest.getInstance("SHA-256")
                apkFile.inputStream().use { input ->
                    val buf = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buf).also { read = it } >= 0) {
                        digest.update(buf, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            } catch (e: Exception) {
                Log.w(TAG, "Failed hashing cached APK: ${e.message}")
                return false
            }
            if (!computed.equals(expectedSha256, ignoreCase = true)) {
                return false
            }
        }
        return !enforceStrictVerification || verifyApkSignatureMatchesInstalled(apkFile)
    }

    @Suppress("DEPRECATION")
    private fun verifyApkSignatureMatchesInstalled(apkFile: File): Boolean {
        return try {
            val pm = appContext.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                android.content.pm.PackageManager.GET_SIGNATURES
            }
            val installedInfo = pm.getPackageInfo(appContext.packageName, flags)
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return false
            if (archiveInfo.packageName != appContext.packageName) return false

            fun extractCertHashes(info: android.content.pm.PackageInfo): Set<String> {
                val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val signingInfo = info.signingInfo ?: return emptySet()
                    if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                    else signingInfo.signingCertificateHistory
                } else {
                    info.signatures
                } ?: return emptySet()
                val md = MessageDigest.getInstance("SHA-256")
                return sigs.map { sig ->
                    md.reset()
                    md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
                }.toSet()
            }

            val installedHashes = extractCertHashes(installedInfo)
            val archiveHashes = extractCertHashes(archiveInfo)
            installedHashes.isNotEmpty() && archiveHashes == installedHashes
        } catch (e: Exception) {
            Log.e(TAG, "APK signature verification error: ${e.message}", e)
            false
        }
    }

    private fun clearCachedRelease() {
        prefs.edit()
            .remove(KEY_CACHED_TAG)
            .remove(KEY_CACHED_BODY)
            .remove(KEY_CACHED_APK_URL)
            .remove(KEY_CACHED_ASSET_NAME)
            .apply()
    }
}
