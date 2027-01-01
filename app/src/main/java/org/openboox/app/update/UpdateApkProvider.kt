
package org.openboox.app.update

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.FileNotFoundException

/** Shares one previously verified APK with Android's installer. */
class UpdateApkProvider : ContentProvider() {
    override fun onCreate() = true

    override fun getType(uri: Uri): String? =
        if (uri == updateUri(requireNotNull(context))) APK_MIME else null

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = requireNotNull(context)
        if (uri != updateUri(ctx) || mode != "r") throw FileNotFoundException()
        return ParcelFileDescriptor.open(GitHubUpdates.verifiedApk(ctx), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?,
    ): Cursor? {
        val ctx = requireNotNull(context)
        val file = GitHubUpdates.verifiedApk(ctx)
        if (uri != updateUri(ctx) || !file.isFile) return null
        val columns = projection?.toList() ?: listOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns.toTypedArray(), 1).apply {
            addRow(columns.map {
                when (it) {
                    OpenableColumns.DISPLAY_NAME -> "openBOOX.apk"
                    OpenableColumns.SIZE -> file.length()
                    else -> null
                }
            })
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    internal companion object {
        const val APK_MIME = "application/vnd.android.package-archive"

        fun updateUri(context: Context): Uri =
            Uri.Builder().scheme("content").authority(context.packageName + ".updates")
                .appendPath("openBOOX.apk").build()
    }
}
