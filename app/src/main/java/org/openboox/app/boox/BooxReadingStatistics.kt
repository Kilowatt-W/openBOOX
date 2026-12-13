package org.openboox.app.boox

import android.content.ContentResolver
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import org.openboox.app.statistics.ReadingEvent

internal object BooxReadingStatistics {
    private val endpoint = Uri.parse("content://com.onyx.kreader.statistics.provider/OnyxStatisticsModel")
    private val fields = arrayOf("type", "eventTime", "durationTime", "currPage", "lastPage", "docId",
        "path", "md5", "hideRecord", "action")

    fun read(resolver: ContentResolver, start: Long, end: Long, cancel: CancellationSignal): List<ReadingEvent>? {
        return try {
            resolver.query(endpoint, fields, "type IN (1, 2, 6) AND eventTime >= ? AND eventTime < ?",
                arrayOf(start.toString(), end.toString()), null, cancel)?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        cancel.throwIfCanceled()
                        if (cursor.getInt(8) != 0 || cursor.getString(9).equals("delete", ignoreCase = true)) continue
                        val timestamp = cursor.getLong(1)
                        if (timestamp <= 0 || timestamp !in start until end) continue
                        val book = bookKey(cursor.getString(6)) ?: cursor.getString(5)?.takeIf(String::isNotBlank)
                            ?: cursor.getString(7)?.takeIf(String::isNotBlank) ?: continue
                        val type = when (cursor.getInt(0)) {
                            1 -> ReadingEvent.Kind.PAGE
                            2 -> ReadingEvent.Kind.ANNOTATION
                            6 -> ReadingEvent.Kind.FINISHED
                            else -> continue
                        }
                        val page = cursor.getInt(3)
                        val total = cursor.getInt(4)
                        val currentPage = page.takeIf { !cursor.isNull(3) && total > 0 && it in 0..total }
                        add(ReadingEvent(book, timestamp, type, cursor.getLong(2), currentPage, total))
                    }
                }
            }
        } catch (cancelled: OperationCanceledException) {
            throw cancelled
        } catch (_: RuntimeException) {
            null
        }
    }

    fun bookKey(path: String?): String? =
        path?.takeIf { it.startsWith('/') }?.let {
            if (it.startsWith("/sdcard/")) "/storage/emulated/0/" + it.removePrefix("/sdcard/") else it
        }
}
