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
    fun hasCover(name: String?): Boolean = name == null || coverFile(context, name).isFile

    fun saveCatalogCover(uri: Uri, bytes: ByteArray): String? = decodeCover(bytes)?.useBitmap { bitmap ->
        saveCover(coverFile(context, "opds-${coverHash(uri.toString())}.jpg"), bitmap)
    }

    fun read(book: BookFile, cancellation: CancellationSignal): BookInfo {
        return try {
            when (BookFormat.fromMime(book.mime)) {
                BookFormat.PDF, BookFormat.CBR -> {
                    val image = resolver.loadThumbnail(book.uri, Size(320, 460), cancellation)
                    BookInfo(cover = image.useBitmap { saveCover(book, it) })
                }
                BookFormat.EPUB, BookFormat.CBZ -> readArchive(book, cancellation)
                null -> BookInfo()
            }
        } catch (cancelled: OperationCanceledException) {
            throw cancelled
        } catch (_: Exception) {
            BookInfo()
        }
    }

    private fun readArchive(book: BookFile, cancellation: CancellationSignal): BookInfo {
        fun read(zip: ZipFile): BookInfo = if (book.mime == BookFormat.CBZ.mime) {
            readComic(zip, book, cancellation)
        } else {
            readPackage(zip, book, cancellation)
        }

        val descriptor = resolver.openFileDescriptor(book.uri, "r", cancellation) ?: return BookInfo()
        val direct = descriptor.use {
            try {
                ZipFile(File("/proc/self/fd/${it.fd}")).use(::read)
            } catch (_: java.io.IOException) {
                null
            }
        }
        if (direct != null) return direct
        if (book.size !in 1..MAX_TEMPORARY_ARCHIVE) return BookInfo()

        val temporary = File.createTempFile("book-", ".zip", context.cacheDir)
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
                        if (copied > MAX_TEMPORARY_ARCHIVE) return BookInfo()
                        output.write(buffer, 0, size)
                    }
                }
            }
            return ZipFile(temporary).use(::read)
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

    private fun readComic(zip: ZipFile, book: BookFile, cancellation: CancellationSignal): BookInfo {
        val entries = zip.entries().asSequence().filterNot { it.isDirectory }
            .filter { entry -> entry.name.split('/').none { it.startsWith('.') || it == "__MACOSX" } }.toList()
        val pages = entries.filter { it.name.substringAfterLast('.', "").lowercase() in COMIC_IMAGES }
            .sortedBy { entry -> COMIC_PAGE_NUMBER.replace(entry.name.lowercase()) { it.value.padStart(12, '0') } }
        val metadata = entries.firstOrNull { it.name.substringAfterLast('/').equals("ComicInfo.xml", true) }
            ?.let { zip.readEntry(it.name, MAX_XML) }
            ?.let { runCatching { readComicInfo(it) }.getOrNull() }
        cancellation.throwIfCanceled()
        val coverPage = pages.getOrNull(metadata?.coverIndex ?: 0) ?: pages.firstOrNull()
        val cover = coverPage?.let { zip.readEntry(it.name, MAX_IMAGE) }?.let(::decodeCover)
            ?.useBitmap { saveCover(book, it) }
        return (metadata?.info ?: BookInfo()).copy(cover = cover)
    }

    private data class ComicMetadata(val info: BookInfo, val coverIndex: Int?)

    private fun readComicInfo(bytes: ByteArray): ComicMetadata {
        val xml = parser(bytes)
        require(xml.nextTag() == XmlPullParser.START_TAG && xml.name == "ComicInfo")
        var title = ""
        var writer = ""
        var series = ""
        var number: Double? = null
        var coverIndex: Int? = null
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != XmlPullParser.START_TAG) continue
            if (xml.depth == 2) {
                when (xml.name) {
                    "Title" -> title = xml.nextText().trim()
                    "Writer" -> writer = xml.nextText().trim()
                    "Series" -> series = xml.nextText().trim()
                    "Number" -> number = xml.nextText().trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)
                }
            } else if (xml.depth == 3 && xml.name == "Page" &&
                xml.getAttributeValue(null, "Type") == "FrontCover" && coverIndex == null
            ) {
                coverIndex = xml.getAttributeValue(null, "Image")?.toIntOrNull()
            }
        }
        return ComicMetadata(BookInfo(title = title, author = writer, series = series, seriesNumber = number), coverIndex)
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
        val key = "${book.uri}|${book.modified}|${book.size}"
        return saveCover(coverFile(context, "${coverHash(key)}.jpg"), bitmap)
    }

    private fun saveCover(cover: File, bitmap: Bitmap): String? {
        if (cover.isFile && cover.length() > 0) return cover.name
        val directory = cover.parentFile ?: return null
        directory.mkdirs()
        val temporary = File.createTempFile("cover-", ".jpg", directory)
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

    companion object {
        fun coverFile(context: Context, name: String): File {
            val root = if (name.startsWith("opds-")) context.filesDir else context.cacheDir
            return File(File(root, "book-covers"), name)
        }

        private fun coverHash(key: String): String = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .take(16).joinToString("") { "%02x".format(it) }

        private val COMIC_IMAGES = setOf("jpg", "jpeg", "png", "webp", "gif")
        private val COMIC_PAGE_NUMBER = Regex("[0-9]+")
        private const val MAX_XML = 2 * 1024 * 1024
        private const val MAX_IMAGE = 16 * 1024 * 1024
        private const val MAX_TEMPORARY_ARCHIVE = 96L * 1024 * 1024
    }
}
