package org.openboox.app.transfer

import org.openboox.app.R
import org.openboox.app.boox.BooxAnnotations.Note
import org.openboox.app.library.Book
import java.io.Writer
import java.time.Instant
import java.util.Locale

internal object AnnotationExport {
    enum class Format(val label: Int, val mime: String, val extension: String) {
        MARKDOWN(R.string.annotation_markdown, "text/markdown", "md"),
        CSV(R.string.annotation_csv, "text/csv", "csv"),
    }

    fun write(out: Writer, format: Format, book: Book, notes: List<Note>) {
        when (format) {
            Format.MARKDOWN -> markdown(out, book, notes)
            Format.CSV -> csv(out, book, notes)
        }
    }

    private fun markdown(out: Writer, book: Book, notes: List<Note>) {
        out.appendLine("# " + escapeMarkdown(book.title.lines().joinToString(" ")))
        if (book.info.author.isNotBlank()) out.appendLine(escapeMarkdown(book.info.author.lines().joinToString(" ")))
        for (annotation in notes) {
            out.appendLine()
            val heading = listOfNotNull(
                annotation.page?.let { "Seite $it" },
                annotation.chapter.takeIf(String::isNotBlank)?.lines()?.joinToString(" ")?.let(::escapeMarkdown),
            )
            if (heading.isNotEmpty()) out.appendLine("## " + heading.joinToString(" · "))
            if (annotation.quote.isNotBlank()) {
                annotation.quote.lineSequence().forEach { out.appendLine("> " + escapeMarkdown(it)) }
                out.appendLine()
            }
            if (annotation.note.isNotBlank()) {
                out.appendLine("**Notiz**")
                annotation.note.lineSequence().forEach { out.appendLine(escapeMarkdown(it)) }
            }
        }
    }

    private fun csv(out: Writer, book: Book, notes: List<Note>) {
        out.append('\uFEFF')
        out.append("Titel,Autor,Seite,Kapitel,Markierung,Notiz,Farbe,Erstellt\r\n")
        for (annotation in notes) {
            val fields = listOf(
                book.title, book.info.author, annotation.page?.toString().orEmpty(), annotation.chapter,
                annotation.quote, annotation.note, annotation.color?.let { String.format(Locale.ROOT, "#%06X", it and 0xffffff) }.orEmpty(),
                annotation.created?.let { Instant.ofEpochMilli(it).toString() }.orEmpty(),
            )
            out.append(fields.joinToString(",", transform = ::csvCell)).append("\r\n")
        }
    }

    private fun csvCell(value: String): String {
        val startsFormula = value.trimStart().firstOrNull()?.let { it in "=+-@" } == true ||
            value.startsWith('\t') || value.startsWith('\r')
        return "\"" + (if (startsFormula) "'" else "") + value.replace("\"", "\"\"") + "\""
    }

    private fun escapeMarkdown(value: String): String = buildString {
        for (char in value) {
            if (char in "\\\u0060*_{}[]<>()#+-.!|") append('\\')
            append(char)
        }
    }
}
