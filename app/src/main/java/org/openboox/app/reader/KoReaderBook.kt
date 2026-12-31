package org.openboox.app.reader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.openboox.app.resume.BookFolder
import java.io.IOException

internal class KoReaderBook(private val context: Context) {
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

    fun currentDocument(bookFolder: Uri): Uri? {
        val settings = saved ?: return null
        return try {
            val text = resolver.openInputStream(settings)?.bufferedReader()?.use { reader ->
                val chars = CharArray(MAX_SETTINGS_CHARS + 1)
                var length = 0
                while (length < chars.size) {
                    val count = reader.read(chars, length, chars.size - length)
                    if (count < 0) break
                    length += count
                }
                if (length > MAX_SETTINGS_CHARS) return null
                String(chars, 0, length)
            } ?: return null
            val path = lastKoReaderPath(text) ?: return null
            BookFolder.documentForPath(context, bookFolder, path)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private companion object {
        const val AUTHORITY = "com.android.externalstorage.documents"
        const val SETTINGS_FILE = "settings.reader.lua"
        const val SETTINGS_URI = "settings_uri"
        const val MAX_SETTINGS_CHARS = 512 * 1024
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
