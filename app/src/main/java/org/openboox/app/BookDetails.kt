package org.openboox.app

import android.app.AlertDialog
import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import org.openboox.app.library.Book
import org.openboox.app.library.ReadingList
import org.openboox.app.library.ReadingState
import org.openboox.app.library.SeriesOverride
import java.text.DateFormat

internal class BookDetails(
    private val context: Context,
    private val lists: List<ReadingList>,
    private val read: (Book) -> Unit,
    private val readWith: (Book) -> Unit,
    private val favorite: (Book, Boolean) -> Unit,
    private val state: (Book, ReadingState) -> Unit,
    private val membership: (Book, Set<Long>) -> Unit,
    private val next: (Book) -> Book?,
    private val openDetails: (Book) -> Unit,
    private val saveSeries: (Book, SeriesOverride?) -> Unit,
    private val exportAnnotations: (Book) -> Unit,
) {
    fun show(book: Book) {
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(20), context.dp(6), context.dp(20), context.dp(16))
        }
        body.addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            showCover(book)
        }, ViewGroup.LayoutParams(-1, context.dp(130)))
        if (book.info.author.isNotBlank()) {
            body.addView(context.label(context.getString(R.string.book_author, book.info.author)))
        }
        book.series?.let { series ->
            val label = series.number?.let {
                context.getString(R.string.book_series_number, series.name, it.toString().removeSuffix(".0"))
            } ?: series.name
            body.addView(context.label(context.getString(R.string.book_series, label)))
        }
        lateinit var dialog: AlertDialog
        body.addView(context.action(context.getString(R.string.book_edit_series)) {
            editSeries(book) { value ->
                dialog.dismiss()
                saveSeries(book, value)
            }
        })
        var nextBook = next(book)
        val nextButton = context.action("") {
            nextBook?.let {
                dialog.dismiss()
                openDetails(it)
            }
        }
        fun updateNext() {
            nextButton.visibility = if (nextBook == null) View.GONE else View.VISIBLE
            nextButton.text = context.getString(R.string.book_next_volume, nextBook?.title.orEmpty())
        }
        updateNext()
        body.addView(nextButton)
        body.addView(context.label(context.getString(R.string.book_status, context.bookProgress(book))))
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM)
        if (book.lastRead > 0) body.addView(context.label(context.getString(R.string.book_last_read, date.format(book.lastRead))))
        var selectedState = book.manualState
        val readingStates = ReadingState.entries.map { context.stateName(it) }
        body.addView(context.options(readingStates, selectedState.ordinal) {
            val value = ReadingState.entries[it]
            nextBook = next(book.copy(manualState = value))
            updateNext()
            if (value != selectedState) {
                selectedState = value
                state(book, value)
            }
        }.apply { contentDescription = context.getString(R.string.book_reading_state) })

        body.addView(context.action(context.getString(R.string.book_open_with)) { readWith(book) })
        body.addView(context.action(context.getString(R.string.annotation_export)) { exportAnnotations(book) })

        var isFavorite = book.favorite
        val favoriteButton = context.action(favoriteLabel(isFavorite)) {}
        favoriteButton.setOnClickListener {
            isFavorite = !isFavorite
            favoriteButton.text = favoriteLabel(isFavorite)
            favorite(book, isFavorite)
        }
        body.addView(favoriteButton)
        if (lists.isNotEmpty()) {
            body.addView(context.action(context.getString(R.string.collection_membership)) { pickLists(book) })
        }

        dialog = AlertDialog.Builder(context)
            .setTitle(book.title)
            .setView(ScrollView(context).apply { addView(body) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.book_open) { _, _ -> read(book) }
            .show()
    }

    private fun editSeries(book: Book, save: (SeriesOverride?) -> Unit) {
        val fields = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(20), 0, context.dp(20), 0)
        }
        val name = EditText(context).apply {
            hint = context.getString(R.string.book_series_name)
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(120))
            setText(book.series?.name)
        }
        val number = EditText(context).apply {
            hint = context.getString(R.string.book_series_volume)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            filters = arrayOf(InputFilter.LengthFilter(12))
            setText(book.series?.number?.toString()?.removeSuffix(".0"))
        }
        fields.addView(name)
        fields.addView(number)
        val editor = AlertDialog.Builder(context)
            .setTitle(R.string.book_edit_series)
            .setView(fields)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.state_automatic) { _, _ -> save(null) }
            .setPositiveButton(R.string.save, null)
            .create()
        editor.setOnShowListener {
            editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val seriesName = name.text.toString().trim()
                val raw = number.text.toString().trim()
                val volume = raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
                if (seriesName.isNotEmpty() && raw.isNotEmpty() && volume == null) {
                    number.error = context.getString(R.string.book_series_bad_number)
                } else {
                    editor.dismiss()
                    save(SeriesOverride(seriesName, volume.takeIf { seriesName.isNotEmpty() }))
                }
            }
        }
        editor.show()
    }

    private fun favoriteLabel(selected: Boolean): String =
        context.getString(if (selected) R.string.book_remove_favorite else R.string.book_add_favorite)

    private fun pickLists(book: Book) {
        val selected = BooleanArray(lists.size) { lists[it].id in book.collections }
        AlertDialog.Builder(context)
            .setTitle(R.string.collection_membership)
            .setMultiChoiceItems(lists.map(ReadingList::name).toTypedArray(), selected) { _, index, checked ->
                selected[index] = checked
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                membership(book, lists.filterIndexed { index, _ -> selected[index] }.map(ReadingList::id).toSet())
            }
            .show()
    }
}
