package org.openboox.app

import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Switch
import org.openboox.app.library.Book
import org.openboox.app.library.BookCollection
import org.openboox.app.library.BookView
import org.openboox.app.library.LibraryPreferences
import org.openboox.app.library.LibrarySnapshot
import org.openboox.app.library.ReadingList
import org.openboox.app.library.SeriesCollections
import org.openboox.app.resume.BookFolder
import java.text.Collator
import java.util.Locale

internal enum class CollectionMode(val label: Int) {
    FOLDERS(R.string.collections_folders),
    SERIES(R.string.collections_series),
    AUTHORS(R.string.collections_authors),
    LISTS(R.string.collections_lists),
}

internal class CollectionsPane(
    private val context: Context,
    private val snapshot: LibrarySnapshot,
    initialMode: CollectionMode,
    private val onModeChanged: (CollectionMode) -> Unit,
    private val showBook: (Book) -> Unit,
    private val createList: (String) -> Unit,
    private val deleteList: (ReadingList) -> Unit,
    private val preferences: LibraryPreferences,
    private val hasFolder: Boolean,
    private val loading: Boolean,
    private val refresh: () -> Unit,
    private val chooseFolder: () -> Unit,
) {
    val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private var mode = initialMode

    init {
        showGroups()
    }

    private fun showGroups() {
        root.removeAllViews()
        val categories = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (category in CollectionMode.entries) {
            val button = context.action(context.getString(category.label)) {
                if (mode != category) {
                    mode = category
                    onModeChanged(category)
                    showGroups()
                }
            }.apply {
                isSelected = category == mode
                if (isSelected) setTypeface(typeface, Typeface.BOLD)
                minWidth = 0
                minimumWidth = 0
                setPadding(context.dp(4), 0, context.dp(4), 0)
            }
            categories.addView(button, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(categories)
        val filteredMode = mode == CollectionMode.SERIES || mode == CollectionMode.FOLDERS
        if (filteredMode) {
            root.addView(Switch(context).apply {
                setText(R.string.filter_unfinished)
                minHeight = context.dp(48)
                isChecked = preferences.unfinishedOnly
                setOnCheckedChangeListener { _, checked ->
                    preferences.unfinishedOnly = checked
                    showGroups()
                }
            })
        }
        if (hasFolder) {
            val label = if (loading) R.string.library_indexing else R.string.collections_refresh
            root.addView(context.action(context.getString(label), refresh).apply { isEnabled = !loading })
        } else if (mode != CollectionMode.LISTS) {
            root.addView(context.label(context.getString(R.string.resume_folder_required)))
            root.addView(context.action(context.getString(R.string.resume_choose_folder), chooseFolder))
            return
        }
        if (mode == CollectionMode.LISTS) {
            root.addView(context.action(context.getString(R.string.collection_create)) { askName() })
        }
        val allGroups = when (mode) {
            CollectionMode.LISTS -> listOf(
                BookCollection(context.getString(R.string.filter_favorites), snapshot.books.filter(Book::favorite)),
            ) + snapshot.lists.map { list ->
                BookCollection(list.name, snapshot.books.filter { list.id in it.collections }, list)
            }
            CollectionMode.AUTHORS -> authorGroups()
            CollectionMode.SERIES -> SeriesCollections.group(snapshot.books)
            CollectionMode.FOLDERS -> folderGroups()
        }
        val onlyUnfinished = filteredMode && preferences.unfinishedOnly
        val visible = if (onlyUnfinished) allGroups.mapNotNull(BookCollection::unfinishedOnly) else allGroups
        val groups = if (mode == CollectionMode.LISTS) visible else {
            val order = Collator.getInstance().apply { strength = Collator.PRIMARY }
            visible.sortedWith { a, b -> order.compare(a.name, b.name) }
        }
        if (groups.isEmpty()) {
            val hint = when {
                loading -> R.string.library_indexing
                onlyUnfinished && allGroups.isNotEmpty() -> R.string.collections_no_unfinished
                snapshot.books.isEmpty() -> R.string.library_empty
                mode == CollectionMode.FOLDERS -> R.string.collections_no_folders
                mode == CollectionMode.SERIES -> R.string.collections_no_series
                else -> R.string.collections_empty
            }
            root.addView(context.label(context.getString(hint)))
            return
        }
        val list = ListView(context).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, groups.map {
                context.getString(R.string.collection_row, it.name, it.books.size)
            })
            onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ -> showGroup(groups[position]) }
            onItemLongClickListener = AdapterView.OnItemLongClickListener { _, _, position, _ ->
                val saved = groups[position].saved ?: return@OnItemLongClickListener false
                askDelete(saved)
                true
            }
        }
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun authorGroups(): List<BookCollection> {
        val groups = linkedMapOf<String, MutableList<Book>>()
        for (book in snapshot.books) {
            val authors = book.info.author.split(',', ';').map(String::trim)
            for (author in authors.filter(String::isNotBlank).distinct()) {
                groups.getOrPut(author, ::mutableListOf).add(book)
            }
        }
        return groups.map { (author, books) ->
            BookCollection(author, books.sortedWith(
                compareBy<Book> { it.series?.number ?: Double.MAX_VALUE }.thenBy { it.title.lowercase() },
            ))
        }
    }

    private fun folderGroups(): List<BookCollection> =
        snapshot.books.mapNotNull { book ->
            BookFolder.relativeParent(book.file.uri)?.let { parent -> parent to book }
        }.groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 2 }
            .map { (parent, books) ->
                val name = parent.replace("/", " / ").ifEmpty { context.getString(R.string.collections_root_folder) }
                BookCollection(name, books.sortedBy { it.title.lowercase(Locale.ROOT) })
            }

    private fun showGroup(group: BookCollection) {
        root.removeAllViews()
        root.addView(context.action(context.getString(R.string.collection_back)) { showGroups() })
        root.addView(context.label(group.name, 24f).apply {
            setTypeface(typeface, Typeface.BOLD)
            isAccessibilityHeading = true
        })
        if (group.books.isEmpty()) {
            root.addView(context.label(context.getString(R.string.library_empty)))
            return
        }
        val books = BookAdapter(context, BookView.LIST).apply { replace(group.books) }
        val list = ListView(context).apply {
            adapter = books
            onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ -> showBook(books.getItem(position)) }
        }
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun askName() {
        val input = EditText(context).apply {
            hint = context.getString(R.string.collection_name)
            setSingleLine()
            filters = arrayOf(android.text.InputFilter.LengthFilter(80))
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.collection_create)
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) createList(name)
            }
            .show()
    }

    private fun askDelete(list: ReadingList) {
        AlertDialog.Builder(context)
            .setMessage(context.getString(R.string.collection_delete, list.name))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> deleteList(list) }
            .show()
    }
}
