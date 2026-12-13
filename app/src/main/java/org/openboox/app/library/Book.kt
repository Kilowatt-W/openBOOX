package org.openboox.app.library

import android.net.Uri

internal enum class ReadingState {
    AUTOMATIC, NEW, READING, FINISHED,
}

internal data class BookFile(
    val uri: Uri,
    val name: String,
    val mime: String,
    val size: Long,
    val modified: Long,
)

internal data class BookInfo(
    val title: String = "",
    val author: String = "",
    val series: String = "",
    val seriesNumber: Double? = null,
    val identifier: String = "",
    val cover: String? = null,
)

internal data class SeriesPosition(val name: String, val number: Double?)
internal data class SeriesOverride(val name: String, val number: Double?)

internal data class Book(
    val file: BookFile,
    val info: BookInfo,
    val firstSeen: Long,
    val added: Long = firstSeen,
    val lastRead: Long = 0,
    val progress: Float? = null,
    val manualState: ReadingState = ReadingState.AUTOMATIC,
    val favorite: Boolean = false,
    val collections: Set<Long> = emptySet(),
    val seriesOverride: SeriesOverride? = null,
    val series: SeriesPosition? = null,
) {
    val title: String get() = info.title.ifBlank { file.name.substringBeforeLast('.') }
    val unfinished: Boolean get() = state != ReadingState.FINISHED
    val state: ReadingState
        get() = when {
            manualState != ReadingState.AUTOMATIC -> manualState
            progress == 1f -> ReadingState.FINISHED
            lastRead > 0 || (progress ?: 0f) > 0f -> ReadingState.READING
            else -> ReadingState.NEW
        }
}

internal data class ReadingList(val id: Long, val name: String)
internal data class LibrarySnapshot(val books: List<Book>, val lists: List<ReadingList>)
