package org.openboox.app.transfer

import android.content.Context
import android.net.Uri
import org.openboox.app.library.BookMetadata
import org.openboox.app.library.LibraryImports
import org.openboox.app.library.LibraryStore

internal class OpdsBookImport(
    private val context: Context,
    private val imports: LibraryImports,
    private val folder: Uri,
    private val directory: String,
) {
    enum class Result { SAVED, EXISTS, COVER_UNAVAILABLE, METADATA_UNAVAILABLE }

    fun save(client: OpdsCatalog, page: OpdsCatalog.Page, entry: OpdsCatalog.Entry, format: OpdsCatalog.Source): Result {
        val author = LibraryImports.filename(entry.info.author, directory)
        val title = LibraryImports.filename(entry.info.title, "Buch")
        val uri = client.download(page, format) { stream, size ->
            imports.save(folder, listOf(directory, author, "$title.${format.extension}"), stream, size)
        } ?: return Result.EXISTS

        val cover = entry.cover?.let { link ->
            runCatching { BookMetadata(context).saveCatalogCover(uri, client.cover(page, link)) }.getOrNull()
        }
        val saved = runCatching {
            LibraryStore(context).use { it.saveImportMetadata(folder, uri, entry.info.copy(cover = cover)) }
        }.isSuccess
        return when {
            !saved -> Result.METADATA_UNAVAILABLE
            entry.cover != null && cover == null -> Result.COVER_UNAVAILABLE
            else -> Result.SAVED
        }
    }
}
