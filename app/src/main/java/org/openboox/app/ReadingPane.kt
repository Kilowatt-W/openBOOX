package org.openboox.app

import android.content.Context
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.openboox.app.library.Book
import org.openboox.app.library.BookView
import org.openboox.app.reader.KindleBookWidget
import org.openboox.app.reader.ReadingApps

internal class ReadingPane(
    private val context: Context,
    private val showBook: (Book) -> Unit,
    private val read: (Book) -> Unit,
    private val openLibrary: () -> Unit,
    private val reopenReader: (String) -> Unit,
    private val kindleWidget: KindleBookWidget? = null,
) {
    fun create(books: List<Book>, hasFolder: Boolean, readerPackage: String?, allowLocalBook: Boolean): View {
        val recent = books.filter { it.lastRead > 0 }.sortedByDescending(Book::lastRead)
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(context.label(context.getString(R.string.reading_title), 27f).apply {
            typeface = Typeface.DEFAULT_BOLD
            isAccessibilityHeading = true
            setPadding(0, context.dp(8), 0, context.dp(12))
        })
        val current = recent.firstOrNull()?.takeIf { allowLocalBook }
        if (readerPackage != null) {
            showExternalReader(body, readerPackage, ReadingApps.displayName(context, readerPackage))
        } else if (current == null) {
            val message = when {
                !allowLocalBook -> R.string.resume_no_selected_reader
                hasFolder -> R.string.reading_empty
                else -> R.string.resume_folder_required
            }
            body.addView(context.label(context.getString(message)))
            body.addView(context.action(context.getString(R.string.nav_library), openLibrary))
        } else {
            val feature = LayoutInflater.from(context).inflate(R.layout.reading_feature, body, false)
            feature.findViewById<android.widget.ImageView>(R.id.reading_cover).showCover(current)
            feature.findViewById<android.widget.TextView>(R.id.reading_book_title).text = current.title
            feature.findViewById<android.widget.TextView>(R.id.reading_book_author).apply {
                text = current.info.author
                visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
            }
            feature.findViewById<android.widget.TextView>(R.id.reading_book_progress).text = context.bookProgress(current)
            feature.findViewById<android.widget.Button>(R.id.reading_open).setOnClickListener { read(current) }
            feature.findViewById<android.widget.ImageView>(R.id.reading_cover).setOnClickListener { showBook(current) }
            body.addView(feature)
        }
        val featuredLocalBook = readerPackage == null && current != null
        val history = if (featuredLocalBook) recent.drop(1) else recent
        if (history.isNotEmpty()) {
            val heading = if (featuredLocalBook) R.string.reading_recent else R.string.reading_recent_local
            body.addView(context.label(context.getString(heading), 21f).apply {
                typeface = Typeface.DEFAULT_BOLD
                isAccessibilityHeading = true
                setPadding(0, context.dp(22), 0, context.dp(8))
            })
            val adapter = BookAdapter(context, BookView.LIST)
            adapter.replace(history.take(7))
            for (position in 0 until adapter.count) {
                val row = adapter.getView(position, null, body)
                row.setOnClickListener { showBook(adapter.getItem(position)) }
                body.addView(row)
            }
        }
        return ScrollView(context).apply { addView(body) }
    }

    private fun showExternalReader(body: LinearLayout, packageName: String, readerName: String) {
        val widget = kindleWidget.takeIf { packageName == ReadingApps.KINDLE_PACKAGE }
        val cover = widget?.createView()
        val action = context.getString(R.string.reading_open_app, readerName)
        if (cover != null) {
            body.addView(cover)
            body.addView(context.action(action) { reopenReader(packageName) })
        } else {
            val card = LayoutInflater.from(context).inflate(R.layout.reading_reader_card, body, false)
            card.findViewById<ImageView>(R.id.reading_reader_icon).setImageDrawable(ReadingApps.icon(context, packageName))
            card.findViewById<TextView>(R.id.reading_reader_action).text = action
            card.contentDescription = action
            card.setOnClickListener { reopenReader(packageName) }
            body.addView(card)
        }
    }
}
