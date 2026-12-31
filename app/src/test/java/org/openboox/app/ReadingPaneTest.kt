package org.openboox.app

import android.net.Uri

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.openboox.app.library.Book
import org.openboox.app.library.BookFile
import org.openboox.app.library.BookInfo
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReadingPaneTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val books = listOf(
        book("Früher gelesen", added = 10, lastRead = 20),
        book("Neuester Import", added = 40, lastRead = 0),
        book("Aktuelles Comic", added = 50, lastRead = 30),
        book("Mittlerer Import", added = 25, lastRead = 0),
    )

    @Test
    fun newlyAddedBooksReplaceReadingHistoryWithoutDuplicatingTheCurrentComic() {
        val recent = books.filter { it.lastRead > 0 }.sortedByDescending(Book::lastRead)
        val current = recent.first()
        assertEquals(listOf("Früher gelesen"), StartBookList.RECENT.books(books, recent, current).map(Book::title))
        assertEquals(listOf("Neuester Import", "Mittlerer Import", "Früher gelesen"),
            StartBookList.NEWEST.books(books, recent, current).map(Book::title))
    }

    @Test
    fun newestBooksPreferenceSurvivesReopeningSettings() {
        val settings = DisplaySettings(context)
        assertEquals(StartBookList.RECENT, settings.startBookList)
        settings.startBookList = StartBookList.NEWEST
        assertEquals(StartBookList.NEWEST, DisplaySettings(context).startBookList)
    }

    private fun book(title: String, added: Long, lastRead: Long) =
        Book(BookFile(Uri.parse("content://test/$added"), "$title.cbz", "application/vnd.comicbook+zip", 1, 0),
            BookInfo(title = title), firstSeen = added, lastRead = lastRead)

}
