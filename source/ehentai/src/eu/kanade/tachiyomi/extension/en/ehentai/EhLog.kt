package eu.kanade.tachiyomi.extension.en.ehentai

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Field diagnostics for devices where the extension cannot reach `adb logcat`.
 * Writes under the host app's external files dir (pullable via adb) and falls back to internal.
 */
internal object EhLog {

    private const val TAG = "EhLog"

    @Volatile
    private var file: File? = null

    private val stamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun line(message: String) = write(message)

    fun error(message: String, error: Throwable) {
        write("$message: ${error::class.java.simpleName}: ${error.message}")
    }

    private fun currentFile(): File? {
        file?.let { return it }
        val context = runCatching {
            Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as? Context
        }.getOrNull() ?: return null
        val dir = runCatching { context.getExternalFilesDir(null) }.getOrNull() ?: context.filesDir
        return File(dir, "ehentai.log").also {
            file = it
            Log.e(TAG, "log file -> ${it.absolutePath}")
        }
    }

    private fun write(message: String) {
        val line = "${stamp.format(Date())} $message"
        Log.e(TAG, line)
        val target = currentFile() ?: return
        runCatching { target.appendText("$line\n") }
            .onFailure { Log.e(TAG, "write failed: ${it.message}") }
    }
}
