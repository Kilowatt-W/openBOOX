package org.openboox.app.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.Size
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.zip.ZipFile

internal class BookMetadata(private val context: Context) {
    private val resolver = context.contentResolver
    private val covers = File(context.cacheDir, "book-covers")

    fun hasCachedCover(name: String?): Boolean = name == null || File(covers, name).isFile

    fun read(book: BookFile, cancellation: CancellationSignal): BookInfo {
        return try {
            if (book.mime == "application/pdf") {
                val image = resolver.loadThumbnail(book.uri, Size(320, 460), cancellation)
                BookInfo(cover = image.useBitmap { saveCover(book, it) })
            } else {
                readEpub(book, cancellation)
            }
        } catch (cancelled: OperationCanceledException) {
            throw cancelled
        } catch (_: Exception) {
            BookInfo()
        }
    }

    private fun readEpub(book: BookFile, cancellation: CancellationSignal): BookInfo {
        val descriptor = resolver.openFileDescriptor(book.uri, "r", cancellation) ?: return BookInfo()
        val direct = descriptor.use {
            try {
                ZipFile(File("/proc/self/fd/${it.fd}")).use { zip -> readPackage(zip, book, cancellation) }
            } catch (_: java.io.IOException) {
                null
            }
        }
        if (direct != null) return direct
        if (book.size !in 1..MAX_TEMPORARY_EPUB) return BookInfo()

        val temporary = File.createTempFile("epub-", ".zip", context.cacheDir)
        try {
            val stream = resolver.openInputStream(book.uri) ?: return BookInfo()
            stream.use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var copied = 0L
                    while (true) {
                        cancellation.throwIfCanceled()
                        val size = input.read(buffer)
                        if (size == -1) break
                        copied += size
                        if (copied > MAX_TEMPORARY_EPUB) return BookInfo()
                        output.write(buffer, 0, size)
                    }
                }
            }
            return ZipFile(temporary).use { readPackage(it, book, cancellation) }
        } finally {
            temporary.delete()
        }
    }

    private fun readPackage(zip: ZipFile, book: BookFile, cancellation: CancellationSignal): BookInfo {
        val container = zip.readEntry("META-INF/container.xml", MAX_XML) ?: return BookInfo()
        val root = parser(container)
        var packagePath: String? = null
        while (root.eventType != XmlPullParser.END_DOCUMENT) {
            if (root.eventType == XmlPullParser.START_TAG && root.name == "rootfile") {
                packagePath = root.getAttributeValue(null, "full-path")
                break
            }
            root.next()
        }
        val path = packagePath ?: return BookInfo()
        val packageXml = zip.readEntry(path, MAX_XML) ?: return BookInfo()
        val metadata = PackageMetadata.parse(parser(packageXml))
        cancellation.throwIfCanceled()

        val coverPath = metadata.coverPath?.let { href ->
            val relative = Uri.decode(href.substringBefore('#'))
            val directory = path.substringBeforeLast('/', "")
            Paths.get(directory).resolve(relative).normalize().toString()
        }
        val cover = coverPath?.let { zip.readEntry(it, MAX_IMAGE) }?.let(::decodeCover)
            ?.useBitmap { saveCover(book, it) }
        return metadata.info.copy(cover = cover)
    }

    private fun ZipFile.readEntry(path: String, limit: Int): ByteArray? {
        val entry = getEntry(path) ?: return null
        if (entry.isDirectory || entry.size > limit) return null
        return getInputStream(entry).use { boundedBytes(it, limit) }
    }

    private fun boundedBytes(stream: InputStream, limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val size = stream.read(buffer)
            if (size == -1) return output.toByteArray()
            if (output.size() + size > limit) return null
            output.write(buffer, 0, size)
        }
    }

    private fun parser(content: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        setInput(ByteArrayInputStream(content), null)
    }

    private fun decodeCover(bytes: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        options.inJustDecodeBounds = false
        options.inPreferredConfig = Bitmap.Config.RGB_565
        options.inSampleSize = 1
        while (options.outWidth / options.inSampleSize > 480 || options.outHeight / options.inSampleSize > 680) {
            options.inSampleSize *= 2
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun saveCover(book: BookFile, bitmap: Bitmap): String? {
        covers.mkdirs()
        val key = "${book.uri}|${book.modified}|${book.size}"
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .take(16).joinToString("") { "%02x".format(it) }
        val cover = File(covers, "$hash.jpg")
        if (cover.isFile && cover.length() > 0) return cover.name
        val temporary = File.createTempFile("cover-", ".jpg", covers)
        return try {
            val saved = temporary.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            if (saved && temporary.renameTo(cover)) cover.name else null
        } finally {
            temporary.delete()
        }
    }

    private inline fun <T> Bitmap.useBitmap(block: (Bitmap) -> T): T =
        try { block(this) } finally { recycle() }

    private data class PackageMetadata(val info: BookInfo, val coverPath: String?) {
        companion object {
            fun parse(xml: XmlPullParser): PackageMetadata {
                var title = ""
                var series = ""
                var seriesNumber: Double? = null
                var identifier = ""
                var coverId = ""
                var coverPath: String? = null
                var fallbackCover: String? = null
                val creators = linkedSetOf<String>()
                val manifest = mutableMapOf<String, String>()
                while (xml.eventType != XmlPullParser.END_DOCUMENT) {
                    if (xml.eventType == XmlPullParser.START_TAG) {
                        when (xml.name) {
                            "title" -> if (title.isBlank()) title = xml.nextText().trim()
                            "creator" -> creators.add(xml.nextText().trim())
                            "identifier" -> if (identifier.isBlank()) identifier = xml.nextText().trim()
                            "meta" -> {
                                val name = xml.getAttributeValue(null, "name")
                                val value = xml.getAttributeValue(null, "content").orEmpty()
                                when (name) {
                                    "calibre:series" -> series = value
                                    "calibre:series_index" -> seriesNumber = value.toDoubleOrNull()
                                    "cover" -> coverId = value
                                }
                                when (xml.getAttributeValue(null, "property")) {
                                    "belongs-to-collection" -> if (series.isBlank()) series = xml.nextText().trim()
                                    "group-position" -> if (seriesNumber == null) seriesNumber = xml.nextText().trim().toDoubleOrNull()
                                }
                            }
                            "item" -> {
                                val id = xml.getAttributeValue(null, "id").orEmpty()
                                val href = xml.getAttributeValue(null, "href").orEmpty()
                                val mime = xml.getAttributeValue(null, "media-type").orEmpty()
                                val properties = xml.getAttributeValue(null, "properties").orEmpty()
                                if (mime.startsWith("image/") && href.isNotBlank()) {
                                    manifest[id] = href
                                    if ("cover-image" in properties.split(Regex("\\s+"))) coverPath = href
                                    if (fallbackCover == null && href.substringAfterLast('/').contains("cover", true)) {
                                        fallbackCover = href
                                    }
                                }
                            }
                        }
                    }
                    xml.next()
                }

                return PackageMetadata(
                    BookInfo(title, creators.filter(String::isNotBlank).joinToString(", "), series, seriesNumber, identifier),
                    coverPath ?: manifest[coverId] ?: fallbackCover,
                )
            }
        }
    }

    private companion object {
        const val MAX_XML = 2 * 1024 * 1024
        const val MAX_IMAGE = 16 * 1024 * 1024
        const val MAX_TEMPORARY_EPUB = 96L * 1024 * 1024
    }
}
