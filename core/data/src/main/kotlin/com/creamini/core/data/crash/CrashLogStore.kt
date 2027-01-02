package com.creamini.core.data.crash

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight local crash recorder that captures uncaught exceptions into `filesDir/last_crash.txt`
 * (capped at 32 KB) before delegating to the system's previous [Thread.UncaughtExceptionHandler].
 */
object CrashLogStore {
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val MAX_LOG_BYTES = 32 * 1024
    private const val TRUNCATION_NOTICE = "\n... [truncated to 32 KB]"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installedVersionName: String = ""

    @Volatile
    private var installedVersionCode: Int = 0

    fun install(context: Context, versionName: String, versionCode: Int) {
        val safeContext = context.applicationContext ?: context
        appContext = safeContext
        installedVersionName = versionName
        installedVersionCode = versionCode

        val current = Thread.getDefaultUncaughtExceptionHandler()
        if (current !is CreaminiCrashHandler) {
            Thread.setDefaultUncaughtExceptionHandler(CreaminiCrashHandler(current))
        }
    }

    fun readLastCrash(context: Context): String? {
        val safeContext = context.applicationContext ?: context
        return runCatching {
            val file = crashFile(safeContext)
            if (!file.exists() || !file.isFile) return null
            file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        val safeContext = context.applicationContext ?: context
        runCatching {
            val file = crashFile(safeContext)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    internal fun writeCrashReport(
        context: Context,
        versionName: String,
        versionCode: Int,
        threadName: String,
        throwable: Throwable
    ) {
        runCatching {
            val now = System.currentTimeMillis()
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(now))
            val manufacturer = Build.MANUFACTURER ?: "unknown"
            val model = Build.MODEL ?: "unknown"
            val release = Build.VERSION.RELEASE ?: "unknown"
            val sdkInt = Build.VERSION.SDK_INT

            val stackWriter = StringWriter()
            PrintWriter(stackWriter).use { pw ->
                throwable.printStackTrace(pw)
                pw.flush()
            }

            val fullReport = buildString {
                append("Time: ").append(timestamp).append(" (").append(now).append(")\n")
                append("Version: ").append(versionName).append(" (").append(versionCode).append(")\n")
                append("Device: ").append(manufacturer).append(' ').append(model).append('\n')
                append("Android: ").append(release).append(" (API ").append(sdkInt).append(")\n")
                append("Thread: ").append(threadName).append('\n')
                append('\n')
                append(stackWriter.toString())
            }

            val boundedBytes = capUtf8Bytes(fullReport, MAX_LOG_BYTES)
            val file = crashFile(context)
            file.parentFile?.mkdirs()
            file.writeBytes(boundedBytes)
        }
    }

    private fun crashFile(context: Context): File = File(context.filesDir, CRASH_FILE_NAME)

    private fun capUtf8Bytes(text: String, maxBytes: Int): ByteArray {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        if (rawBytes.size <= maxBytes) return rawBytes
        val noticeBytes = TRUNCATION_NOTICE.toByteArray(Charsets.UTF_8)
        val budget = (maxBytes - noticeBytes.size).coerceAtLeast(0)
        // Walk back to a valid UTF-8 character boundary (continuation bytes match 0b10xxxxxx).
        var cut = budget.coerceAtMost(rawBytes.size)
        while (cut > 0 && (rawBytes[cut].toInt() and 0xC0) == 0x80) {
            cut--
        }
        val out = ByteArray(cut + noticeBytes.size)
        System.arraycopy(rawBytes, 0, out, 0, cut)
        System.arraycopy(noticeBytes, 0, out, cut, noticeBytes.size)
        return out
    }

    private class CreaminiCrashHandler(
        private val previous: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            try {
                appContext?.let { ctx ->
                    writeCrashReport(
                        context = ctx,
                        versionName = installedVersionName,
                        versionCode = installedVersionCode,
                        threadName = thread.name,
                        throwable = throwable
                    )
                }
            } finally {
                previous?.uncaughtException(thread, throwable)
            }
        }
    }
}
