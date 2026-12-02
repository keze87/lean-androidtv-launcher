package ar.carpincho.launcher

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

private val ALLOWED_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
private const val MAX_WALLPAPER_BYTES = 25L * 1024L * 1024L // 25 MB
private const val MIN_FREE_SPACE_BYTES = 32L * 1024L * 1024L // 32 MB libres mínimos

fun wallpaperFileExtension(url: String): String {
    val extension = url.substringBefore('?').substringBefore('#')
        .substringAfterLast('/')
        .substringAfterLast('.', "")
        .lowercase(Locale.ROOT)
    return extension.takeIf { it in ALLOWED_IMAGE_EXTENSIONS } ?: "jpg"
}

fun extensionFromMimeType(mimeType: String?): String? =
    when (mimeType?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> null
    }

fun deterministicWallpaperFilename(url: String, extension: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(url.toByteArray(Charsets.UTF_8))
        .take(8)
        .joinToString("") { "%02x".format(it) }
    val safeExt = extension.lowercase(Locale.ROOT).takeIf { it in ALLOWED_IMAGE_EXTENSIONS } ?: "jpg"
    return "wh-$digest.$safeExt"
}

object WallpaperStorage {

    private fun directory(context: Context): File =
        File(context.applicationContext.filesDir, "wallpapers").apply { mkdirs() }

    fun listSaved(context: Context): List<File> =
        directory(context).listFiles()
            ?.filter { file ->
                file.isFile &&
                        file.length() > 0L &&
                        file.extension.lowercase(Locale.ROOT) in ALLOWED_IMAGE_EXTENSIONS
            }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    /**
     * Verifica que una URI guardada (file:// o content://) siga siendo legible antes de usarla.
     */
    fun isWallpaperUriAccessible(context: Context, uriString: String): Boolean {
        if (uriString.isBlank()) return false
        return try {
            val uri = Uri.parse(uriString)
            when (uri.scheme?.lowercase(Locale.ROOT)) {
                "file" -> {
                    val path = uri.path ?: return false
                    val file = File(path)
                    file.isFile && file.canRead() && file.length() > 0L
                }

                "content" -> {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }

                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun saveFromUrl(context: Context, url: String): WallpaperSaveResult = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext WallpaperSaveResult.Error("No hay un fondo activo para guardar")
        val dir = directory(context)
        val initialExt = wallpaperFileExtension(url)
        val candidateName = deterministicWallpaperFilename(url, initialExt)
        val existing = File(dir, candidateName)

        // Evita reescrituras innecesarias en flash si el mismo fondo ya fue guardado íntegro
        if (existing.isFile && isValidImageFile(existing)) {
            return@withContext WallpaperSaveResult.Success(existing, alreadyExisted = true)
        }

        if (dir.usableSpace < MIN_FREE_SPACE_BYTES) {
            return@withContext WallpaperSaveResult.Error("Espacio insuficiente en el dispositivo")
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ElLauncherDelCarpincho/1.0")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext WallpaperSaveResult.Error("No se pudo descargar el fondo (HTTP $code)")
            }
            val contentLength = connection.contentLengthLong
            if (contentLength > MAX_WALLPAPER_BYTES) {
                return@withContext WallpaperSaveResult.Error("La imagen supera el tamaño máximo permitido (25 MB)")
            }
            val resolvedExt = extensionFromMimeType(connection.contentType) ?: initialExt
            val targetName = deterministicWallpaperFilename(url, resolvedExt)
            connection.inputStream.use { input ->
                writeValidatedWallpaper(dir, targetName, input)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            WallpaperSaveResult.Error("Error de red al guardar el fondo")
        } catch (_: Exception) {
            WallpaperSaveResult.Error("No se pudo guardar el fondo")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): WallpaperSaveResult = withContext(Dispatchers.IO) {
        val dir = directory(context)
        if (dir.usableSpace < MIN_FREE_SPACE_BYTES) {
            return@withContext WallpaperSaveResult.Error("Espacio insuficiente en el dispositivo")
        }
        try {
            val resolver = context.contentResolver
            val mimeExt = extensionFromMimeType(resolver.getType(uri))
            val uriExt = wallpaperFileExtension(uri.toString())
            val extension = mimeExt ?: uriExt
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("${uri}_${System.nanoTime()}".toByteArray(Charsets.UTF_8))
                .take(6)
                .joinToString("") { "%02x".format(it) }
            val name = "import-${System.currentTimeMillis()}-$digest.$extension"

            val stream = resolver.openInputStream(uri)
                ?: return@withContext WallpaperSaveResult.Error("No se pudo abrir el archivo seleccionado")
            stream.use { input ->
                writeValidatedWallpaper(dir, name, input)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            WallpaperSaveResult.Error("Sin permiso para leer el archivo seleccionado")
        } catch (_: IOException) {
            WallpaperSaveResult.Error("Error al leer la imagen seleccionada")
        } catch (_: Exception) {
            WallpaperSaveResult.Error("El archivo seleccionado no es una imagen válida")
        }
    }

    fun delete(context: Context, file: File): Boolean {
        return try {
            val canonicalTarget = file.canonicalFile
            val canonicalDir = directory(context).canonicalFile
            if (canonicalTarget.parentFile != canonicalDir) return false
            canonicalTarget.delete()
        } catch (_: IOException) {
            false
        }
    }

    /**
     * Escribe a un temporal con límite de bytes, valida cabecera de imagen sin decodificar píxeles
     * en RAM y reemplaza atómicamente el archivo destino.
     */
    private fun writeValidatedWallpaper(
        directory: File,
        name: String,
        input: InputStream
    ): WallpaperSaveResult {
        if (!directory.exists() && !directory.mkdirs()) {
            return WallpaperSaveResult.Error("No se pudo preparar la carpeta de fondos")
        }
        val target = File(directory, name)
        val temporary = File.createTempFile("wallpaper-", ".tmp", directory)
        var renamed = false
        return try {
            val buffer = ByteArray(16 * 1024)
            var totalBytes = 0L
            temporary.outputStream().use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    totalBytes += read
                    if (totalBytes > MAX_WALLPAPER_BYTES) {
                        return WallpaperSaveResult.Error("La imagen supera el límite de 25 MB")
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }

            if (totalBytes == 0L || !isValidImageFile(temporary)) {
                return WallpaperSaveResult.Error("El archivo está dañado o no es una imagen compatible")
            }

            // En sistemas POSIX/Android renameTo dentro del mismo directorio reemplaza atómicamente
            if (!temporary.renameTo(target)) {
                return WallpaperSaveResult.Error("No se pudo finalizar el guardado del fondo")
            }
            renamed = true
            WallpaperSaveResult.Success(target)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            WallpaperSaveResult.Error("Error al escribir el fondo en almacenamiento")
        } finally {
            if (!renamed) temporary.delete()
        }
    }

    private fun isValidImageFile(file: File): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth > 0 && options.outHeight > 0
    }
}
