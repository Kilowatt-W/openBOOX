package org.openboox.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import org.openboox.app.library.Book
import org.openboox.app.library.BookMetadata
import org.openboox.app.library.BookView
import org.openboox.app.library.ReadingState
import kotlin.math.roundToInt

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

internal fun Context.label(text: CharSequence, size: Float = 16f): TextView =
    TextView(this).apply {
        this.text = text
        textSize = size
    }

internal fun Context.action(text: CharSequence, handler: () -> Unit): Button =
    Button(this).apply {
        this.text = text
        isAllCaps = false
        minHeight = dp(48)
        setOnClickListener { handler() }
    }

internal fun Context.options(labels: List<CharSequence>, selected: Int, changed: (Int) -> Unit): Spinner {
    return Spinner(this).apply {
        minimumHeight = dp(48)
        adapter = ArrayAdapter(this@options, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        setSelection(selected, false)
        onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                changed(position)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
    }
}

internal fun Context.stateName(state: ReadingState): String = getString(when (state) {
    ReadingState.AUTOMATIC -> R.string.state_automatic
    ReadingState.NEW -> R.string.filter_new
    ReadingState.READING -> R.string.filter_reading
    ReadingState.FINISHED -> R.string.filter_finished
})

internal fun Context.bookProgress(progress: Float): String =
    getString(R.string.book_progress, (100 * progress).roundToInt())

internal fun Context.bookProgress(book: Book): String =
    book.progress?.let(::bookProgress) ?: stateName(book.state)

internal fun ImageView.showCover(book: Book?, placeholder: Int = R.drawable.ic_openboox) {
    applyThemeImageColors()
    val name = book?.info?.cover
    if (name == null) {
        setImageResource(placeholder)
        return
    }
    val image = CoverImages.cache.get(name) ?: BitmapFactory.decodeFile(
        BookMetadata.coverFile(context, name).absolutePath,
    )?.also { CoverImages.cache.put(name, it) }
    if (image == null) {
        setImageResource(placeholder)
    } else {
        setImageBitmap(image)
    }
}

private object CoverImages {
    val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
}

internal class BookAdapter(private val context: Context, private val view: BookView) : BaseAdapter() {
    private var books: List<Book> = emptyList()

    fun replace(books: List<Book>) {
        this.books = books
        notifyDataSetChanged()
    }

    override fun getCount(): Int = books.size
    override fun getItem(position: Int): Book = books[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
        val row = recycled ?: LayoutInflater.from(context).inflate(
            if (view == BookView.COVERS) R.layout.book_cover else R.layout.book_row, parent, false,
        )
        val book = getItem(position)
        val cover = row.findViewById<ImageView>(R.id.book_cover_image)
        cover.visibility = if (view == BookView.COMPACT) View.GONE else View.VISIBLE
        if (cover.visibility == View.VISIBLE) cover.showCover(book)
        row.findViewById<TextView>(R.id.book_title).text = book.title
        row.findViewById<TextView>(R.id.book_subtitle).apply {
            text = listOf(book.info.author, book.series?.name.orEmpty()).filter(String::isNotBlank).joinToString(" · ")
            visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        }
        row.findViewById<TextView>(R.id.book_progress_text).text = context.bookProgress(book)
        row.findViewById<TextView>(R.id.book_favorite).visibility = if (book.favorite) View.VISIBLE else View.GONE
        return row
    }
}
