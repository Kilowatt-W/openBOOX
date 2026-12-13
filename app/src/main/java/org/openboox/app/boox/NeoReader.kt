package org.openboox.app.boox

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import org.openboox.app.R
import org.openboox.app.reader.ReadingApps

internal object NeoReader {
    const val PACKAGE_NAME = "com.onyx.kreader"

    private const val EPUB = "application/epub+zip"
    private const val PDF = "application/pdf"

    fun documentPicker(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "*/*"
        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(EPUB, PDF))
        putExtra(Intent.EXTRA_LOCAL_ONLY, true)
    }

    fun documentMimeType(resolver: ContentResolver, document: Uri): String? {
        if (document.scheme != ContentResolver.SCHEME_CONTENT) return null

        return when (val mimeType = resolver.getType(document)) {
            EPUB, PDF -> mimeType
            null, "application/octet-stream" -> mimeTypeFromName(resolver, document)
            else -> null
        }
    }

    private fun mimeTypeFromName(resolver: ContentResolver, document: Uri): String? {
        val name = resolver.query(document, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: return null

        return bookMimeFromName(name)
    }

    fun bookMimeFromName(name: String): String? =
        when (name.substringAfterLast('.', "").lowercase()) {
            "epub" -> EPUB
            "pdf" -> PDF
            else -> null
        }

    fun launch(activity: Activity, document: Uri, mimeType: String): Int = try {
        activity.startActivity(openDocument(document, mimeType))
        R.string.reader_request_sent
    } catch (_: ActivityNotFoundException) {
        R.string.reader_no_handler
    } catch (_: SecurityException) {
        R.string.reader_access_denied
    }

    private fun openDocument(document: Uri, mimeType: String): Intent =
        ReadingApps.viewIntent(document, mimeType).setPackage(PACKAGE_NAME)
}
