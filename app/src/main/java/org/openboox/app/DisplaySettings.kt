package org.openboox.app

import android.content.Context
import org.openboox.app.library.Book

internal enum class StartBookList(val label: Int) {
    RECENT(R.string.reading_list_recent),
    NEWEST(R.string.reading_list_newest);

    fun books(books: List<Book>, recent: List<Book>, featured: Book?): List<Book> {
        val ordered = when (this) {
            RECENT -> recent
            NEWEST -> books.sortedWith(
                compareByDescending(Book::added).thenByDescending(Book::firstSeen).thenBy(Book::title),
            )
        }
        return ordered.asSequence().filterNot { it.file.uri == featured?.file?.uri }.take(7).toList()
    }
}

internal enum class AppTheme(val label: Int, val style: Int) {
    SAGE(R.string.theme_sage, R.style.Theme_OpenBoox),
    PAPER(R.string.theme_paper, R.style.Theme_OpenBoox_Paper),
    CONTRAST(R.string.theme_contrast, R.style.Theme_OpenBoox_Contrast),
    WARM(R.string.theme_warm, R.style.Theme_OpenBoox_Warm),
    MONOCHROME(R.string.theme_monochrome, R.style.Theme_OpenBoox_Monochrome),
}

internal enum class AppFont(val label: Int, val overlay: Int? = null) {
    SYSTEM(R.string.app_font_system),
    ATKINSON(R.string.app_font_atkinson, R.style.OpenBooxFont_Atkinson),
    ATKINSON_MEDIUM(R.string.app_font_atkinson_medium, R.style.OpenBooxFont_AtkinsonMedium),
    ATKINSON_BOLD(R.string.app_font_atkinson_bold, R.style.OpenBooxFont_AtkinsonBold),
    SOURCE_SANS(R.string.app_font_source_sans, R.style.OpenBooxFont_SourceSans),
}

internal class DisplaySettings(context: Context) {
    private val storage = context.getSharedPreferences("display_settings", Context.MODE_PRIVATE)

    var theme: AppTheme
        get() = AppTheme.entries[storage.getInt("theme", 0).coerceIn(0, AppTheme.entries.lastIndex)]
        set(value) { storage.edit().putInt("theme", value.ordinal).apply() }

    var font: AppFont
        get() {
            val name = storage.getString("app_font", null)
            return AppFont.entries.firstOrNull { it.name == name } ?: AppFont.SYSTEM
        }
        set(value) { storage.edit().putString("app_font", value.name).apply() }

    var libraryOnStart: Boolean
        get() = storage.getBoolean("library_on_start", false)
        set(value) { storage.edit().putBoolean("library_on_start", value).apply() }

    var startBookList: StartBookList
        get() = StartBookList.entries.firstOrNull { it.name == storage.getString("start_book_list", null) }
            ?: StartBookList.RECENT
        set(value) { storage.edit().putString("start_book_list", value.name).apply() }

    var resumeDelay: Int
        get() = storage.getInt("resume_delay", 3).takeIf { it in DELAYS } ?: 3
        set(value) { storage.edit().putInt("resume_delay", value).apply() }

    companion object {
        val DELAYS = listOf(3, 5, 10, 15)
    }
}
