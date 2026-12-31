package org.openboox.app

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import org.openboox.app.library.Book
import org.openboox.app.library.BookCollection

internal class CollectionAdapter(
    private val context: Context,
    private val groups: List<BookCollection>,
    private val mode: CollectionMode,
    private val showUnfinishedCount: Boolean,
) : BaseAdapter() {
    override fun getCount(): Int = groups.size
    override fun getItem(position: Int): BookCollection = groups[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
        val row = recycled ?: LayoutInflater.from(context).inflate(R.layout.collection_row, parent, false)
        val group = getItem(position)
        val countLabel = if (mode == CollectionMode.SERIES) R.plurals.collection_volumes else R.plurals.collection_books
        val count = context.resources.getQuantityString(countLabel, group.books.size, group.books.size)
        row.findViewById<ImageView>(R.id.collection_cover).showCover(group.coverBook, R.drawable.ic_tab_reading)
        row.findViewById<TextView>(R.id.collection_title).text = group.name
        row.findViewById<TextView>(R.id.collection_author).apply {
            val authors = if (mode == CollectionMode.AUTHORS) emptyList() else group.authors
            text = if (authors.size > 1) context.getString(R.string.collection_mixed_authors) else authors.firstOrNull()
            visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
        }
        row.findViewById<TextView>(R.id.collection_book_count).text = if (showUnfinishedCount) {
            context.getString(R.string.collection_count_with_unfinished, count, group.books.count(Book::unfinished))
        } else count
        return row
    }
}
