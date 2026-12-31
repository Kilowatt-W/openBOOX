package org.openboox.app.reader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.openboox.app.resume.BookFolder
import java.io.IOException

internal class KoReaderBook(private val context: Context) {
    data class Current(val document: Uri, val progress: Float?)

    private val preferences = context.getSharedPreferences("koreader", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver

    private val saved: Uri?
        get() = preferences.getString(SETTINGS_URI, null)?.let(Uri::parse)

    val isLinked: Boolean
        get() {
            val document = saved ?: return false
            return resolver.persistedUriPermissions.any { it.uri == document && it.isReadPermission }
        }

    fun picker(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("*/*")
        .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        .putExtra(DocumentsContract.EXTRA_INITIAL_URI,
            DocumentsContract.buildDocumentUri(AUTHORITY, "primary:koreader"))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)

    fun link(document: Uri): Boolean {
        if (document.authority != AUTHORITY || !DocumentsContract.isDocumentUri(context, document) ||
            DocumentsContract.getDocumentId(document).substringAfter(':').substringAfterLast('/') != SETTINGS_FILE) {
            return false
        }
        try {
            resolver.takePersistableUriPermission(document, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            return false
        }
        val previous = saved
        preferences.edit().putString(SETTINGS_URI, document.toString()).apply()
        if (previous != document) release(previous)
        return true
    }

    fun unlink() {
        val previous = saved
        preferences.edit().remove(SETTINGS_URI).apply()
        release(previous)
    }

    private fun release(document: Uri?) {
        if (document == null) return
        try {
            resolver.releasePersistableUriPermission(document, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Access may already have been revoked.
        }
    }

    fun currentBook(bookFolder: Uri): Current? {
        val settings = saved ?: return null
        val path = readMetadata(settings, ::lastKoReaderPath) ?: return null
        val document = BookFolder.documentForPath(context, bookFolder, path) ?: return null
        val progress = koReaderSidecarPath(path)
            ?.let { BookFolder.documentForPath(context, bookFolder, it) }
            ?.let { readMetadata(it, ::koReaderProgress) }
        return Current(document, progress)
    }

    private fun <T> readMetadata(uri: Uri, parse: (String) -> T?): T? = try {
        resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val chars = CharArray(MAX_METADATA_CHARS)
            var length = 0
            while (length < chars.size) {
                val count = reader.read(chars, length, chars.size - length)
                if (count < 0) break
                length += count
            }
            val text = String(chars, 0, length)
            // Discard a partial final line from a large file.
            parse(if (length == chars.size) text.substringBeforeLast('\n', "") else text)
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private companion object {
        const val AUTHORITY = "com.android.externalstorage.documents"
        const val SETTINGS_FILE = "settings.reader.lua"
        const val SETTINGS_URI = "settings_uri"
        const val MAX_METADATA_CHARS = 512 * 1024
    }
}

// KOReader's serialized table indents top-level fields by four spaces. Read only the
// lastfile literal and leave the rest of the Lua file uninterpreted.
private val lastFile = Regex("""(?m)^    \["lastfile"\][ \t]*=[ \t]*"((?:[^"\\\r\n]|\\["\\])*+)"[ \t]*,?[ \t]*$""")
private val escapedPathCharacter = Regex("""\\(["\\])""")

internal fun lastKoReaderPath(settings: String): String? {
    val line = settings.lineSequence().firstOrNull { it.startsWith("    [\"lastfile\"]") } ?: return null
    if (line.length > 4096) return null
    val value = lastFile.matchEntire(line)?.groupValues?.get(1) ?: return null
    val path = escapedPathCharacter.replace(value) { it.groupValues[1] }
    return path.takeIf { it.startsWith('/') && it.none(Char::isISOControl) }
}

internal fun koReaderSidecarPath(path: String): String? {
    val directory = path.substringBeforeLast('/')
    val filename = path.substringAfterLast('/')
    val extension = filename.substringAfterLast('.', "")
    val base = filename.substringBeforeLast('.')
    if (extension.isEmpty() || base.isEmpty()) return null
    return "$directory/$base.sdr/metadata.$extension.lua"
}

private val percentFinished = Regex(""" {4}\["percent_finished"\][ \t]*=[ \t]*([^, \t]+)[ \t]*,?[ \t]*""")

internal fun koReaderProgress(metadata: String): Float? {
    val line = metadata.lineSequence().firstOrNull { it.startsWith("    [\"percent_finished\"]") } ?: return null
    if (line.length > 128) return null
    val value = percentFinished.matchEntire(line)?.groupValues?.get(1)?.toFloatOrNull() ?: return null
    return value.takeIf { it in 0f..1f }
}
