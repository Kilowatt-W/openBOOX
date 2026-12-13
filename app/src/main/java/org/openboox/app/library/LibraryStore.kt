package org.openboox.app.library

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri

internal class LibraryStore(context: Context) : SQLiteOpenHelper(context, "library.db", null, 5) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE books (
                uri TEXT PRIMARY KEY, folder TEXT NOT NULL, name TEXT NOT NULL, mime TEXT NOT NULL,
                size INTEGER NOT NULL, modified INTEGER NOT NULL, first_seen INTEGER NOT NULL,
                added INTEGER NOT NULL, last_read INTEGER NOT NULL, progress REAL,
                title TEXT NOT NULL, author TEXT NOT NULL, series TEXT NOT NULL, series_number REAL,
                identifier TEXT NOT NULL, cover TEXT
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX books_by_folder ON books(folder)")
        createSeriesOverrides(db)
        createImportMetadata(db)
        db.execSQL("""
            CREATE TABLE preferences (
                uri TEXT PRIMARY KEY, last_opened INTEGER NOT NULL DEFAULT 0,
                reading_state INTEGER NOT NULL DEFAULT 0, favorite INTEGER NOT NULL DEFAULT 0,
                finished_at INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE TABLE lists (id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE COLLATE NOCASE)")
        db.execSQL("""
            CREATE TABLE list_books (
                list_id INTEGER NOT NULL REFERENCES lists(id) ON DELETE CASCADE,
                uri TEXT NOT NULL,
                PRIMARY KEY (list_id, uri)
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createSeriesOverrides(db)
        if (oldVersion < 3) createImportMetadata(db)
        else if (oldVersion < 5) db.execSQL("ALTER TABLE import_metadata ADD COLUMN cover TEXT")
        if (oldVersion < 4) db.execSQL("ALTER TABLE preferences ADD COLUMN finished_at INTEGER NOT NULL DEFAULT 0")
    }

    private fun createSeriesOverrides(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE series_overrides (
                uri TEXT PRIMARY KEY, name TEXT NOT NULL, number REAL
            )
        """.trimIndent())
    }

    private fun createImportMetadata(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE import_metadata (
                uri TEXT PRIMARY KEY, folder TEXT NOT NULL, title TEXT NOT NULL, author TEXT NOT NULL,
                series TEXT NOT NULL, series_number REAL, identifier TEXT NOT NULL, cover TEXT
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX imports_by_folder ON import_metadata(folder)")
    }

    fun saveImportMetadata(folder: Uri, uri: Uri, info: BookInfo) {
        writableDatabase.replaceOrThrow("import_metadata", null, ContentValues().apply {
            put("uri", uri.toString())
            put("folder", folder.toString())
            put("title", info.title)
            put("author", info.author)
            put("series", info.series)
            put("series_number", info.seriesNumber)
            put("identifier", info.identifier)
            put("cover", info.cover)
        })
    }

    fun importMetadata(folder: Uri): Map<Uri, BookInfo> = readableDatabase.rawQuery(
        "SELECT * FROM import_metadata WHERE folder = ?", arrayOf(folder.toString()),
    ).use { cursor ->
        buildMap {
            while (cursor.moveToNext()) {
                put(Uri.parse(cursor.string("uri")), BookInfo(
                    title = cursor.string("title"),
                    author = cursor.string("author"),
                    series = cursor.string("series"),
                    seriesNumber = cursor.nullableDouble("series_number"),
                    identifier = cursor.string("identifier"),
                    cover = cursor.getString(cursor.getColumnIndexOrThrow("cover")),
                ))
            }
        }
    }

    fun setSeries(uri: Uri, series: SeriesOverride?) {
        val db = writableDatabase
        if (series == null) {
            db.delete("series_overrides", "uri = ?", arrayOf(uri.toString()))
        } else {
            db.insertWithOnConflict("series_overrides", null, ContentValues().apply {
                put("uri", uri.toString())
                put("name", series.name)
                put("number", series.number)
            }, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun snapshot(folder: Uri): LibrarySnapshot {
        val db = readableDatabase
        val membership = mutableMapOf<String, MutableSet<Long>>()
        db.rawQuery(
            "SELECT lb.uri, lb.list_id FROM list_books lb JOIN books b ON b.uri = lb.uri WHERE b.folder = ?",
            arrayOf(folder.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                membership.getOrPut(cursor.getString(0)) { mutableSetOf() }.add(cursor.getLong(1))
            }
        }
        val books = db.rawQuery("""
            SELECT b.*, MAX(b.last_read, COALESCE(p.last_opened, 0)) AS recent,
                   COALESCE(p.reading_state, 0) as reading_state, COALESCE(p.favorite, 0) as favorite,
                   s.name AS override_name, s.number AS override_number
            FROM books b LEFT JOIN preferences p ON p.uri = b.uri
            LEFT JOIN series_overrides s ON s.uri = b.uri WHERE folder = ?
        """.trimIndent(), arrayOf(folder.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.toBook(membership[cursor.string("uri")].orEmpty()))
                }
            }
        }
        val lists = db.rawQuery("SELECT id, name FROM lists ORDER BY name COLLATE NOCASE", null)
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(ReadingList(cursor.getLong(0), cursor.getString(1)))
                }
            }
        val series = SeriesCollections.resolve(books)
        return LibrarySnapshot(books.map { it.copy(series = series[it.file.uri]) }, lists)
    }

    fun saveScan(folder: Uri, books: List<Book>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("books", "folder = ?", arrayOf(folder.toString()))
            for (book in books) {
                val values = ContentValues().apply {
                    put("uri", book.file.uri.toString())
                    put("folder", folder.toString())
                    put("name", book.file.name)
                    put("mime", book.file.mime)
                    put("size", book.file.size)
                    put("modified", book.file.modified)
                    put("first_seen", book.firstSeen)
                    put("added", book.added)
                    put("last_read", book.lastRead)
                    put("progress", book.progress)
                    put("title", book.info.title)
                    put("author", book.info.author)
                    put("series", book.info.series)
                    put("series_number", book.info.seriesNumber)
                    put("identifier", book.info.identifier)
                    put("cover", book.info.cover)
                }
                db.insertOrThrow("books", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun rememberOpened(uri: Uri) = updatePreference(uri, ContentValues().apply {
        put("last_opened", System.currentTimeMillis())
    })

    fun setFavorite(uri: Uri, favorite: Boolean) = updatePreference(uri, ContentValues().apply {
        put("favorite", favorite)
    })

    fun setReadingState(uri: Uri, state: ReadingState) =
        updatePreference(uri, ContentValues().apply { put("reading_state", state.ordinal) }, state)

    fun manualCompletions(start: Long, end: Long): List<Pair<Uri, Long>> =
        readableDatabase.rawQuery(
            "SELECT uri, finished_at FROM preferences WHERE finished_at > 0 AND finished_at >= ? AND finished_at < ?",
            arrayOf(start.toString(), end.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(Uri.parse(cursor.getString(0)) to cursor.getLong(1))
            }
        }

    private fun updatePreference(uri: Uri, values: ContentValues, state: ReadingState? = null) {
        val db = writableDatabase
        val key = uri.toString()
        db.beginTransaction()
        try {
            db.insertWithOnConflict("preferences", null, ContentValues().apply {
                put("uri", key)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            db.update("preferences", values, "uri = ?", arrayOf(key))
            when (state) {
                ReadingState.FINISHED -> db.execSQL(
                    "UPDATE preferences SET finished_at = ? WHERE uri = ? AND finished_at = 0",
                    arrayOf<Any>(System.currentTimeMillis(), key),
                )
                null -> Unit
                else -> db.execSQL("UPDATE preferences SET finished_at = 0 WHERE uri = ?", arrayOf(key))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun createList(name: String): Boolean =
        writableDatabase.insertWithOnConflict("lists", null, ContentValues().apply {
            put("name", name)
        }, SQLiteDatabase.CONFLICT_IGNORE) != -1L

    fun deleteList(id: Long) {
        writableDatabase.delete("lists", "id = ?", arrayOf(id.toString()))
    }

    fun setMembership(uri: Uri, listIds: Set<Long>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("list_books", "uri = ?", arrayOf(uri.toString()))
            for (id in listIds) {
                db.insertOrThrow("list_books", null, ContentValues().apply {
                    put("uri", uri.toString())
                    put("list_id", id)
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun Cursor.toBook(lists: Set<Long>): Book = Book(
        file = BookFile(Uri.parse(string("uri")), string("name"), string("mime"), long("size"), long("modified")),
        info = BookInfo(
            string("title"), string("author"), string("series"), nullableDouble("series_number"),
            string("identifier"), getString(getColumnIndexOrThrow("cover")),
        ),
        firstSeen = long("first_seen"),
        added = long("added"),
        lastRead = long("recent"),
        progress = nullableDouble("progress")?.toFloat(),
        manualState = ReadingState.entries.getOrElse(getInt(getColumnIndexOrThrow("reading_state"))) {
            ReadingState.AUTOMATIC
        },
        favorite = long("favorite") == 1L,
        collections = lists,
        seriesOverride = getString(getColumnIndexOrThrow("override_name"))?.let {
            SeriesOverride(it, nullableDouble("override_number"))
        },
    )

    private fun Cursor.string(column: String): String = getString(getColumnIndexOrThrow(column))
    private fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))
    private fun Cursor.nullableDouble(column: String): Double? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getDouble(index)
    }
}
