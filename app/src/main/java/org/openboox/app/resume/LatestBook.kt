package org.openboox.app.resume

import android.content.Context
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.DocumentsContract.Document
import org.openboox.app.R
import org.openboox.app.boox.BooxLibrary
import org.openboox.app.boox.NeoReader

internal object LatestBook {
    sealed interface Result {
        data class Found(val uri: Uri, val mimeType: String) : Result
        data class Unavailable(val message: Int) : Result
    }

    fun find(context: Context, tree: Uri, cancellation: CancellationSignal): Result {
        val paths = try {
            BooxLibrary.recentReadPaths(context.contentResolver, cancellation)
        } catch (cancelled: OperationCanceledException) {
            throw cancelled
        } catch (_: RuntimeException) {
            return Result.Unavailable(R.string.resume_metadata_error)
        }

        for (path in paths) {
            cancellation.throwIfCanceled()
            val document = BookFolder.documentForPath(context, tree, path) ?: continue
            try {
                openableBook(context, document, cancellation)?.let { return it }
            } catch (_: SecurityException) {
                return Result.Unavailable(R.string.resume_folder_required)
            }
        }

        return Result.Unavailable(R.string.resume_no_book)
    }

    private fun openableBook(context: Context, uri: Uri, cancellation: CancellationSignal): Result.Found? {
        val resolver = context.contentResolver
        return try {
            val exists = resolver.query(uri, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null, cancellation)
                ?.use { it.moveToFirst() } == true
            if (!exists) return null
            val mimeType = NeoReader.documentMimeType(resolver, uri) ?: return null
            Result.Found(uri, mimeType)
        } catch (failed: OperationCanceledException) {
            throw failed
        } catch (denied: SecurityException) {
            throw denied
        } catch (_: RuntimeException) {
            // BOOX keeps some metadata rows after the local document has been deleted.
            null
        }
    }
}
