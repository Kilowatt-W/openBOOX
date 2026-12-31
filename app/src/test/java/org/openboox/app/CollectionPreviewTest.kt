package org.openboox.app

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.openboox.app.library.Book
import org.openboox.app.library.BookCollection
import org.openboox.app.library.BookFile
import org.openboox.app.library.BookInfo
import org.openboox.app.library.ReadingState
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class CollectionPreviewTest {
    @Test
    fun unfinishedPreviewUsesOnlyRemainingBooksAndTheirFirstAvailableCover() {
        val finished = book("one", "Ada", "blue", ReadingState.FINISHED)
        val withoutCover = book("two", "Bea", null, ReadingState.READING)
        val remaining = book("three", "bea", "red", ReadingState.NEW)
        val collection = BookCollection("Trilogy", listOf(finished, withoutCover, remaining))

        assertEquals(finished, collection.coverBook)
        assertEquals(listOf("Ada", "Bea"), collection.authors)

        val filtered = requireNotNull(collection.unfinishedOnly())
        assertEquals(listOf(withoutCover, remaining), filtered.books)
        assertEquals(remaining, filtered.coverBook)
        assertEquals(listOf("Bea"), filtered.authors)
    }

    @Test
    fun finishedOnlyGroupDisappearsAndMissingCoverStaysEmpty() {
        val complete = book("one", "Ada", null, ReadingState.FINISHED)
        val collection = BookCollection("Single", listOf(complete))
        assertNull(collection.coverBook)
        assertNull(collection.unfinishedOnly())
    }

    private fun book(name: String, author: String, cover: String?, state: ReadingState): Book =
        Book(
            BookFile(Uri.parse("content://test/$name"), "$name.epub", "application/epub+zip", 1, 0),
            BookInfo(author = author, cover = cover), firstSeen = 1, manualState = state,
        )
}
