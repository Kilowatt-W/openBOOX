package org.openboox.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.OperationCanceledException
import android.provider.DocumentsContract
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import org.openboox.app.boox.BooxAnnotations
import org.openboox.app.boox.BooxReadingStatistics
import org.openboox.app.boox.BooxScreenRefresh
import org.openboox.app.boox.NeoReader
import org.openboox.app.library.Book
import org.openboox.app.library.BookFormat
import org.openboox.app.library.MihonComic
import org.openboox.app.library.BookIndex
import org.openboox.app.library.LibraryImports
import org.openboox.app.library.LibraryPreferences
import org.openboox.app.library.LibrarySnapshot
import org.openboox.app.library.LibraryStore
import org.openboox.app.library.ReadingList
import org.openboox.app.library.SeriesCollections
import org.openboox.app.reader.KindleBookWidget
import org.openboox.app.reader.KoReaderBook
import org.openboox.app.reader.ReaderHistory
import org.openboox.app.reader.ReadingApps
import org.openboox.app.resume.BookFolder
import org.openboox.app.resume.LatestBook
import org.openboox.app.resume.ResumeSettings
import org.openboox.app.statistics.ReaderAppStatistics
import org.openboox.app.statistics.ReadingEvent
import org.openboox.app.statistics.ReadingStatistics
import org.openboox.app.statistics.StatisticsPane
import org.openboox.app.statistics.StatisticsPeriod
import org.openboox.app.statistics.StatisticsSelection
import org.openboox.app.transfer.AnnotationExport
import org.openboox.app.update.UpdateUi
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

class HomeActivity : Activity() {
    private val readerWorker = Executors.newSingleThreadExecutor()
    private val statisticsWorker = Executors.newSingleThreadExecutor()
    private val libraryWorker = Executors.newSingleThreadExecutor()
    private val annotationWorker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private val settings by lazy { ResumeSettings(this) }
    private val readerHistory by lazy { ReaderHistory(applicationContext) }
    private val kindleWidget by lazy { KindleBookWidget(this) }
    private val koReaderBook by lazy { KoReaderBook(applicationContext) }
    private val appStatistics by lazy { ReaderAppStatistics(applicationContext) }
    private val display by lazy { DisplaySettings(this) }
    private val updates by lazy { UpdateUi(this) }
    private val preferences by lazy { LibraryPreferences(this) }
    private val store by lazy { LibraryStore(applicationContext) }
    private val index by lazy { BookIndex(applicationContext, store) }
    private val imports by lazy { LibraryImports(contentResolver) }
    private var catalog: OpdsCatalogDialog? = null
    private var wifiImport: WifiImportDialog? = null
    private var pendingImport: ImportMode? = null
    private var pendingMihonComic: MihonComic? = null
    private var pendingExport: File? = null
    private var preparingExport = false

    private val startLookup = Runnable { openLatest() }
    private val refreshTabDisplay = Runnable {
        if (hasWindowFocus()) BooxScreenRefresh.full(window.decorView)
    }
    private var tabRefreshRequest = 0
    private var lookup: CancellationSignal? = null
    private var scan: CancellationSignal? = null
    private var indexedFolder: Uri? = null
    private var snapshot = LibrarySnapshot(emptyList(), emptyList())
    private var screen = Screen.READING
    private var collectionMode = CollectionMode.FOLDERS
    private var visibleReader: String? = null
    private var koReaderCurrent: KoReaderBook.Current? = null
    private var resumeReaders = emptySet<String>()
    private var readerRefresh = 0
    private var search = ""
    private var libraryPane: LibraryPane? = null
    private var appsPane: AppsPane? = null
    private var statisticsPane: StatisticsPane? = null
    private var statisticsQuery: CancellationSignal? = null
    private var statisticsSelection = StatisticsSelection(StatisticsPeriod.WEEK, LocalDate.now())
    private var themeId = AppTheme.SAGE
    private var appliedFont = AppFont.SYSTEM

    private lateinit var body: FrameLayout
    private lateinit var status: TextView
    private lateinit var cancel: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        themeId = display.theme
        appliedFont = display.font
        setTheme(themeId.style)
        appliedFont.overlay?.let { theme.applyStyle(it, true) }
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        applySystemInsets(findViewById(R.id.home_screen))
        body = findViewById(R.id.screen_content)
        status = findViewById(R.id.home_status)
        cancel = findViewById(R.id.cancel_resume)
        findViewById<TextView>(R.id.home_version).text = BuildConfig.VERSION_NAME

