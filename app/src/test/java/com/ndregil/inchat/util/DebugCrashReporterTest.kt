package com.ndregil.inchat.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DebugCrashReporterTest {

    private lateinit var context: Context
    private var originalDefaultHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        originalDefaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        DebugCrashReporter.resetForTest()
        DebugCrashReporter.clearLastCrash(context, debugEnabled = true)
    }

    @After
    fun tearDown() {
        DebugCrashReporter.clearLastCrash(context, debugEnabled = true)
        DebugCrashReporter.resetForTest()
        Thread.setDefaultUncaughtExceptionHandler(originalDefaultHandler)
    }

    @Test
    fun install_savesFullStackTraceWithCausedBy_andCallsPreviousHandler_whenDebugEnabled() {
        var previousCalled = false
        var capturedThread: Thread? = null
        var capturedThrowable: Throwable? = null

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            previousCalled = true
            capturedThread = thread
            capturedThrowable = throwable
        }

        DebugCrashReporter.install(context, debugEnabled = true)
        val installedHandler = Thread.getDefaultUncaughtExceptionHandler()
        assertNotNull(installedHandler)

        val rootCause = NoClassDefFoundError("com.google.rpc.Status")
        val outer = RuntimeException("Internal error in Cloud Firestore (25.1.1).", rootCause)
        val crashingThread = Thread.currentThread()

        installedHandler!!.uncaughtException(crashingThread, outer)

        assertTrue("Previous uncaught exception handler must be invoked", previousCalled)
        assertEquals(crashingThread, capturedThread)
        assertEquals(outer, capturedThrowable)

        val saved = DebugCrashReporter.readLastCrash(context, debugEnabled = true)
        assertNotNull(saved)
        saved!!
        assertTrue(saved.contains("Waktu:"))
        assertTrue(saved.contains("Thread: ${crashingThread.name}"))
        assertTrue(saved.contains("Internal error in Cloud Firestore (25.1.1)."))
        assertTrue(saved.contains("Caused by: java.lang.NoClassDefFoundError: com.google.rpc.Status"))

        DebugCrashReporter.clearLastCrash(context, debugEnabled = true)
        assertNull(DebugCrashReporter.readLastCrash(context, debugEnabled = true))
    }

    @Test
    fun sanitizeSensitiveData_scrubsTokensEmailsAndPasswords_whileKeepingStackTrace() {
        val raw = """
            Waktu: 2026-11-28 02:15:00.000 +0000
            Thread: main (id=2)

            java.lang.IllegalStateException: Auth failed for user@example.com with Bearer ya29.a0AfH6SMBxSecretToken12345 and password=mysecret
            	at com.ndregil.inchat.MainActivity.onCreate(MainActivity.kt:65)
            Caused by: java.lang.RuntimeException: token=abc123xyz
            	at com.google.firebase.firestore.util.AsyncQueue.panic(AsyncQueue.java:546)
        """.trimIndent()

        val sanitized = DebugCrashReporter.sanitizeSensitiveData(raw)
        assertFalse(sanitized.contains("user@example.com"))
        assertFalse(sanitized.contains("ya29.a0AfH6SMBxSecretToken12345"))
        assertFalse(sanitized.contains("mysecret"))
        assertFalse(sanitized.contains("abc123xyz"))
        assertTrue(sanitized.contains("com.ndregil.inchat.MainActivity.onCreate"))
        assertTrue(sanitized.contains("Caused by: java.lang.RuntimeException"))
    }

    @Test
    fun installAndRead_areNoOps_whenDebugDisabled() {
        val sentinel = Thread.UncaughtExceptionHandler { _, _ -> }
        Thread.setDefaultUncaughtExceptionHandler(sentinel)

        DebugCrashReporter.install(context, debugEnabled = false)
        assertEquals(sentinel, Thread.getDefaultUncaughtExceptionHandler())
        assertNull(DebugCrashReporter.readLastCrash(context, debugEnabled = false))
    }
}
