package org.openboox.app.library

import android.content.Context
import org.openboox.app.R
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

internal enum class BookSort(val label: Int, val numeric: Boolean = true) {
    LAST_READ(R.string.sort_last_read),
    ADDED(R.string.sort_added),
    MODIFIED(R.string.sort_modified),
    TITLE(R.string.sort_title, false),
    AUTHOR(R.string.sort_author, false),
    PROGRESS(R.string.sort_progress),
    SERIES(R.string.sort_series, false),
}

internal enum class BookFilter(val label: Int) {
    ALL(R.string.filter_all), NEW(R.string.filter_new), READING(R.string.filter_reading),
    FINISHED(R.string.filter_finished), FAVORITES(R.string.filter_favorites),
    DUPLICATES(R.string.filter_duplicates),
}

internal enum class BookView(val label: Int) {
    LIST(R.string.view_list), COVERS(R.string.view_covers), COMPACT(R.string.view_compact),
}

internal class LibraryPreferences(context: Context) {
    private val storage = context.getSharedPreferences("library_view", Context.MODE_PRIVATE)

    var sort: BookSort
        get() = BookSort.entries.getOrElse(storage.getInt("sort", 0)) { BookSort.LAST_READ }
        set(value) {
            storage.edit().putInt("sort", value.ordinal).putBoolean("reversed", false).apply()
        }

    var reversed: Boolean
        get() = storage.getBoolean("reversed", false)
        set(value) { storage.edit().putBoolean("reversed", value).apply() }

    var filter: BookFilter
        get() = BookFilter.entries.getOrElse(storage.getInt("filter", 0)) { BookFilter.ALL }
        set(value) {
            val update = storage.edit().putInt("filter", value.ordinal)
            if (value == BookFilter.FINISHED) update.putBoolean("unfinished_only", false)
            update.apply()
        }

    var unfinishedOnly: Boolean
        get() = storage.getBoolean("unfinished_only", false)
        set(value) {
            val update = storage.edit().putBoolean("unfinished_only", value)
            if (value && filter == BookFilter.FINISHED) update.putInt("filter", BookFilter.ALL.ordinal)
            update.apply()
        }

    var view: BookView
        get() = BookView.entries.getOrElse(storage.getInt("view", 0)) { BookView.LIST }
        set(value) { storage.edit().putInt("view", value.ordinal).apply() }

    fun select(books: List<Book>, search: String): List<Book> {
        val tokens = search.normalized().split(Regex("\\s+")).filter(String::isNotEmpty)
        val currentFilter = filter
        val onlyUnfinished = unfinishedOnly
        val duplicates = if (currentFilter == BookFilter.DUPLICATES) {
            books.groupingBy { it.duplicateKey() }.eachCount()
        } else {
            emptyMap()
        }
        val visible = books.filter { book ->
            if (onlyUnfinished && !book.unfinished) return@filter false
            val matches = when (currentFilter) {
                BookFilter.ALL -> true
                BookFilter.NEW -> book.state == ReadingState.NEW
                BookFilter.READING -> book.state == ReadingState.READING
                BookFilter.FINISHED -> book.state == ReadingState.FINISHED
                BookFilter.FAVORITES -> book.favorite
                BookFilter.DUPLICATES -> (duplicates[book.duplicateKey()] ?: 0) > 1
            }
            if (!matches || tokens.isEmpty()) return@filter matches
            val haystack = listOf(book.title, book.info.author, book.series?.name.orEmpty(), book.file.name, book.info.identifier)
                .joinToString(" ").normalized()
            tokens.all(haystack::contains)
        }
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        val titleOrder = Comparator<Book> { a, b -> collator.compare(a.title, b.title) }
        val primary = when (sort) {
            BookSort.LAST_READ -> compareByDescending(Book::lastRead)
            BookSort.ADDED -> compareByDescending(Book::added)
            BookSort.MODIFIED -> compareByDescending<Book> { it.file.modified }
            BookSort.TITLE -> titleOrder
            BookSort.AUTHOR -> Comparator<Book> { a, b -> collator.compare(a.info.author, b.info.author) }
            BookSort.PROGRESS -> compareByDescending<Book> { it.progress ?: -1f }
            BookSort.SERIES -> Comparator<Book> { a, b ->
                collator.compare(a.series?.name.orEmpty(), b.series?.name.orEmpty())
            }.thenBy { it.series?.number ?: Double.MAX_VALUE }
        }
        val order = if (reversed) primary.reversed() else primary
        return visible.sortedWith(order.then(titleOrder).thenBy { it.file.uri.toString() })
    }

    private fun Book.duplicateKey(): String =
        info.identifier.normalized().ifBlank { "${title.normalized()}|${info.author.normalized()}" }

    private fun String.normalized(): String =
        Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").trim()
}
