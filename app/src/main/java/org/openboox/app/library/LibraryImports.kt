package org.openboox.app.library

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID

internal class LibraryImports(private val resolver: ContentResolver) {
    @Synchronized
    fun save(tree: Uri, path: List<String>, input: InputStream, length: Long): Uri? {
        require(path.size in 1..16 && path.all(::validSegment))
        require(length in -1..MAX_BOOK_BYTES)
        val name = path.last()
        val format = BookFormat.fromName(name) ?: throw IOException("Unsupported book type")
        val stream = BufferedInputStream(input)
        val header = ByteArray(1024)
        stream.mark(header.size + 1)
        val wanted = if (length >= 0) minOf(header.size.toLong(), length).toInt() else header.size
        var count = 0
        while (count < wanted) {
            val read = stream.read(header, count, wanted - count)
            if (read < 0) break
            count += read
        }
        stream.reset()
        val validHeader = when (format) {
            BookFormat.PDF -> header.decodeToString(0, count).contains("%PDF-")
            BookFormat.EPUB, BookFormat.CBZ -> header.decodeToString(0, count).contains("PK\u0003\u0004")
            BookFormat.CBR -> hasRarSignature(header, count)
        }
        if (!validHeader) throw IOException("Invalid book data")

        var parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        for (dir in path.dropLast(1)) {
            val child = child(tree, parent, dir)
            parent = if (child == null) {
                DocumentsContract.createDocument(resolver, parent, Document.MIME_TYPE_DIR, dir)
                    ?: throw IOException("Cannot create book directory")
            } else {
                if (child.second != Document.MIME_TYPE_DIR) throw IOException("Book directory is a file")
                child.first
            }
        }
        if (child(tree, parent, name) != null) return null

        val temp = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", "openboox-${UUID.randomUUID()}.partial")
            ?: throw IOException("Cannot stage book")
        var renamed = false
        try {
            resolver.openOutputStream(temp, "w")?.use { out ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (length < 0 || total < length) {
                    if (Thread.currentThread().isInterrupted) throw IOException("Import cancelled")
                    val requested = if (length < 0) buffer.size else minOf(buffer.size.toLong(), length - total).toInt()
                    val read = stream.read(buffer, 0, requested)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BOOK_BYTES) throw IOException("Book too large")
                    out.write(buffer, 0, read)
                }
                if (length >= 0 && total != length) throw IOException("Incomplete transfer")
            } ?: throw IOException("Cannot write book")
            if (Thread.currentThread().isInterrupted) throw IOException("Import cancelled")
            if (child(tree, parent, name) != null) return null
            val book = DocumentsContract.renameDocument(resolver, temp, name)
                ?: throw IOException("Cannot finish book import")
            renamed = true
            return book
        } finally {
            if (!renamed) runCatching { DocumentsContract.deleteDocument(resolver, temp) }
        }
    }

    private fun hasRarSignature(header: ByteArray, count: Int): Boolean {
        if (count <= RAR_MARKER.size || !RAR_MARKER.indices.all { header[it] == RAR_MARKER[it] }) return false
        return when (header[RAR_MARKER.size].toInt()) {
            0 -> true
            1 -> count > RAR_MARKER.size + 1 && header[RAR_MARKER.size + 1] == 0.toByte()
            else -> false
        }
    }

    private fun child(tree: Uri, parent: Uri, name: String): Pair<Uri, String>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent))
        val fields = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        return resolver.query(children, fields, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1).equals(name, ignoreCase = true)) {
                    return@use DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0)) to
                        cursor.getString(2).orEmpty()
                }
            }
            null
        }
    }

    companion object {
        const val MAX_BOOK_BYTES = 512L * 1024 * 1024
        private val RAR_MARKER = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1a, 0x07)

        fun validSegment(value: String): Boolean =
            value.isNotBlank() && value != "." && value != ".." && value.toByteArray().size <= 255 &&
                value.none { it.isISOControl() || it in "\\/:*?\"<>|" }

        fun filename(value: String, fallback: String): String =
            value.map { if (it.isISOControl() || it in "\\/:*?\"<>|") '_' else it }
                .joinToString("").take(70).trim().trim('.').trim().ifBlank { fallback }
    }
}
