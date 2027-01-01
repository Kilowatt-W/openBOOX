package org.openboox.app

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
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
    fun create(
        books: List<Book>,
        hasFolder: Boolean,
        readerPackage: String?,
        allowLocalBook: Boolean,
        startBookList: StartBookList,
        koReaderBook: Book? = null,
        koReaderProgress: Float? = null,
    ): View {
        val recent = books.filter { it.lastRead > 0 }.sortedByDescending(Book::lastRead)
        val local = recent.firstOrNull()?.takeIf { allowLocalBook && readerPackage == null }
        val koReader = koReaderBook.takeIf { ReadingApps.isKoReader(readerPackage) }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, context.dp(10), 0, context.dp(12))
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(context.dp(16), context.dp(13), context.dp(16), context.dp(14))
            setBackgroundResource(R.drawable.resume_card_background)
            if (koReader == null && local == null) {
                addView(context.label(context.getString(R.string.reading_title), 26f).apply {
                    setTypeface(typeface, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    isAccessibilityHeading = true
                    setPadding(0, 0, 0, context.dp(12))
                })
            }
        }
        val cardParams = LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = context.dp(3)
            marginEnd = context.dp(3)
        }
        body.addView(card, cardParams)
        when {
            readerPackage != null && koReader != null -> showBookCard(card, koReader, readerPackage, koReaderProgress)
            readerPackage != null -> showExternalReader(card, readerPackage)
            local != null -> showBookCard(card, local)
            else -> showEmptyCard(card, hasFolder, allowLocalBook)
        }

        val shelf = startBookList.books(books, recent, koReader ?: local)
        if (shelf.isNotEmpty()) {
            val heading = when {
                startBookList == StartBookList.NEWEST -> R.string.reading_list_newest
                local != null -> R.string.reading_recent
                else -> R.string.reading_recent_local
            }
            body.addView(context.label(context.getString(heading), 21f).apply {
                setTypeface(typeface, Typeface.BOLD)
                isAccessibilityHeading = true
                setPadding(0, context.dp(20), 0, context.dp(5))
            })
            val adapter = BookAdapter(context, BookView.LIST)
            adapter.replace(shelf)
            for (position in 0 until adapter.count) {
                val row = adapter.getView(position, null, body)
                row.setOnClickListener { showBook(adapter.getItem(position)) }
                body.addView(row)
            }
        }
        return ScrollView(context).apply { addView(body) }
    }

    private fun showBookCard(
        card: LinearLayout,
        book: Book,
        readerPackage: String? = null,
        readerProgress: Float? = null,
    ) {
        val feature = LayoutInflater.from(context).inflate(R.layout.reading_feature, card, false)
        feature.findViewById<ImageView>(R.id.reading_cover).apply {
            showCover(book)
            setOnClickListener { showBook(book) }
        }
        feature.findViewById<TextView>(R.id.reading_book_title).text = book.title
        feature.findViewById<TextView>(R.id.reading_book_author).apply {
            text = book.info.author
            visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        }
        feature.findViewById<TextView>(R.id.reading_book_progress).apply {
            when {
                readerPackage == null -> text = context.bookProgress(book)
                readerProgress != null -> text = context.bookProgress(readerProgress)
                else -> visibility = View.GONE
            }
        }
        feature.findViewById<Button>(R.id.reading_open).apply {
            if (readerPackage == null) {
                setOnClickListener { read(book) }
            } else {
                text = context.getString(R.string.reading_open_app, ReadingApps.displayName(context, readerPackage))
                setOnClickListener { reopenReader(readerPackage) }
            }
        }
        card.addView(feature)
    }

    private fun showEmptyCard(card: LinearLayout, hasFolder: Boolean, allowLocalBook: Boolean) {
        val message = when {
            !allowLocalBook -> R.string.resume_no_selected_reader
            hasFolder -> R.string.reading_empty
            else -> R.string.resume_folder_required
        }
        card.addView(context.label(context.getString(message)).apply { gravity = Gravity.CENTER })
        card.addView(context.action(context.getString(R.string.nav_library), openLibrary))
    }

    private fun showExternalReader(card: LinearLayout, packageName: String) {
        val view = LayoutInflater.from(context).inflate(R.layout.reading_reader_card, card, false) as LinearLayout
        val widget = kindleWidget.takeIf { packageName == ReadingApps.KINDLE_PACKAGE }?.createView()
        val icon = view.findViewById<ImageView>(R.id.reading_reader_icon)
        if (widget == null) {
            icon.setImageDrawable(ReadingApps.icon(context, packageName))
            icon.applyThemeImageColors()
        } else {
            icon.visibility = View.GONE
            widget.applyThemeWidgetColors()
            view.addView(widget, 0)
        }
        view.findViewById<Button>(R.id.reading_reader_action).apply {
            text = context.getString(R.string.reading_open_app, ReadingApps.displayName(context, packageName))
            setOnClickListener { reopenReader(packageName) }
        }
        card.addView(view)
    }
}
