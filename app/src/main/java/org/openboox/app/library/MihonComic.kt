package org.openboox.app.library

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException

internal data class MihonComic(private val document: Uri, private val series: String, private val name: String) {
    fun copyTo(resolver: ContentResolver, imports: LibraryImports, folder: Uri): Boolean {
        val input = resolver.openInputStream(document) ?: throw IOException("Cannot read comic")
        return input.use { imports.save(folder, listOf("local", series, name), it, -1) != null }
    }

    fun saveState(): Array<String> = arrayOf(document.toString(), series, name)

    companion object {
        fun from(book: Book): MihonComic = MihonComic(
            book.file.uri,
            LibraryImports.filename(book.series?.name ?: book.title, "Comic"),
            LibraryImports.filename(book.file.name.substringBeforeLast('.'), "Kapitel") + ".cbz",
        )

        fun restore(state: Array<String>?): MihonComic? =
            state?.takeIf { it.size == 3 }?.let { MihonComic(Uri.parse(it[0]), it[1], it[2]) }
    }
}
