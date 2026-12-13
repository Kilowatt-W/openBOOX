package org.openboox.app.boox

import android.content.ContentResolver
import android.net.Uri
import android.os.CancellationSignal

internal object BooxLibrary {
    const val AUTHORITY = "com.onyx.content.database.ContentProvider"
    val METADATA: Uri = Uri.parse("content://$AUTHORITY/Metadata")

    fun recentReadPaths(resolver: ContentResolver, cancellation: CancellationSignal): List<String> {
        val columns = arrayOf("nativeAbsolutePath", "lastAccess")
        val cursor = resolver.query(METADATA, columns, null, null, null, cancellation)
            ?: error("BOOX metadata query returned no cursor")
        val readings = cursor.use {
            val pathColumn = it.getColumnIndexOrThrow(columns[0])
            val accessColumn = it.getColumnIndexOrThrow(columns[1])
            buildList {
                while (it.moveToNext()) {
                    cancellation.throwIfCanceled()
                    val path = it.getString(pathColumn) ?: continue
                    val access = it.getString(accessColumn)?.toLongOrNull() ?: continue
                    if (path.startsWith('/') && access > 0) add(Reading(path, access))
                }
            }
        }
        return readings.sortedWith(compareByDescending(Reading::access).thenBy(Reading::path))
            .map(Reading::path)
            .distinct()
    }


    data class Details(
        val path: String, val title: String, val author: String, val series: String, val isbn: String,
        val added: Long, val lastRead: Long, val progress: Float?,
    )

    fun bookDetails(resolver: ContentResolver, cancellation: CancellationSignal): List<Details> {
        val columns = arrayOf(
            "nativeAbsolutePath", "title", "authors", "series", "ISBN",
            "createdAt", "lastAccess", "progress",
        )
        return try {
            resolver.query(METADATA, columns, null, null, null, cancellation)?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        cancellation.throwIfCanceled()
                        val path = cursor.getString(0)?.takeIf { it.startsWith('/') } ?: continue
                        add(Details(
                            path, cursor.getString(1).orEmpty(), authors(cursor.getString(2).orEmpty()),
                            cursor.getString(3).orEmpty(), cursor.getString(4).orEmpty(),
                            cursor.getString(5)?.toLongOrNull() ?: 0,
                            cursor.getString(6)?.toLongOrNull() ?: 0,
                            progress(cursor.getString(7)),
                        ))
                    }
                }
            }.orEmpty().sortedBy { it.lastRead }
        } catch (cancelled: android.os.OperationCanceledException) {
            throw cancelled
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    private fun authors(raw: String): String {
        if (!raw.startsWith('[')) return raw
        return try {
            val names = org.json.JSONArray(raw)
            (0 until names.length()).mapNotNull { index -> names.opt(index) as? String }.joinToString(", ")
        } catch (_: org.json.JSONException) {
            raw
        }
    }

    private fun progress(raw: String?): Float? {
        val value = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val fraction = if ('/' in value) {
            val numerator = value.substringBefore('/').toFloatOrNull() ?: return null
            val denominator = value.substringAfter('/').toFloatOrNull()?.takeIf { it > 0 } ?: return null
            numerator / denominator
        } else if (value.endsWith('%')) {
            (value.dropLast(1).toFloatOrNull() ?: return null) / 100f
        } else {
            value.toFloatOrNull() ?: return null
        }
        return fraction.takeIf { it.isFinite() && it in 0f..1f }
    }

    private data class Reading(val path: String, val access: Long)
}
