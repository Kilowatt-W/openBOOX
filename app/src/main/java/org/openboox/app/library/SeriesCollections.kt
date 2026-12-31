package org.openboox.app.library

import android.net.Uri
import java.text.Normalizer
import java.util.Locale

internal data class BookCollection(val name: String, val books: List<Book>, val saved: ReadingList? = null) {
    val coverBook: Book? get() = books.firstOrNull { !it.info.cover.isNullOrBlank() }
    val authors: List<String> get() = books.asSequence().map { it.info.author.trim() }
        .filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) }.take(2).toList()

    fun unfinishedOnly(): BookCollection? {
        val remaining = books.filter(Book::unfinished)
        return if (remaining.isEmpty()) null else copy(books = remaining)
    }
}

internal object SeriesCollections {
    private val spaces = Regex("""\s+""")
    private val separators = Regex("""[\s.\p{Pd}]+""")
    private val volume = Regex(
        """(?:(?<=[\s.:(\[\p{Pd}])(?:(?<marker>Band|Bd|Teil|Folge|Buch|Heft|Volume|Vol|Book|Tome|Nr)\.?[\s\p{Pd}]*)?|(?<hash>#)\s*)""" +
            """(?<number>[0-9]{1,4}(?:[.,][0-9]{1,2})?)(?![.,][0-9])(?=$|[\s.:,)\]\p{Pd}])""",
        RegexOption.IGNORE_CASE,
    )

    fun resolve(books: List<Book>): Map<Uri, SeriesPosition> {
        val eligible = books.filter { it.seriesOverride?.name != "" }
        val named = eligible.associateWith { it.seriesOverride?.name ?: it.info.series.trim() }
        val knownSeries = named.values.filter(String::isNotEmpty).associateBy(::seriesKey)
        val candidates = eligible.associateWith(::candidates)
        val inferred = candidates.filterKeys { named.getValue(it).isEmpty() }.values.flatten()
            .groupBy(Candidate::key)
            .filterValues { matches -> matches.map(Candidate::number).distinct().size >= 2 }

        val series = linkedMapOf<String, MutableList<Member>>()
        for (book in eligible) {
            val name = named.getValue(book)
            val matches = candidates.getValue(book)
            if (name.isNotEmpty()) {
                val key = seriesKey(name)
                val number = if (book.seriesOverride != null) book.seriesOverride.number
                else book.info.seriesNumber ?: matches.firstOrNull { it.key == key }?.number
                series.getOrPut(key, ::mutableListOf).add(Member(book, name, number))
            } else {
                val match = matches.firstOrNull { it.key in knownSeries || it.key in inferred } ?: continue
                series.getOrPut(match.key, ::mutableListOf).add(Member(book, match.name, match.number))
            }
        }

        return buildMap {
            for ((key, members) in series) {
                val knownName = knownSeries[key]
                if (knownName == null && members.map(Member::number).distinct().size < 2) continue
                val name = knownName ?: members.minBy { it.number ?: Double.MAX_VALUE }.name
                for (member in members) put(member.book.file.uri, SeriesPosition(name, member.number))
            }
        }
    }

    fun group(books: List<Book>): List<BookCollection> =
        books.filter { it.series != null }.groupBy { it.series!!.name }.map { (name, members) ->
            BookCollection(name, members.sortedWith(
                compareBy<Book> { it.series?.number ?: Double.MAX_VALUE }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            ))
        }

    fun next(book: Book, books: List<Book>): Book? {
        val series = book.series ?: return null
        val current = series.number ?: return null
        if (book.state != ReadingState.FINISHED) return null
        return books.asSequence().filter {
            val position = it.series ?: return@filter false
            position.name == series.name && (position.number ?: current) > current &&
                it.state != ReadingState.FINISHED
        }.minByOrNull { it.series?.number ?: Double.MAX_VALUE }
    }

    private fun candidates(book: Book): List<Candidate> {
        val names = listOf(book.title, book.file.name.substringBeforeLast('.')).distinct()
        return names.flatMap(::parse)
            .sortedByDescending(Candidate::marked)
            .distinctBy(Candidate::key)
    }

    private fun parse(value: String): List<Candidate> {
        val title = normalizedText(value)
        return volume.findAll(title).mapNotNull { match ->
            val name = title.substring(0, match.range.first)
                .trimEnd { it.isWhitespace() || it in ".:-–—,([" }
            if (name.none(Char::isLetter)) return@mapNotNull null
            val number = match.groups["number"]?.value?.replace(',', '.')?.toDoubleOrNull()
                ?: return@mapNotNull null
            val marked = match.groups["marker"] != null || match.groups["hash"] != null
            if (!marked && number in 1900.0..2099.0) return@mapNotNull null
            Candidate(name, number, marked)
        }.toList()
    }

    private fun normalizedText(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC).replace('_', ' ').replace(spaces, " ").trim()

    private fun seriesKey(name: String): String =
        normalizedText(name).lowercase(Locale.ROOT).replace(separators, " ").trim()

    private data class Candidate(val name: String, val number: Double, val marked: Boolean) {
        val key = seriesKey(name)
    }

    private data class Member(val book: Book, val name: String, val number: Double?)
}
