package org.openboox.app.transfer

import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.openboox.app.library.BookIndex
import org.openboox.app.library.BookMetadata
import org.openboox.app.library.LibraryImports
import org.openboox.app.library.LibraryStore
import org.openboox.app.library.MihonComic
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URI
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpdsImportTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val folder = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "root")

    @Test
    fun downloadsAllFormatsAndIndexesCatalogCoversAndSeriesOffline() {
        registerBooksFolder()
        val epub = epub()
        val pdf = pdf()
        val cbz = cbz()
        val cbr = rar5Fixture()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.respond("/api/v1/opds", ATOM, feed("""
            <link rel="search" href="/api/v1/opds/search.opds" type="application/opensearchdescription+xml"/>
            <link rel="search" href="/api/v1/opds/catalog?q={searchTerms}" type="application/atom+xml"/>
            <entry><title>All Books</title><link rel="subsection" href="/api/v1/opds/catalog"
                type="application/atom+xml;profile=opds-catalog;kind=acquisition"/></entry>
        """).toByteArray())
        server.respond("/api/v1/opds/catalog", ATOM, feed("""
            ${entry(1, "Orbit EPUB", "1.5", "application/epub+zip")}
            ${entry(2, "Orbit PDF", "2", "application/pdf")}
            ${entry(3, "Orbit CBZ", "3", "application/vnd.comicbook+zip")}
            ${entry(4, "Orbit CBR", "4", "application/vnd.comicbook-rar")}
        """).toByteArray())
        server.respond("/api/v1/opds/1/download", "application/epub+zip", epub)
        server.respond("/api/v1/opds/2/download", "application/pdf", pdf)
        server.respond("/api/v1/opds/3/download", "application/vnd.comicbook+zip", cbz)
        server.respond("/api/v1/opds/4/download", "application/vnd.comicbook-rar", cbr)
        server.respond("/api/v1/opds/1/thumbnail", "image/png", cover(Color.RED))
        server.respond("/api/v1/opds/2/thumbnail", "image/png", cover(Color.BLUE))
        server.respond("/api/v1/opds/3/thumbnail", "image/png", cover(Color.RED))
        server.respond("/api/v1/opds/4/thumbnail", "image/png", cover(Color.BLUE))
        server.start()
        try {
            val root = URI("http://127.0.0.1:${server.address.port}/api/v1/opds")
            val client = OpdsCatalog(root, "", "")
            val home = client.page(root)
            assertEquals(root.resolve("/api/v1/opds/catalog?q=Orbit%20EPUB"), client.search(home, "Orbit EPUB"))
            val listing = client.page(client.follow(home, checkNotNull(home.entries.single().navigate)))
            val importer = OpdsBookImport(context, LibraryImports(context.contentResolver), folder, "BookOrbit")
            for (book in listing.entries) {
                val format = book.sources.single()
                assertEquals(OpdsBookImport.Result.SAVED, importer.save(client, listing, book, format))
                assertEquals(OpdsBookImport.Result.EXISTS, importer.save(client, listing, book, format))
            }
            assertEquals(4, listing.entries.size)
        } finally {
            server.stop(0)
        }

        val books = LibraryStore(context).use { BookIndex(context, it).refresh(folder, CancellationSignal()).books }
        assertEquals(4, books.size)
        for ((extension, data, color, position) in listOf(
            Expected("epub", epub, Color.RED, 1.5),
            Expected("pdf", pdf, Color.BLUE, 2.0),
            Expected("cbz", cbz, Color.RED, 3.0), Expected("cbr", cbr, Color.BLUE, 4.0),
        )) {
            val book = books.single { it.file.name.endsWith(".$extension") }
            assertEquals(
                "root/BookOrbit/Orbit Author/Orbit ${extension.uppercase()}.$extension",
                DocumentsContract.getDocumentId(book.file.uri),
            )
            assertArrayEquals(data, context.contentResolver.openInputStream(book.file.uri)?.use { it.readBytes() })
            assertEquals("Orbit Series", book.series?.name)
            assertEquals(position, checkNotNull(book.series?.number), 0.0001)
            val image = BookMetadata.coverFile(context, checkNotNull(book.info.cover))
            assertEquals(context.filesDir, image.parentFile?.parentFile)
            val decoded = checkNotNull(BitmapFactory.decodeFile(image.absolutePath))
            val pixel = decoded.getPixel(decoded.width / 2, decoded.height / 2)
            if (color == Color.RED) assertTrue(Color.red(pixel) > 200 && Color.blue(pixel) < 40)
            else assertTrue(Color.blue(pixel) > 200 && Color.red(pixel) < 40)
            decoded.recycle()
        }
        LibraryStore(context).use { store ->
            assertEquals(books.map { it.info }.toSet(), store.snapshot(folder).books.map { it.info }.toSet())
        }
    }

    @Test
    fun downloadsKomgaComicsWithIssueNumbersAndCatalogCovers() {
        registerBooksFolder()
        val cbz = cbz()
        val cbr = rar5Fixture()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val address = "http://127.0.0.1:${server.address.port}"
        val opds = "$address/opds/v2"
        fun publication(id: String, title: String, position: Double, mime: String) = """
            {
                "metadata": {
                    "title": "$title",
                    "belongsTo": {"series": [{"name": "Komga Series", "position": $position}]}
                },
                "links": [
                    {"rel": "self", "type": "application/divina+json", "href": "$opds/books/$id/manifest"},
                    {"rel": "http://opds-spec.org/acquisition", "type": "$mime", "href": "$opds/books/$id/file"}
                ],
                "images": [{"type": "image/png", "href": "$opds/books/$id/thumbnail"}]
            }
        """.trimIndent()
        val cbzMime = "application/vnd.comicbook+zip"
        val cbrMime = "application/vnd.comicbook-rar"
        val cbzPublication = publication("1", "Komga CBZ", 1.0, cbzMime)
        val cbrPublication = publication("2", "Komga CBR", 2.5, cbrMime)
        server.respond("/opds/v2/catalog", "application/opds+json", """
            {
                "metadata": {"title": "All libraries - Recommended"},
                "links": [{"rel": "search", "href": "$opds/search{?query}", "templated": true}],
                "groups": [{"navigation": [{"title": "Komga Series", "href": "$opds/series/qa"}]}]
            }
        """.trimIndent().toByteArray())
        server.respond("/opds/v2/series/qa", "application/opds+json", """
            {"metadata": {"title": "Komga Series"}, "publications": [$cbzPublication, $cbrPublication]}
        """.trimIndent().toByteArray())
        server.respond("/opds/v2/search", "application/opds+json", """
            {"metadata": {"title": "Search"}, "groups": [{"publications": [$cbrPublication]}]}
        """.trimIndent().toByteArray())
        server.respond("/opds/v2/books/1/file", "application/zip", cbz, requiresBinaryAccept = true)
        server.respond("/opds/v2/books/2/file", "application/x-rar-compressed; version=5", cbr, requiresBinaryAccept = true)
        server.respond("/opds/v2/books/1/thumbnail", "image/png", cover(Color.GREEN))
        server.respond("/opds/v2/books/2/thumbnail", "image/png", cover(Color.BLUE))
        server.start()
        try {
            val root = OpdsCatalog.address(address, "/opds/v2/catalog", "https")
            assertEquals(URI("$opds/catalog"), root)
            val client = OpdsCatalog(root, "", "")
            val home = client.page(root)
            val search = checkNotNull(client.search(home, "Komga & CBR"))
            assertEquals(URI("$opds/search?query=Komga%20%26%20CBR"), search)
            assertEquals("Komga CBR", client.page(search).entries.single().info.title)
            val listing = client.page(client.follow(home, checkNotNull(home.entries.single().navigate)))
            val importer = OpdsBookImport(context, LibraryImports(context.contentResolver), folder, "Komga")
            assertEquals(2, listing.entries.size)
            for (book in listing.entries) {
                val source = book.sources.single()
                assertEquals(OpdsBookImport.Result.SAVED, importer.save(client, listing, book, source))
            }
        } finally {
            server.stop(0)
        }

        val books = LibraryStore(context).use { BookIndex(context, it).refresh(folder, CancellationSignal()).books }
        assertEquals(2, books.size)
        for ((extension, data, color, position) in listOf(
            Expected("cbz", cbz, Color.GREEN, 1.0),
            Expected("cbr", cbr, Color.BLUE, 2.5),
        )) {
            val book = books.single { it.file.name.endsWith(".$extension") }
            assertTrue(DocumentsContract.getDocumentId(book.file.uri).startsWith("root/Komga/"))
            assertArrayEquals(data, context.contentResolver.openInputStream(book.file.uri)?.use { it.readBytes() })
            assertEquals("Komga Series", book.series?.name)
            assertEquals(position, checkNotNull(book.series?.number), 0.0001)
            val image = BookMetadata.coverFile(context, checkNotNull(book.info.cover))
            val bitmap = checkNotNull(BitmapFactory.decodeFile(image.absolutePath))
            val pixel = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
            assertTrue(Color.red(pixel) < 40)
            assertTrue((if (color == Color.GREEN) Color.green(pixel) else Color.blue(pixel)) > 200)
            bitmap.recycle()
        }
    }

    @Test
    fun keepsTheBookAndSeriesWhenTheCatalogCoverCannotBeLoaded() {
        registerBooksFolder()
        val epub = epub()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.respond("/api/v1/opds", ATOM, feed(entry(1, "Orbit EPUB", "1.5", "application/epub+zip")).toByteArray())
        server.respond("/api/v1/opds/1/download", "application/epub+zip", epub)
        server.start()
        try {
            val client = OpdsCatalog(URI("http://127.0.0.1:${server.address.port}/api/v1/opds"), "", "")
            val page = client.page(client.root)
            val book = page.entries.single()
            assertEquals(OpdsBookImport.Result.COVER_UNAVAILABLE,
                OpdsBookImport(context, LibraryImports(context.contentResolver), folder, "BookOrbit")
                    .save(client, page, book, book.sources.single()))
        } finally {
            server.stop(0)
        }
        val book = LibraryStore(context).use { BookIndex(context, it).refresh(folder, CancellationSignal()).books.single() }
        assertEquals(1.5, checkNotNull(book.series?.number), 0.0001)
        assertArrayEquals(epub, context.contentResolver.openInputStream(book.file.uri)?.use { it.readBytes() })
    }

    @Test
    fun copiesLocalCbzIntoMihonSeriesFolderWithoutOverwriting() {
        registerBooksFolder()
        val data = cbz()
        val resolver = context.contentResolver
        val imports = LibraryImports(resolver)
        val source = checkNotNull(imports.save(folder, listOf("Chapter 01.cbz"), data.inputStream(), data.size.toLong()))
        val book = LibraryStore(context).use { BookIndex(context, it).refresh(folder, CancellationSignal()).books.single() }
        val comic = checkNotNull(MihonComic.restore(MihonComic.from(book).saveState()))

        assertTrue(comic.copyTo(resolver, imports, folder))
        assertEquals(false, comic.copyTo(resolver, imports, folder))

        val copy = DocumentsContract.buildDocumentUriUsingTree(folder, "root/local/Comic series/Chapter 01.cbz")
        assertArrayEquals(data, resolver.openInputStream(copy)?.use { it.readBytes() })
        assertArrayEquals(data, resolver.openInputStream(source)?.use { it.readBytes() })
    }

    @Test
    fun readsEmbeddedComicMetadataAndTheDeclaredFrontCover() {
        registerBooksFolder()
        val content = cbz()
        LibraryImports(context.contentResolver).save(folder, listOf("archive.cbz"),
            content.inputStream(), content.size.toLong())

        val book = LibraryStore(context).use { BookIndex(context, it).refresh(folder, CancellationSignal()).books.single() }
        assertEquals("Embedded comic", book.title)
        assertEquals("Comic author", book.info.author)
        assertEquals("Comic series", book.series?.name)
        assertEquals(2.5, checkNotNull(book.series?.number), 0.0001)
        val image = BookMetadata.coverFile(context, checkNotNull(book.info.cover))
        val cover = checkNotNull(BitmapFactory.decodeFile(image.absolutePath))
        val pixel = cover.getPixel(cover.width / 2, cover.height / 2)
        assertTrue(Color.blue(pixel) > 200 && Color.red(pixel) < 40)
        cover.recycle()
    }

    @Test
    fun acceptsRarFourMarkerAndRejectsInvalidCbrData() {
        registerBooksFolder()
        val imports = LibraryImports(context.contentResolver)
        val rar4 = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1a, 0x07, 0x00, 0x12)
        val uri = checkNotNull(imports.save(folder, listOf("rar4.cbr"), rar4.inputStream(), rar4.size.toLong()))
        assertArrayEquals(rar4, context.contentResolver.openInputStream(uri)?.use { it.readBytes() })

        for (invalid in listOf(cbz(), rar5Fixture().take(7).toByteArray())) {
            assertThrows(IOException::class.java) {
                imports.save(folder, listOf("invalid.cbr"), invalid.inputStream(), invalid.size.toLong())
            }
        }
        val books = LibraryStore(context).use { BookIndex(context, it).refresh(folder, CancellationSignal()).books }
        assertEquals(listOf("rar4.cbr"), books.map { it.file.name })
    }

    @Test
    fun schemaFourImportsRetainMetadataAfterCoverMigration() {
        val uri = DocumentsContract.buildDocumentUriUsingTree(folder, "root/calibre.epub")
        val database = context.getDatabasePath("library.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(database, null).use {
            it.execSQL("""
                CREATE TABLE import_metadata (uri TEXT PRIMARY KEY, folder TEXT NOT NULL, title TEXT NOT NULL,
                    author TEXT NOT NULL, series TEXT NOT NULL, series_number REAL, identifier TEXT NOT NULL)
            """.trimIndent())
            it.execSQL("INSERT INTO import_metadata VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(uri.toString(), folder.toString(), "Calibre book", "Test author", "Calibre series", 4, "test"))
            it.version = 4
        }
        LibraryStore(context).use { store ->
            val book = store.importMetadata(folder)[uri]
            assertNotNull(book)
            assertEquals("Calibre series", book?.series)
            assertEquals(4.0, checkNotNull(book?.seriesNumber), 0.0001)
            assertNull(book?.cover)
        }
    }

    @Test
    fun keepsCalibreSeriesAndProviderSpecificDefaultAddresses() {
        val calibre = OpdsCatalog.address("catalog.example:8080", "/opds", "http")
        assertEquals(URI("http://catalog.example:8080/opds"), calibre)
        assertEquals(URI("https://books.example/api/v1/opds"),
            OpdsCatalog.address("books.example", "/api/v1/opds", "https"))
        val page = OpdsCatalog.atomPage(calibre, feed("""
            <entry><title>Calibre Book</title>
            <content>Series: Calibre Example [3,5]</content>
            <link rel="http://opds-spec.org/acquisition" href="book.epub" type="application/epub+zip"/></entry>
        """).byteInputStream())
        assertEquals("Calibre Example", page.entries.single().info.series)
        assertEquals(3.5, checkNotNull(page.entries.single().info.seriesNumber), 0.0001)
    }

    private fun registerBooksFolder() {
        val root = File(context.filesDir, "test-books").apply { mkdirs() }
        val provider = BooksProvider(root)
        provider.attachInfo(context, ProviderInfo().apply {
            authority = AUTHORITY
            exported = true
            grantUriPermissions = true
            readPermission = "android.permission.MANAGE_DOCUMENTS"
            writePermission = readPermission
        })
        ShadowContentResolver.registerProviderInternal(AUTHORITY, provider)
    }

    private fun HttpServer.respond(path: String, mime: String, payload: ByteArray, requiresBinaryAccept: Boolean = false) {
        createContext(path) { request ->
            if (requiresBinaryAccept && "application/octet-stream" !in request.requestHeaders.getFirst("Accept").orEmpty()) {
                request.sendResponseHeaders(406, -1)
                request.close()
                return@createContext
            }
            request.responseHeaders.set("Content-Type", mime)
            request.sendResponseHeaders(200, payload.size.toLong())
            request.responseBody.use { it.write(payload) }
        }
    }

    private fun feed(entries: String) = """<feed xmlns="http://www.w3.org/2005/Atom"><title>BookOrbit</title>$entries</feed>"""

    private fun entry(id: Int, title: String, number: String, mime: String) = """
        <entry><id>urn:bookorbit:book:$id</id><title>$title</title><author><name>Orbit Author</name></author>
          <link rel="http://opds-spec.org/sort/series" href="/api/v1/opds/catalog?seriesId=1" title="Orbit Series #$number"/>
          <link rel="http://opds-spec.org/image" href="/api/v1/opds/$id/cover?t=fixture" type="image/jpeg"/>
          <link rel="http://opds-spec.org/image/thumbnail" href="/api/v1/opds/$id/thumbnail?t=fixture" type="image/jpeg"/>
          <link rel="http://opds-spec.org/acquisition" href="/api/v1/opds/$id/download?fileId=$id" type="$mime"/>
        </entry>
    """.trimIndent()

    private fun cover(color: Int): ByteArray = ByteArrayOutputStream().use { out ->
        val image = Bitmap.createBitmap(32, 48, Bitmap.Config.ARGB_8888)
        image.eraseColor(color)
        check(image.compress(Bitmap.CompressFormat.PNG, 100, out))
        image.recycle()
        out.toByteArray()
    }

    private fun epub(): ByteArray = ByteArrayOutputStream().use { out ->
        ZipOutputStream(out).use { zip ->
            val mime = "application/epub+zip".toByteArray()
            zip.putNextEntry(ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mime.size.toLong()
                crc = CRC32().apply { update(mime) }.value
            })
            zip.write(mime)
            zip.closeEntry()
            fun add(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.trimIndent().toByteArray())
                zip.closeEntry()
            }
            add("META-INF/container.xml", """
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles><rootfile full-path="book.opf" media-type="application/oebps-package+xml"/></rootfiles>
                </container>
            """)
            add("book.opf", """
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:identifier id="id">urn:openboox:test</dc:identifier>
                        <dc:title>Offline fixture</dc:title><dc:language>en</dc:language>
                        <meta property="dcterms:modified">2026-12-13T00:00:00Z</meta>
                    </metadata>
                    <manifest>
                        <item id="page" href="page.xhtml" media-type="application/xhtml+xml"/>
                        <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                    </manifest>
                    <spine><itemref idref="page"/></spine>
                </package>
            """)
            add("page.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Page</title></head>
                <body><p>Offline fixture</p></body></html>""")
            add("nav.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
                <head><title>Contents</title></head>
                <body><nav epub:type="toc"><ol><li><a href="page.xhtml">Page</a></li></ol></nav></body></html>""")
        }
        out.toByteArray()
    }

    // The marker is enough to test import validation here. NeoReader rendering is tested separately on BOOX.
    private fun rar5Fixture(): ByteArray = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1a, 0x07, 0x01, 0x00, 0x12)

    private fun cbz(): ByteArray = ByteArrayOutputStream().use { out ->
        ZipOutputStream(out).use { zip ->
            val files = mapOf(
                "page-10.png" to cover(Color.BLUE),
                "page-2.png" to cover(Color.RED),
                "ComicInfo.xml" to """
                    <ComicInfo>
                        <Title>Embedded comic</Title><Writer>Comic author</Writer>
                        <Series>Comic series</Series><Number>2,5</Number>
                        <Pages><Page Image="1" Type="FrontCover"/></Pages>
                    </ComicInfo>
                """.trimIndent().toByteArray(),
            )
            for ((name, data) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        out.toByteArray()
    }

    private fun pdf(): ByteArray {
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 100 150] /Resources << >> /Contents 4 0 R >>",
            "<< /Length 0 >>\nstream\nendstream",
        )
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, value ->
            val start = pdf.length
            pdf.append("${index + 1} 0 obj\n$value\nendobj\n")
            start
        }
        val tableOffset = pdf.length
        pdf.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { pdf.append("${it.toString().padStart(10, '0')} 00000 n \n") }
        pdf.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$tableOffset\n%%EOF\n")
        return pdf.toString().toByteArray(Charsets.US_ASCII)
    }

    private data class Expected(val extension: String, val data: ByteArray, val color: Int, val position: Double)

    private class BooksProvider(private val root: File) : DocumentsProvider() {
        override fun onCreate() = true

        override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(projection ?: emptyArray())

        override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor =
            cursor(projection, listOf(file(documentId)))

        override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
            cursor(projection, file(parentDocumentId).listFiles()?.toList().orEmpty())

        override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean =
            documentId.startsWith("$parentDocumentId/")

        override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
            val target = File(file(parentDocumentId), displayName)
            if (mimeType == Document.MIME_TYPE_DIR) check(target.mkdir()) else check(target.createNewFile())
            return id(target)
        }

        override fun renameDocument(documentId: String, displayName: String): String {
            val old = file(documentId)
            val target = File(old.parentFile, displayName)
            check(old.renameTo(target))
            return id(target)
        }

        override fun deleteDocument(documentId: String) {
            check(file(documentId).delete())
        }

        override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor =
            ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.parseMode(mode))

        private fun id(file: File): String =
            if (file == root) "root" else "root/${file.relativeTo(root).invariantSeparatorsPath}"

        private fun file(documentId: String): File {
            if (documentId == "root") return root
            if (!documentId.startsWith("root/")) throw FileNotFoundException()
            return File(root, documentId.removePrefix("root/"))
        }

        private fun cursor(projection: Array<out String>?, files: List<File>): Cursor {
            val columns = projection ?: arrayOf(Document.COLUMN_DOCUMENT_ID)
            return MatrixCursor(columns).apply {
                for (file in files) {
                    addRow(columns.map {
                        when (it) {
                            Document.COLUMN_DOCUMENT_ID -> id(file)
                            Document.COLUMN_DISPLAY_NAME -> file.name
                            Document.COLUMN_MIME_TYPE -> if (file.isDirectory) Document.MIME_TYPE_DIR else "application/octet-stream"
                            Document.COLUMN_SIZE -> file.length()
                            Document.COLUMN_LAST_MODIFIED -> file.lastModified()
                            else -> null
                        }
                    })
                }
            }
        }
    }

    private companion object {
        const val AUTHORITY = "org.openboox.test.documents"
        const val ATOM = "application/atom+xml"
    }
}
