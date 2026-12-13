package org.openboox.app.resume

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import java.io.File
import java.nio.file.Paths

internal object BookFolder {
    private const val AUTHORITY = "com.android.externalstorage.documents"

    fun isSupported(tree: Uri): Boolean =
        tree.scheme == "content" && tree.authority == AUTHORITY && DocumentsContract.isTreeUri(tree)

    fun name(tree: Uri): String =
        DocumentsContract.getTreeDocumentId(tree).substringAfter(':').substringAfterLast('/')

    fun relativeParent(document: Uri): String? {
        if (!isSupported(document)) return null
        val treeId = DocumentsContract.getTreeDocumentId(document)
        val documentId = try {
            DocumentsContract.getDocumentId(document)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val prefix = if (treeId.endsWith(':')) treeId else "$treeId/"
        if (!documentId.startsWith(prefix)) return null
        return documentId.removePrefix(prefix).substringBeforeLast('/', "")
    }

    fun documentForPath(context: Context, tree: Uri, path: String): Uri? {
        if (!isSupported(tree)) return null
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val volume = treeId.substringBefore(':')
        val root = storageRoot(context, volume) ?: return null
        val folder = root.resolve(treeId.substringAfter(':')).normalize()
        val localPath = Paths.get(path.replaceFirst(Regex("^/sdcard/"), "/storage/emulated/0/"))
            .normalize()

        if (!folder.startsWith(root) || localPath == folder || !localPath.startsWith(folder)) {
            return null
        }
        val documentId = "$volume:${root.relativize(localPath)}"
        return DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
    }

    fun localFile(context: Context, document: Uri): File? {
        if (!isSupported(document) || !DocumentsContract.isDocumentUri(context, document)) return null
        val treeId = DocumentsContract.getTreeDocumentId(document)
        val documentId = DocumentsContract.getDocumentId(document)
        val volume = treeId.substringBefore(':')
        if (documentId.substringBefore(':') != volume) return null

        val tree = DocumentsContract.buildTreeDocumentUri(AUTHORITY, treeId)
        if (context.contentResolver.persistedUriPermissions.none { it.uri == tree && it.isReadPermission }) {
            return null
        }

        val root = storageRoot(context, volume) ?: return null
        val folder = root.resolve(treeId.substringAfter(':')).normalize()
        val path = root.resolve(documentId.substringAfter(':')).normalize()
        return path.takeIf { folder.startsWith(root) && path.startsWith(folder) && path != folder }?.toFile()
    }

    @Suppress("DEPRECATION")
    private fun storageRoot(context: Context, volume: String): java.nio.file.Path? {
        if (volume == "primary") return Environment.getExternalStorageDirectory().toPath()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val storage = context.getSystemService(StorageManager::class.java)
        return storage.storageVolumes.firstOrNull { it.uuid.equals(volume, ignoreCase = true) }
            ?.directory?.toPath()
    }
}
