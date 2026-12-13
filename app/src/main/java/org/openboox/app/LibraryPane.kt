package org.openboox.app

import android.content.Context
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.EditText
import android.widget.GridView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import org.openboox.app.library.Book
import org.openboox.app.library.BookFilter
import org.openboox.app.library.BookSort
import org.openboox.app.library.BookView
import org.openboox.app.library.LibraryPreferences

internal class LibraryPane(
    private val context: Context,
    private val preferences: LibraryPreferences,
    initialSearch: String,
    private val changeSearch: (String) -> Unit,
    refresh: () -> Unit,
    openImports: () -> Unit,
    private val showBook: (Book) -> Unit,
) {
    val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val summary = context.label("", 14f)
    private val empty = context.label(context.getString(R.string.library_empty), 16f).apply {
        setPadding(0, context.dp(24), 0, 0)
    }
    private val results = android.widget.FrameLayout(context)
    private var grid: AdapterView<*>? = null
    private var adapter: BookAdapter? = null
    private var books: List<Book> = emptyList()
    private var search = initialSearch
    private var loading = false
    private val direction = context.action("") {
        preferences.reversed = !preferences.reversed
        applyFilters()
    }

    init {
        val searchBox = EditText(context).apply {
            hint = context.getString(R.string.library_search)
            setSingleLine()
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setText(search)
            setOnEditorActionListener { _, _, _ ->
                context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    .hideSoftInputFromWindow(windowToken, 0)
                clearFocus()
                true
            }
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
                    search = text?.toString().orEmpty()
                    changeSearch(search)
                    applyFilters()
                }
                override fun afterTextChanged(text: android.text.Editable?) = Unit
            })
        }
        root.addView(searchBox, LinearLayout.LayoutParams(-1, context.dp(54)))

        val sorting = context.options(BookSort.entries.map { context.getString(it.label) }, preferences.sort.ordinal) {
            val value = BookSort.entries[it]
            if (value != preferences.sort) {
                preferences.sort = value
                applyFilters()
            }
        }.apply { contentDescription = context.getString(R.string.library_sort) }
        val unfinished = Switch(context).apply {
            setText(R.string.filter_unfinished)
            minHeight = context.dp(48)
            isChecked = preferences.unfinishedOnly
        }
        val filter = context.options(BookFilter.entries.map { context.getString(it.label) }, preferences.filter.ordinal) {
            val value = BookFilter.entries[it]
            if (value != preferences.filter) {
                preferences.filter = value
                unfinished.isChecked = preferences.unfinishedOnly
                applyFilters()
            }
        }.apply { contentDescription = context.getString(R.string.library_filter) }
        val view = context.options(BookView.entries.map { context.getString(it.label) }, preferences.view.ordinal) {
            val value = BookView.entries[it]
            if (value != preferences.view) {
                preferences.view = value
                configureResults()
                applyFilters()
            }
        }.apply { contentDescription = context.getString(R.string.library_view) }
        unfinished.setOnCheckedChangeListener { _, checked ->
            if (preferences.unfinishedOnly != checked) {
                preferences.unfinishedOnly = checked
                filter.setSelection(preferences.filter.ordinal)
                applyFilters()
            }
        }
        root.addView(controls(sorting, filter, direction))
        root.addView(controls(view, summary, context.action(context.getString(R.string.library_refresh), refresh)))
        root.addView(controls(
            unfinished, context.action(context.getString(R.string.library_import), openImports),
        ))
        root.addView(results, LinearLayout.LayoutParams(-1, 0, 1f))
        configureResults()
    }

    fun replace(books: List<Book>, loading: Boolean) {
        this.books = books
        this.loading = loading
        applyFilters()
    }

    fun turnPage(forward: Boolean): Boolean {
        val list = grid as? android.widget.AbsListView ?: return false
        if (list.count == 0) return false
        val visible = (list.lastVisiblePosition - list.firstVisiblePosition).coerceAtLeast(1)
        val offset = if (forward) visible else -visible
        val target = (list.firstVisiblePosition + offset).coerceIn(0, list.count - 1)
        list.setSelection(target)
        return true
    }

    private fun configureResults() {
        results.removeAllViews()
        val mode = preferences.view
        val entries = BookAdapter(context, mode)
        val list = if (mode == BookView.COVERS) {
            GridView(context).apply {
                numColumns = GridView.AUTO_FIT
                columnWidth = context.dp(125)
                horizontalSpacing = context.dp(6)
                verticalSpacing = context.dp(10)
                stretchMode = GridView.STRETCH_COLUMN_WIDTH
                adapter = entries
            }
        } else {
            ListView(context).apply {
                dividerHeight = context.dp(1)
                adapter = entries
            }
        }
        list.id = R.id.library_books
        list.onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
            showBook(entries.getItem(position))
        }
        empty.id = R.id.library_empty
        results.addView(list, ViewGroup.LayoutParams(-1, -1))
        results.addView(empty, ViewGroup.LayoutParams(-1, -2))
        grid = list
        adapter = entries
    }

    private fun applyFilters() {
        val items = preferences.select(books, search)
        adapter?.replace(items)
        summary.text = if (loading) {
            context.getString(R.string.library_indexing)
        } else {
            context.resources.getQuantityString(R.plurals.library_count, books.size, items.size, books.size)
        }
        empty.text = context.getString(if (loading) R.string.library_indexing else R.string.library_empty)
        empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        grid?.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        val descending = preferences.sort.numeric != preferences.reversed
        direction.text = if (descending) "↓" else "↑"
        direction.contentDescription = context.getString(if (descending) R.string.sort_desc else R.string.sort_asc)
    }

    private fun controls(first: View, last: View): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(first, LinearLayout.LayoutParams(0, -2, 1f))
            addView(last, LinearLayout.LayoutParams(-2, -2))
        }

    private fun controls(first: View, second: View, last: View): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(first, LinearLayout.LayoutParams(0, -2, 1f))
            addView(second, LinearLayout.LayoutParams(0, -2, 1f))
            if (second is TextView) {
                second.maxLines = 2
                second.ellipsize = TextUtils.TruncateAt.END
            }
            addView(last, LinearLayout.LayoutParams(-2, -2))
        }
}
