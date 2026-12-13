package org.openboox.app.library

import android.content.Context
import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import org.openboox.app.boox.BooxLibrary
import org.openboox.app.resume.BookFolder

internal class BookIndex(private val context: Context, private val store: LibraryStore) {
    private val resolver = context.contentResolver
    private val archive = BookMetadata(context)

    fun refresh(folder: Uri, cancellation: CancellationSignal): LibrarySnapshot {
        val previous = store.snapshot(folder).books.associateBy { it.file.uri }
        val metadata = BooxLibrary.bookDetails(resolver, cancellation).mapNotNull { item ->
            val uri = BookFolder.documentForPath(context, folder, item.path) ?: return@mapNotNull null
            uri to item
        }.toMap()
        val imported = store.importMetadata(folder)
        val now = System.currentTimeMillis()
        val books = scan(folder, cancellation).map { file ->
            cancellation.throwIfCanceled()
            val old = previous[file.uri]
            val boox = metadata[file.uri]
            val embedded = if (old?.file == file && archive.hasCover(old.info.cover)) {
                old.info
            } else {
                archive.read(file, cancellation)
            }
            val catalog = imported[file.uri]
            val info = embedded.copy(
                title = catalog?.title.orEmpty().ifBlank { embedded.title.ifBlank { boox?.title.orEmpty() } },
                author = catalog?.author.orEmpty().ifBlank { embedded.author.ifBlank { boox?.author.orEmpty() } },
                series = catalog?.series.orEmpty().ifBlank { embedded.series.ifBlank { boox?.series.orEmpty() } },
                seriesNumber = catalog?.seriesNumber ?: embedded.seriesNumber,
                identifier = embedded.identifier.ifBlank { catalog?.identifier.orEmpty().ifBlank { boox?.isbn.orEmpty() } },
                cover = catalog?.cover?.takeIf(archive::hasCover) ?: embedded.cover,
            )
            val firstSeen = old?.firstSeen ?: now
            Book(
                file = file,
                info = info,
                firstSeen = firstSeen,
                added = boox?.added?.takeIf { it > 0 } ?: old?.added ?: firstSeen,
                lastRead = boox?.lastRead ?: old?.lastRead ?: 0,
                progress = boox?.progress ?: old?.progress,
            )
        }
        cancellation.throwIfCanceled()
        store.saveScan(folder, books)
        return store.snapshot(folder)
    }

    private fun scan(folder: Uri, cancellation: CancellationSignal): List<BookFile> {
        val pending = ArrayDeque<String>()
        val seen = mutableSetOf<String>()
        val files = mutableMapOf<Uri, BookFile>()
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED,
        )
        pending.add(DocumentsContract.getTreeDocumentId(folder))

        while (pending.isNotEmpty()) {
            cancellation.throwIfCanceled()
            val id = pending.removeFirst()
            if (!seen.add(id)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, id)
            val cursor = resolver.query(children, projection, null, cancellation)
                ?: error("Bücherordner nicht lesbar")
            cursor.use {
                while (it.moveToNext()) {
                    cancellation.throwIfCanceled()
                    val child = it.getString(0) ?: continue
                    if (it.getString(2) == Document.MIME_TYPE_DIR) {
                        pending.add(child)
                        continue
                    }
                    val name = it.getString(1) ?: continue
                    val mime = BookFormat.fromName(name)?.mime ?: continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(folder, child)
                    files[uri] = BookFile(uri, name, mime, it.getLong(3), it.getLong(4))
                }
            }
        }
        return files.values.toList()
    }
}
