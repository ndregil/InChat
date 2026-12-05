package com.ndregil.inchat.util

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.ndregil.inchat.core.AppBuildInfo
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Debug-only uncaught exception reporter.
 * Stores crash timestamp, thread name, and full stack trace (including Caused by chains)
 * in app-private filesDir so it can be inspected in a dialog on next launch without Logcat.
 * Completely inactive in release builds (BuildConfig.DEBUG == false).
 */
object DebugCrashReporter {

    private const val TAG = "DebugCrashReporter"
    private const val CRASH_FILE_NAME = "debug_last_crash.txt"
    private const val MAX_REPORT_CHARS = 32_000

    private val installed = AtomicBoolean(false)
    private val installLock = Any()

    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val bearerRegex = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+")
    private val googleTokenRegex = Regex("(ya29\\.[A-Za-z0-9._-]+|AIza[0-9A-Za-z_-]{20,})")
    private val keyValueSecretRegex = Regex(
        "(?i)\\b(token|id_token|access_token|refresh_token|password|passwd|secret|authorization|cookie|body|message|pesan)\\s*([=:])\\s*([^\\s,;\\]\\)]+)"
    )

    fun install(
        context: Context,
        debugEnabled: Boolean = AppBuildInfo.isDebug
    ) {
        if (!debugEnabled) return
        val appContext = context.applicationContext
        synchronized(installLock) {
            if (!installed.compareAndSet(false, true)) return
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val report = formatCrashReport(thread, throwable)
                    writeReportSynchronously(appContext, report)
                } catch (writeErr: Throwable) {
                    Log.e(TAG, "Failed to save debug crash report", writeErr)
                } finally {
                    previousHandler?.uncaughtException(thread, throwable)
                }
            }
        }
    }

    fun readLastCrash(
        context: Context,
        debugEnabled: Boolean = AppBuildInfo.isDebug
    ): String? {
        if (!debugEnabled) return null
        return try {
            val file = crashFile(context.applicationContext)
            if (!file.exists()) return null
            file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to read debug crash report", e)
            null
        }
    }

    fun clearLastCrash(
        context: Context,
        debugEnabled: Boolean = AppBuildInfo.isDebug
    ) {
        if (!debugEnabled) return
        try {
            val file = crashFile(context.applicationContext)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to clear debug crash report", e)
        }
    }

    @VisibleForTesting
    fun formatCrashReport(
        thread: Thread,
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
        val timeText = formatter.format(Date(timestampMs))
        val rawTrace = throwable.stackTraceToString()
        val combined = buildString {
            appendLine("Waktu: $timeText")
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine()
            append(rawTrace)
        }
        val sanitized = sanitizeSensitiveData(combined)
        return if (sanitized.length > MAX_REPORT_CHARS) {
            sanitized.take(MAX_REPORT_CHARS) + "\n... [truncated]"
        } else {
            sanitized
        }
    }

    @VisibleForTesting
    fun sanitizeSensitiveData(text: String): String {
        return text
            .replace(bearerRegex, "$1[REDACTED]")
            .replace(googleTokenRegex, "[REDACTED_TOKEN]")
            .replace(keyValueSecretRegex, "$1$2[REDACTED]")
            .replace(emailRegex, "[REDACTED_EMAIL]")
    }

    private fun writeReportSynchronously(context: Context, report: String) {
        val file = crashFile(context)
        file.parentFile?.mkdirs()
        FileOutputStream(file, false).use { fos ->
            fos.write(report.toByteArray(Charsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }
    }

    private fun crashFile(context: Context): File =
        File(context.filesDir, CRASH_FILE_NAME)

    @VisibleForTesting
    fun resetForTest() {
        synchronized(installLock) {
            installed.set(false)
        }
    }
}