        cancel.setOnClickListener { cancelResume() }
        findViewById<View>(R.id.open_setup).setOnClickListener { openSettings() }
        for (page in Screen.entries) {
            findViewById<Button>(page.button).setOnClickListener { show(page) }
        }
        search = savedInstanceState?.getString(STATE_SEARCH).orEmpty()
        collectionMode = savedInstanceState?.getInt(STATE_COLLECTION_MODE, -1)?.let(CollectionMode.entries::getOrNull)
            ?: CollectionMode.FOLDERS
        pendingImport = savedInstanceState?.getInt(STATE_IMPORT, -1)?.let(ImportMode.entries::getOrNull)
        pendingExport = savedInstanceState?.getString(STATE_EXPORT)?.let { File(cacheDir, it) }
        pendingMihonComic = MihonComic.restore(savedInstanceState?.getStringArray(STATE_MIHON_COMIC))
        val period = savedInstanceState?.getInt(STATE_STATS_PERIOD, -1)?.let(StatisticsPeriod.entries::getOrNull)
        val day = savedInstanceState?.getLong(STATE_STATS_DAY)
        if (period != null && day != null) statisticsSelection = StatisticsSelection(period, LocalDate.ofEpochDay(day))
        screen = savedInstanceState?.getInt(STATE_SCREEN)?.let(Screen.entries::getOrNull)
            ?: if (display.libraryOnStart) Screen.LIBRARY else Screen.READING
        show(screen)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_SEARCH, search)
        outState.putInt(STATE_SCREEN, screen.ordinal)
        outState.putInt(STATE_COLLECTION_MODE, collectionMode.ordinal)
        outState.putInt(STATE_IMPORT, pendingImport?.ordinal ?: -1)
        outState.putString(STATE_EXPORT, pendingExport?.name)
        outState.putStringArray(STATE_MIHON_COMIC, pendingMihonComic?.saveState())
        outState.putInt(STATE_STATS_PERIOD, statisticsSelection.period.ordinal)
        outState.putLong(STATE_STATS_DAY, statisticsSelection.anchor.toEpochDay())
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        kindleWidget.startListening()
    }

    override fun onResume() {
        super.onResume()
        if (display.theme != themeId || display.font != appliedFont) {
            recreate()
            return
        }
        resumeReaders = if (settings.useLastReader) {
            val selected = settings.selectedReaderPackages ?: ReadingApps.defaultPackages
            ReadingApps.installedReaders(this).mapNotNull { it.packageName.takeIf(selected::contains) }.toSet()
        } else emptySet()
        refreshVisibleReader()
        if (screen == Screen.READING) show(Screen.READING)
        refresh()
        if (screen == Screen.STATISTICS) {
            loadStatistics(statisticsSelection)
        } else {
            statisticsWorker.execute {
                if (readerHistory.hasUsageAccess) appStatistics.capture(System.currentTimeMillis(), ZoneId.systemDefault())
            }
        }
        appsPane?.refresh()
        updates.onResume(checkAutomatically = true)
        if (hasWindowFocus()) scheduleResume()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) scheduleResume()
    }

    override fun onPause() {
        updates.onPause()
        tabRefreshRequest++
        body.removeCallbacks(refreshTabDisplay)
        clearResume()
        super.onPause()
    }

    override fun onStop() {
        kindleWidget.stopListening()
        wifiImport?.close()
        wifiImport = null
        super.onStop()
    }

    override fun onDestroy() {
        scan?.cancel()
        statisticsQuery?.cancel()
        catalog?.close()
        annotationWorker.shutdown()
        if (isFinishing) pendingExport?.delete()
        readerWorker.shutdownNow()
        statisticsWorker.execute {
            libraryWorker.execute { store.close() }
            libraryWorker.shutdown()
        }
        statisticsWorker.shutdown()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val page = libraryPane
        if (page != null) {
            when (keyCode) {
                KeyEvent.KEYCODE_PAGE_UP -> if (page.turnPage(false)) return true
                KeyEvent.KEYCODE_PAGE_DOWN -> if (page.turnPage(true)) return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun openSettings() {
        cancelResume()
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun show(target: Screen) {
        val changedTab = screen != target
        screen = target
        for (page in Screen.entries) findViewById<Button>(page.button).isSelected = page == target
        libraryPane = null
        appsPane = null
        statisticsQuery?.cancel()
        statisticsQuery = null
        statisticsPane = null
        body.removeAllViews()
        val content = when (target) {
            Screen.READING -> ReadingPane(
                this, ::details, ::openBook, { show(Screen.LIBRARY) }, ::openReaderApp,
                kindleWidget,
            ).create(snapshot.books, settings.folder != null, visibleReader, canResumeLocalBook(), display.startBookList,
                snapshot.books.firstOrNull { it.file.uri == koReaderCurrent?.document }, koReaderCurrent?.progress)
            Screen.LIBRARY -> LibraryPane(this, preferences, search, { search = it }, { refresh() }, ::chooseImport, ::details)
                .also { pane ->
                    libraryPane = pane
                    pane.replace(snapshot.books, scan != null)
                }.root
            Screen.COLLECTIONS -> CollectionsPane(
                context = this, snapshot = snapshot, initialMode = collectionMode,
                onModeChanged = { collectionMode = it }, showBook = ::details,
                createList = ::createReadingList, deleteList = ::deleteReadingList,
                preferences = preferences, hasFolder = settings.folder != null, loading = scan != null,
                refresh = ::refresh, chooseFolder = ::openSettings,
            ).root
            Screen.STATISTICS -> StatisticsPane(this, statisticsSelection, ::loadStatistics, ::openUsageAccess)
                .also {
                    statisticsPane = it
                    it.showLibrary(snapshot.books)
                    loadStatistics(statisticsSelection)
                }.root
            Screen.APPS -> AppsPane(this) { packageName ->
                cancelResume()
                rememberReader(packageName)
            }.also { appsPane = it }.create()
        }
        body.addView(content, FrameLayout.LayoutParams(-1, -1))
        if (changedTab) refreshAfterTabFrame()
    }

    private fun refreshAfterTabFrame() {
        val request = ++tabRefreshRequest
        body.removeCallbacks(refreshTabDisplay)
        val frameReady = Runnable {
            if (request == tabRefreshRequest) {
                // Give the submitted frame time to reach the BOOX display compositor.
                body.postDelayed(refreshTabDisplay, EINK_TAB_SETTLE_MS)
            }
        }
        if (body.isHardwareAccelerated) {
            body.viewTreeObserver.registerFrameCommitCallback(frameReady)
            body.invalidate()
        } else {
            body.postOnAnimation(frameReady)
        }
    }

    private fun renderSnapshot() {
        when (screen) {
            Screen.LIBRARY -> libraryPane?.replace(snapshot.books, scan != null)
            Screen.READING, Screen.COLLECTIONS -> show(screen)
            Screen.STATISTICS -> statisticsPane?.showLibrary(snapshot.books)
            Screen.APPS -> Unit
        }
    }

    private fun loadStatistics(selection: StatisticsSelection) {
        statisticsSelection = selection
        statisticsQuery?.cancel()
        val request = CancellationSignal()
        statisticsQuery = request
        statisticsPane?.showLoading(selection)
        statisticsWorker.execute {
            if (request.isCanceled) return@execute
            val data = try {
                val zone = ZoneId.systemDefault()
                val now = System.currentTimeMillis()
                val window = selection.window()
                val start = window.startMillis(zone)
                val end = minOf(now, window.endMillis(zone))
                val access = readerHistory.hasUsageAccess
                if (access) appStatistics.capture(now, zone)
                val rows = BooxReadingStatistics.read(contentResolver,
                    maxOf(0L, start - ReadingStatistics.MAX_RECORD_DURATION), end, request)
                val manual = store.manualCompletions(start, end).map { (uri, time) ->
                    val path = BooxReadingStatistics.bookKey(BookFolder.localFile(this, uri)?.absolutePath)
                    ReadingEvent(path ?: uri.toString(), time, ReadingEvent.Kind.FINISHED)
                }
                request.throwIfCanceled()
                ReadingStatistics.calculate(rows, manual, appStatistics.saved(), access, window, now, zone)
            } catch (_: OperationCanceledException) {
                return@execute
            } catch (_: RuntimeException) {
                null
            }
            runOnUiThread {
                if (statisticsQuery !== request || isDestroyed) return@runOnUiThread
                statisticsQuery = null
                statisticsPane?.showResult(data)
            }
        }
    }

    private fun chooseImport() {
        cancelResume()
        AlertDialog.Builder(this).setTitle(R.string.library_import)
            .setItems(ImportMode.entries.map { getString(it.label) }.toTypedArray()) { _, position ->
                startImport(ImportMode.entries[position])
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    @Suppress("DEPRECATION")
    private fun startImport(mode: ImportMode) {
        val folder = settings.writableFolder
        if (folder != null) {
            openImport(mode, folder)
            return
        }
        AlertDialog.Builder(this).setTitle(R.string.library_import)
            .setMessage(R.string.import_need_folder)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.import_select_folder) { _, _ ->
                val picker = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                settings.folder?.let { picker.putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
                try {
                    pendingImport = mode
                    startActivityForResult(picker, PICK_IMPORT_FOLDER)
                } catch (_: ActivityNotFoundException) {
                    pendingImport = null
                    Toast.makeText(this, R.string.picker_unavailable, Toast.LENGTH_LONG).show()
                }
            }.show()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_ANNOTATION_EXPORT) {
            finishAnnotationExport(data?.data?.takeIf { resultCode == RESULT_OK })
            return
        }
        if (requestCode == PICK_MIHON_FOLDER) {
            finishMihonExport(data?.takeIf { resultCode == RESULT_OK })
            return
        }
        if (requestCode != PICK_IMPORT_FOLDER) return
        val mode = pendingImport
        pendingImport = null
        if (resultCode != RESULT_OK || mode == null) return
        val tree = data?.data
        if (tree == null || data.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION == 0 ||
            !settings.saveFolder(tree, data.flags) || settings.writableFolder != tree) {
            Toast.makeText(this, R.string.import_need_folder, Toast.LENGTH_LONG).show()
            return
        }
        refresh()
        openImport(mode, tree)
    }

    private fun openImport(mode: ImportMode, folder: Uri) {
        val source = mode.catalogSource
        if (source == null) {
            wifiImport?.close()
            wifiImport = WifiImportDialog(this, folder, imports) { refreshAfterImport(folder) }
                .also(WifiImportDialog::show)
        } else {
            catalog?.close()
            catalog = OpdsCatalogDialog(this, folder, imports, source) { refreshAfterImport(folder) }
                .also(OpdsCatalogDialog::show)
        }
    }

    private fun refreshAfterImport(folder: Uri) {
        if (isDestroyed || folder != settings.folder) return
        scan?.cancel()
        scan = null
        refresh()
    }

    private fun refresh() {
        val folder = settings.folder
        if (folder != indexedFolder) {
            scan?.cancel()
            scan = null
            indexedFolder = folder
            snapshot = LibrarySnapshot(emptyList(), emptyList())
        }
        if (folder == null) {
            renderSnapshot()
            return
        }
        if (scan != null) return

        val request = CancellationSignal()
        scan = request
        renderSnapshot()
        libraryWorker.execute {
            try {
                val cached = store.snapshot(folder)
                runOnUiThread {
                    if (scan !== request || isDestroyed) return@runOnUiThread
                    snapshot = cached
                    renderSnapshot()
                }
                finishScan(request, index.refresh(folder, request))
            } catch (_: OperationCanceledException) {
                finishScan(request, null, cancelled = true)
            } catch (_: RuntimeException) {
                finishScan(request, null)
            }
        }
    }

    private fun finishScan(request: CancellationSignal, data: LibrarySnapshot?, cancelled: Boolean = false) {
        runOnUiThread {
            if (scan !== request || isDestroyed) return@runOnUiThread
            scan = null
            if (data != null) snapshot = data
            renderSnapshot()
            if (data == null && !cancelled) {
                Toast.makeText(this, R.string.library_index_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun details(book: Book): Unit = BookDetails(
        this, snapshot.lists, ::openBook, ::openBookWith,
        { item, favorite -> changeLibrary { store.setFavorite(item.file.uri, favorite) } },
        { item, state -> changeLibrary { store.setReadingState(item.file.uri, state) } },
        { item, lists -> changeLibrary { store.setMembership(item.file.uri, lists) } },
        { SeriesCollections.next(it, snapshot.books) }, { details(it) },
        { item, series ->
            changeLibrary(onComplete = {
                snapshot.books.firstOrNull { it.file.uri == item.file.uri }?.let { details(it) }
            }) { store.setSeries(item.file.uri, series) }
        },
        ::chooseAnnotationExport,
    ).show(book)

    private fun chooseAnnotationExport(book: Book) {
        cancelResume()
        if (preparingExport || pendingExport != null) return
        val formats = AnnotationExport.Format.entries
        AlertDialog.Builder(this).setTitle(R.string.annotation_export)
            .setItems(formats.map { getString(it.label) }.toTypedArray()) { _, position ->
                prepareAnnotationExport(book, formats[position])
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun prepareAnnotationExport(book: Book, format: AnnotationExport.Format) {
        val folder = settings.folder ?: return
        preparingExport = true
        annotationWorker.execute {
            val result = runCatching {
                val notes = BooxAnnotations.read(applicationContext, folder, book.file.uri)
                if (notes.isEmpty()) return@runCatching null
                val file = File.createTempFile("annotation-", ".tmp", cacheDir)
                try {
                    file.bufferedWriter(Charsets.UTF_8).use { AnnotationExport.write(it, format, book, notes) }
                    file
                } catch (error: Exception) {
                    file.delete()
                    throw error
                }
            }
            runOnUiThread {
                preparingExport = false
                if (isDestroyed || isFinishing) {
                    result.getOrNull()?.delete()
                } else {
                    result.fold({ file ->
                        if (file == null) Toast.makeText(this, R.string.annotation_empty, Toast.LENGTH_LONG).show()
                        else pickAnnotationDestination(file, book, format)
                    }, {
                        Toast.makeText(this, R.string.annotation_unavailable, Toast.LENGTH_LONG).show()
                    })
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun pickAnnotationDestination(file: File, book: Book, format: AnnotationExport.Format) {
        pendingExport = file
        val picker = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(format.mime)
            .putExtra(Intent.EXTRA_TITLE, LibraryImports.filename(book.title, "Anmerkungen") + "." + format.extension)
        try {
            startActivityForResult(picker, PICK_ANNOTATION_EXPORT)
        } catch (_: ActivityNotFoundException) {
            finishAnnotationExport(null)
            Toast.makeText(this, R.string.picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun finishAnnotationExport(destination: Uri?) {
        val prepared = pendingExport
        pendingExport = null
        if (destination == null) {
            prepared?.delete()
            return
        }
        if (prepared == null || !prepared.isFile) {
            Toast.makeText(this, R.string.annotation_failed, Toast.LENGTH_LONG).show()
            return
        }
        annotationWorker.execute {
            val saved = try {
                contentResolver.openOutputStream(destination, "w")?.use { output ->
                    prepared.inputStream().use { it.copyTo(output) }
                } ?: throw IOException("No export destination")
                true
            } catch (_: Exception) {
                false
            } finally {
                prepared.delete()
            }
            runOnUiThread {
                if (!isDestroyed) {
                    Toast.makeText(this, if (saved) R.string.annotation_written else R.string.annotation_failed,
                        Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openBook(book: Book) {
        cancelResume()
        if (launch(book.file.uri, book.file.mime) != R.string.reader_request_sent) {
            status.visibility = View.VISIBLE
        }
    }

    private fun openBookWith(book: Book) {
        cancelResume()
        val document = book.file.uri
        val mime = book.file.mime
        val readers = ReadingApps.compatibleWith(this, document, mime)
        val mihon = BookFormat.fromName(book.file.name) == BookFormat.CBZ &&
            packageManager.getLaunchIntentForPackage(ReadingApps.MIHON_PACKAGE) != null
        if (readers.isEmpty() && !mihon) {
            finishResume(R.string.reader_external_unavailable)
            return
        }

        val options = readers.map(ReadingApps.Reader::name).toMutableList()
        if (mihon) options.add(getString(R.string.mihon_export))
        AlertDialog.Builder(this)
            .setTitle(R.string.book_open_with)
            .setItems(options.toTypedArray()) { _, position ->
                if (position == readers.size) {
                    exportToMihon(book)
                    return@setItems
                }
                val reader = readers[position]
                if (reader.component.packageName == NeoReader.PACKAGE_NAME) {
                    launch(document, mime)
                } else {
                    val result = ReadingApps.launch(this, document, reader)
                    if (result == R.string.reader_external_requested) {
                        rememberReader(reader.component.packageName)
                        changeLibrary { store.rememberOpened(document) }
                    }
                    finishResume(result)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    @Suppress("DEPRECATION")
    private fun exportToMihon(book: Book) {
        AlertDialog.Builder(this)
            .setTitle(R.string.mihon_export)
            .setMessage(R.string.mihon_export_folder)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.mihon_select_folder) { _, _ ->
                val picker = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                try {
                    pendingMihonComic = MihonComic.from(book)
                    startActivityForResult(picker, PICK_MIHON_FOLDER)
                } catch (_: ActivityNotFoundException) {
                    pendingMihonComic = null
                    Toast.makeText(this, R.string.picker_unavailable, Toast.LENGTH_LONG).show()
                }
            }.show()
    }

    private fun finishMihonExport(result: Intent?) {
        val comic = pendingMihonComic
        pendingMihonComic = null
        val folder = result?.data ?: return
        if (comic == null || result.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION == 0) {
            Toast.makeText(this, R.string.mihon_export_failed, Toast.LENGTH_LONG).show()
            return
        }
        libraryWorker.execute {
            val message = try {
                if (comic.copyTo(contentResolver, imports, folder)) R.string.mihon_export_done
                else R.string.mihon_export_exists
            } catch (_: IOException) {
                R.string.mihon_export_failed
            } catch (_: RuntimeException) {
                R.string.mihon_export_failed
            }
            runOnUiThread {
                if (!isDestroyed) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun createReadingList(name: String) = changeLibrary {
        if (!store.createList(name)) {
            runOnUiThread { Toast.makeText(this, R.string.collection_exists, Toast.LENGTH_SHORT).show() }
        }
    }

    private fun deleteReadingList(list: ReadingList) = changeLibrary { store.deleteList(list.id) }

    private fun changeLibrary(onComplete: () -> Unit = {}, change: () -> Unit) {
        val folder = indexedFolder ?: return
        libraryWorker.execute {
            try {
                change()
                val updated = store.snapshot(folder)
                runOnUiThread {
                    if (isDestroyed || folder != indexedFolder) return@runOnUiThread
                    snapshot = updated
                    renderSnapshot()
                    onComplete()
                }
            } catch (_: RuntimeException) {
                runOnUiThread {
                    if (!isDestroyed) Toast.makeText(this, R.string.library_save_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun launch(document: Uri, mime: String): Int {
        val result = NeoReader.launch(this, document, mime)
        if (result == R.string.reader_request_sent) {
            rememberReader(NeoReader.PACKAGE_NAME)
            changeLibrary { store.rememberOpened(document) }
        }
        finishResume(result)
        return result
    }

    private fun refreshVisibleReader() {
        val request = ++readerRefresh
        val eligible = resumeReaders
        if (visibleReader !in eligible) updateVisibleReader(null)
        if (eligible.isEmpty()) return
        readerWorker.execute {
            val reader = readerHistory.latest(eligible)
            val current = if (ReadingApps.isKoReader(reader)) {
                settings.folder?.let(koReaderBook::currentBook)
            } else null
            runOnUiThread {
                if (!isDestroyed && request == readerRefresh) updateVisibleReader(reader, current)
            }
        }
    }

    private fun updateVisibleReader(packageName: String?, book: KoReaderBook.Current? = null) {
        val external = packageName?.takeIf { it in resumeReaders && it != NeoReader.PACKAGE_NAME }
        val current = book.takeIf { ReadingApps.isKoReader(external) }
        if (visibleReader == external && koReaderCurrent == current) return
        visibleReader = external
        koReaderCurrent = current
        if (screen == Screen.READING) show(Screen.READING)
    }

    private fun rememberReader(packageName: String) {
        if (packageName !in resumeReaders) return
        readerHistory.remember(packageName)
        readerRefresh++
        updateVisibleReader(packageName, koReaderCurrent.takeIf { visibleReader == packageName })
    }

    private fun openReaderApp(packageName: String) {
        cancelResume()
        reopenReaderApp(packageName)
    }

    private fun reopenReaderApp(packageName: String) {
        if (packageName !in resumeReaders) return
        val result = ReadingApps.reopen(this, packageName)
        if (result == R.string.reader_external_requested) rememberReader(packageName)
        finishResume(result)
    }

    private fun canResumeLocalBook(): Boolean =
        !settings.useLastReader || NeoReader.PACKAGE_NAME in resumeReaders

    private fun scheduleResume() {
        if (!canOpen() || cancel.visibility == View.VISIBLE || !settings.hasPendingBoot ||
            (settings.useLastReader && resumeReaders.isEmpty())) return
        val delay = display.resumeDelay
        setBusy(resources.getQuantityString(R.plurals.resume_countdown_seconds, delay, delay))
        handler.postDelayed(startLookup, delay * 1000L)
    }

    private fun openLatest() {
        if (!canOpen()) {
            clearResume()
            return
        }
        val folder = settings.folder
        val useLastReader = settings.useLastReader
        val eligible = resumeReaders
        val allowLocalBook = canResumeLocalBook()
        val cancellation = CancellationSignal()
        lookup = cancellation
        setBusy(getString(if (useLastReader) R.string.resume_reader_checking else R.string.resume_checking))
        readerWorker.execute {
            val lastReader = readerHistory.latest(eligible)
            if (lastReader != null && lastReader != NeoReader.PACKAGE_NAME) {
                completeLookup(cancellation) { reopenReaderApp(lastReader) }
                return@execute
            }
            val result = try {
                when {
                    !allowLocalBook -> LatestBook.Result.Unavailable(R.string.resume_no_selected_reader)
                    folder == null -> LatestBook.Result.Unavailable(R.string.resume_folder_required)
                    else -> LatestBook.find(applicationContext, folder, cancellation)
                }
            } catch (_: OperationCanceledException) {
                return@execute
            }
            completeLookup(cancellation) {
                when (result) {
                    is LatestBook.Result.Found -> launch(result.uri, result.mimeType)
                    is LatestBook.Result.Unavailable -> finishResume(result.message)
                }
            }
        }
    }

    private fun completeLookup(cancellation: CancellationSignal, open: () -> Unit) {
        runOnUiThread {
            if (lookup !== cancellation || isDestroyed || isFinishing) return@runOnUiThread
            lookup = null
            if (canOpen() && settings.claimBoot()) open() else finishResume(R.string.resume_cancelled)
        }
    }

    private fun canOpen(): Boolean =
        hasWindowFocus() && !getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private fun cancelResume() {
        if (cancel.visibility == View.VISIBLE) settings.claimBoot()
        clearResume()
    }

    private fun clearResume() {
        handler.removeCallbacks(startLookup)
        lookup?.cancel()
        lookup = null
        if (cancel.visibility == View.VISIBLE) finishResume(R.string.resume_cancelled)
    }

    private fun setBusy(message: String) {
        status.text = message
        status.visibility = View.VISIBLE
        cancel.visibility = View.VISIBLE
    }

    private fun finishResume(message: Int) {
        status.setText(message)
        val opened = message == R.string.reader_request_sent || message == R.string.reader_external_requested
        status.visibility = if (opened) View.GONE else View.VISIBLE
        cancel.visibility = View.GONE
    }

    private enum class Screen(val button: Int) {
        READING(R.id.nav_reading), LIBRARY(R.id.nav_library), COLLECTIONS(R.id.nav_collections), APPS(R.id.nav_apps),
        STATISTICS(R.id.nav_statistics),
    }

    private enum class ImportMode(val label: Int, val catalogSource: CatalogSource? = null) {
        CALIBRE(R.string.import_calibre, CatalogSource.CALIBRE),
        WIFI(R.string.import_wifi),
        BOOKORBIT(R.string.import_bookorbit, CatalogSource.BOOKORBIT),
        KOMGA(R.string.import_komga, CatalogSource.KOMGA),
    }

    private companion object {
        const val EINK_TAB_SETTLE_MS = 120L
        const val PICK_IMPORT_FOLDER = 20
        const val PICK_ANNOTATION_EXPORT = 21
        const val STATE_EXPORT = "pendingAnnotationExport"
        const val STATE_IMPORT = "pendingImport"
        const val STATE_MIHON_COMIC = "pendingMihonComic"
        const val PICK_MIHON_FOLDER = 190
        const val STATE_SEARCH = "search"
        const val STATE_COLLECTION_MODE = "collectionMode"
        const val STATE_STATS_PERIOD = "statisticsPeriod"
        const val STATE_STATS_DAY = "statisticsDay"
        const val STATE_SCREEN = "screen"
    }
}
