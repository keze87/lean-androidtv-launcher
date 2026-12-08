/**
 * Qué hace: Guarda errores no fatales en archivos locales rotados (sin telemetría) para diagnosticar fallos en Android TV.
 * Cómo se usa: Instanciar con CrashLogStore(File(filesDir, "logs")) y llamar record(tag, error) o readAll().
 */
package ar.carpincho.launcher

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class CrashLogStore(
    private val dir: File,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val maxFiles: Int = DEFAULT_MAX_FILES
) {

    private val current: File get() = File(dir, BASE_NAME)

    @Synchronized
    fun record(tag: String, throwable: Throwable, nowMs: Long = System.currentTimeMillis()) {
        runCatching {
            dir.mkdirs()
            rotateIfNeeded()
            val trace = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
            current.appendText("[$nowMs] $tag: ${throwable.message}\n$trace\n")
        }
    }

    @Synchronized
    fun readAll(): String =
        orderedFiles().filter { it.exists() }.joinToString("") { it.readText() }

    @Synchronized
    fun clear() {
        orderedFiles().forEach { it.delete() }
    }

    private fun orderedFiles(): List<File> =
        ((maxFiles - 1) downTo 1).map { File(dir, "$BASE_NAME.$it") } + current

    private fun rotateIfNeeded() {
        if (!current.exists() || current.length() < maxBytes) return
        File(dir, "$BASE_NAME.${maxFiles - 1}").delete()
        for (i in (maxFiles - 2) downTo 1) {
            val from = File(dir, "$BASE_NAME.$i")
            if (from.exists()) from.renameTo(File(dir, "$BASE_NAME.${i + 1}"))
        }
        current.renameTo(File(dir, "$BASE_NAME.1"))
    }

    companion object {
        const val BASE_NAME = "errors.log"
        const val DEFAULT_MAX_BYTES = 64L * 1024L
        const val DEFAULT_MAX_FILES = 3
    }
}
