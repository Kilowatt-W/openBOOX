package org.openboox.app.boox

import android.content.Context
import android.database.Cursor
import android.net.Uri
import org.openboox.app.resume.BookFolder
import java.io.IOException

internal object BooxAnnotations {
    private val annotationUri = Uri.parse("content://${BooxLibrary.AUTHORITY}/Annotation")

    data class Note(
        val quote: String,
        val note: String,
        val chapter: String,
        val page: Int?,
        val position: Long?,
        val color: Int?,
        val created: Long?,
    )

    fun read(context: Context, folder: Uri, document: Uri): List<Note> {
        val resolver = context.contentResolver
        val ids = resolver.query(BooxLibrary.METADATA, null, null, null, null)?.use { cursor ->
            if (cursor.getColumnIndex("uuid") < 0 ||
                (cursor.getColumnIndex("nativeAbsolutePath") < 0 && cursor.getColumnIndex("location") < 0)) {
                throw IOException("Unsupported NeoReader metadata schema")
            }
            buildSet<String> {
                while (cursor.moveToNext()) {
                    val path = cursor.value("nativeAbsolutePath") ?: cursor.value("location") ?: continue
                    if (!path.startsWith('/') || BookFolder.documentForPath(context, folder, path) != document) continue
                    cursor.value("uuid")?.let(::add)
                }
            }
        } ?: throw IOException("NeoReader metadata is unavailable")
        if (ids.isEmpty()) return emptyList()

        val notes = mutableListOf<Pair<Note, Long>>()
        for (batch in ids.chunked(100)) {
            val parameters = batch.joinToString(",") { "?" }
            val cursor = resolver.query(annotationUri, null, "idString IN ($parameters)", batch.toTypedArray(), null)
                ?: throw IOException("NeoReader annotations are unavailable")
            cursor.use {
                val allowed = batch.toSet()
                if (it.getColumnIndex("idString") < 0 || (it.getColumnIndex("quote") < 0 && it.getColumnIndex("note") < 0)) {
                    throw IOException("Unsupported NeoReader annotation schema")
                }
                while (it.moveToNext()) {
                    val id = it.value("idString") ?: continue
                    if (id !in allowed || (it.value("status")?.toIntOrNull() ?: 0) != 0) continue
                    val quote = it.value("quote").orEmpty()
                    val note = it.value("note").orEmpty()
                    if (quote.isBlank() && note.isBlank()) continue
                    val page = it.value("pageNumber")?.toIntOrNull()?.takeIf { number -> number in 0 until Int.MAX_VALUE }
                    notes.add(Note(
                        quote, note, it.value("chapter").orEmpty(), page?.plus(1),
                        it.value("locationBeginInt")?.toLongOrNull(),
                        it.value("color")?.toIntOrNull(),
                        it.value("createdAt")?.toLongOrNull()?.takeIf { time -> time > 0 },
                    ) to (it.value("updatedAt")?.toLongOrNull() ?: 0))
                }
            }
        }
        return notes.sortedByDescending { it.second }.map { it.first }.distinct()
            .sortedWith(compareBy<Note> { it.page ?: Int.MAX_VALUE }
                .thenBy { it.position ?: Long.MAX_VALUE }.thenBy { it.created ?: Long.MAX_VALUE })
    }

    private fun Cursor.value(column: String): String? {
        val index = getColumnIndex(column)
        return if (index >= 0) getString(index)?.takeUnless { it.isBlank() || it == "NULL" } else null
    }
}
