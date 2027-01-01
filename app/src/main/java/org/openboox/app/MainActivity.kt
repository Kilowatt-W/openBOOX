package org.openboox.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.openboox.app.boox.BooxDiagnostics
import org.openboox.app.boox.NeoReader
import org.openboox.app.reader.KindleBookWidget
import org.openboox.app.reader.KoReaderBook
import org.openboox.app.reader.ReaderHistory
import org.openboox.app.reader.ReadingApps
import org.openboox.app.resume.BookFolder
import org.openboox.app.resume.ResumeSettings
import org.openboox.app.update.UpdateUi
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newFixedThreadPool(2)
    private var diagnosticsCancellation: CancellationSignal? = null
    private var report: String? = null
    private var readerStatus: Int? = null
    private val resumeSettings by lazy { ResumeSettings(this) }
    private val readerHistory by lazy { ReaderHistory(applicationContext) }
    private val kindleWidget by lazy { KindleBookWidget(this) }
    private val koReaderBook by lazy { KoReaderBook(this) }
    private val display by lazy { DisplaySettings(this) }
    private val updates by lazy {
        UpdateUi(this) { message ->
            findViewById<TextView>(R.id.update_status).apply {
                visibility = if (message == 0) View.GONE else View.VISIBLE
                if (message != 0) setText(message)
            }
        }
    }
    private lateinit var autoResume: Switch
    private lateinit var useLastReader: Switch
    private lateinit var readerSelection: Button
    private lateinit var usageStatus: TextView
    private lateinit var usageAccess: Button

    private lateinit var runDiagnostics: Button
    private lateinit var diagnosticResult: TextView
    private lateinit var shareReport: Button
    private lateinit var pickBook: Button
    private lateinit var readerResult: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(display.theme.style)
        display.font.overlay?.let { theme.applyStyle(it, true) }
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applySystemInsets(findViewById(R.id.screen))
        findViewById<View>(R.id.close_settings).setOnClickListener { finish() }

        runDiagnostics = findViewById(R.id.run_diagnostics)
        diagnosticResult = findViewById(R.id.diagnostic_result)
        shareReport = findViewById(R.id.share_report)
        pickBook = findViewById(R.id.pick_book)
        readerResult = findViewById(R.id.reader_result)

        runDiagnostics.setOnClickListener { diagnose() }
        shareReport.setOnClickListener { report?.let(::share) }
        pickBook.setOnClickListener { selectBook() }

        autoResume = findViewById(R.id.auto_resume)
        autoResume.setOnCheckedChangeListener { _, enabled ->
            if (enabled != resumeSettings.enabled && !resumeSettings.setEnabled(enabled)) {
                Toast.makeText(this, R.string.resume_boot_unknown, Toast.LENGTH_LONG).show()
                updateResumeSettings()
            }
        }
        findViewById<Button>(R.id.choose_book_folder).setOnClickListener { chooseBookFolder() }
        findViewById<Button>(R.id.choose_start_app).setOnClickListener { openHomeSettings() }
        useLastReader = findViewById(R.id.resume_use_last_reader)
        readerSelection = findViewById(R.id.resume_reader_selection)
        readerSelection.setOnClickListener { chooseReaders() }
        usageStatus = findViewById(R.id.resume_usage_status)
        usageAccess = findViewById(R.id.resume_usage_access)
        useLastReader.setOnCheckedChangeListener { _, checked ->
            if (checked != resumeSettings.useLastReader) {
                resumeSettings.useLastReader = checked
                updateResumeSettings()
            }
        }
        usageAccess.setOnClickListener { openUsageAccess() }
        findViewById<Button>(R.id.koreader_book_setting).setOnClickListener { configureKoReaderBook() }
        findViewById<Button>(R.id.update_check).setOnClickListener { updates.check() }
        findViewById<Switch>(R.id.update_auto).apply {
            isChecked = updates.autoCheck
            setOnCheckedChangeListener { _, checked -> updates.autoCheck = checked }
        }
        showDisplaySettings()
        updateKindleSetting()

        savedInstanceState?.getString(STATE_REPORT)?.let(::showReport)
        savedInstanceState?.getInt(STATE_READER_STATUS)?.takeIf { it != 0 }?.let(::showReaderStatus)
    }

    private fun showDisplaySettings() {
        val fields = findViewById<LinearLayout>(R.id.display_settings)
        fields.addView(label(getString(R.string.theme_label)))
        fields.addView(options(AppTheme.entries.map { getString(it.label) }, display.theme.ordinal) { selected ->
            val theme = AppTheme.entries[selected]
            if (theme != display.theme) {
                display.theme = theme
                recreate()
            }
        })
        fields.addView(label(getString(R.string.app_font_label)))
        fields.addView(options(AppFont.entries.map { getString(it.label) }, display.font.ordinal) { selected ->
            val font = AppFont.entries[selected]
            if (font != display.font) {
                display.font = font
                recreate()
            }
        })
        fields.addView(label(getString(R.string.start_tab)))
        val tabs = listOf(getString(R.string.nav_reading), getString(R.string.nav_library))
        fields.addView(options(tabs, if (display.libraryOnStart) 1 else 0) { selected ->
            display.libraryOnStart = selected == 1
        })
        fields.addView(label(getString(R.string.reading_list_setting)))
        fields.addView(options(StartBookList.entries.map { getString(it.label) },
            display.startBookList.ordinal) { selected ->
            display.startBookList = StartBookList.entries[selected]
        })
        fields.addView(label(getString(R.string.start_delay)))
        val delays = DisplaySettings.DELAYS
        fields.addView(options(delays.map { resources.getQuantityString(R.plurals.start_delay_seconds, it, it) }, delays.indexOf(display.resumeDelay)) {
            display.resumeDelay = delays[it]
        })
    }

    override fun onResume() {
        super.onResume()
        updateResumeSettings()
        updateKindleSetting()
        updates.onResume()
    }

    override fun onPause() {
        updates.onPause()
        super.onPause()
    }

    private fun updateKindleSetting() {
        val toggle = findViewById<Switch>(R.id.setting_kindle_cover)
        toggle.setOnCheckedChangeListener(null)
        toggle.isChecked = kindleWidget.isBound
        toggle.visibility = if (toggle.isChecked || kindleWidget.available) View.VISIBLE else View.GONE
        toggle.setOnCheckedChangeListener { _, show ->
            if (show) kindleWidget.add() else kindleWidget.remove()
            updateKindleSetting()
        }
    }

    private fun updateResumeSettings() {
        val folder = resumeSettings.folder
        findViewById<Button>(R.id.koreader_book_setting).setText(
            if (koReaderBook.isLinked) R.string.koreader_book_linked else R.string.koreader_book_setup,
        )
        autoResume.isEnabled = folder != null || resumeSettings.useLastReader || resumeSettings.enabled
        autoResume.isChecked = resumeSettings.enabled
        useLastReader.isChecked = resumeSettings.useLastReader
        readerSelection.visibility = if (resumeSettings.useLastReader) View.VISIBLE else View.GONE
        if (resumeSettings.useLastReader) {
            val hasAccess = readerHistory.hasUsageAccess
            usageStatus.setText(if (hasAccess) R.string.resume_usage_allowed else R.string.resume_usage_optional)
            usageStatus.visibility = View.VISIBLE
            usageAccess.visibility = if (hasAccess) View.GONE else View.VISIBLE
        } else {
            usageStatus.visibility = View.GONE
            usageAccess.visibility = View.GONE
        }
        val folderStatus = findViewById<TextView>(R.id.book_folder_status)
        folderStatus.text = if (folder == null) {
            getString(R.string.resume_folder_required)
        } else {
            getString(R.string.resume_folder_selected, BookFolder.name(folder))
        }
        findViewById<TextView>(R.id.start_app_status).setText(
            if (resumeSettings.isDefaultHome) R.string.resume_home_selected else R.string.resume_home_required,
        )
    }

    private fun chooseReaders() {
        val readers = ReadingApps.installedReaders(this)
        val configured = resumeSettings.selectedReaderPackages ?: ReadingApps.defaultPackages
        val selected = readers.mapNotNull { it.packageName.takeIf(configured::contains) }.toMutableSet()
        AlertDialog.Builder(this).setTitle(R.string.resume_reader_selection)
            .setMultiChoiceItems(readers.map(ReadingApps.InstalledReader::name).toTypedArray(),
                readers.map { it.packageName in selected }.toBooleanArray()) { _, position, checked ->
                val packageName = readers[position].packageName
                if (checked) selected.add(packageName) else selected.remove(packageName)
            }
            .setNeutralButton(R.string.resume_reader_defaults) { _, _ ->
                resumeSettings.selectedReaderPackages = null
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.resume_reader_save) { _, _ ->
                resumeSettings.selectedReaderPackages = selected
            }
            .show()
    }

    @Suppress("DEPRECATION")
    private fun configureKoReaderBook() {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.koreader_book_setup)
            .setMessage(R.string.koreader_book_explanation)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.koreader_book_choose) { _, _ ->
                try {
                    startActivityForResult(koReaderBook.picker(), PICK_KOREADER_SETTINGS)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.picker_unavailable, Toast.LENGTH_LONG).show()
                }
            }
        if (koReaderBook.isLinked) {
            dialog.setNeutralButton(R.string.koreader_book_unlink) { _, _ ->
                koReaderBook.unlink()
                updateResumeSettings()
            }
        }
        dialog.show()
    }

    @Suppress("DEPRECATION")
    private fun chooseBookFolder() {
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        try {
            startActivityForResult(picker, PICK_FOLDER)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_REPORT, report)
        readerStatus?.let { outState.putInt(STATE_READER_STATUS, it) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        diagnosticsCancellation?.cancel()
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun diagnose() {
        report = null
        runDiagnostics.isEnabled = false
        shareReport.visibility = View.GONE
        diagnosticResult.setText(R.string.diagnostics_running)
        diagnosticResult.visibility = View.VISIBLE
        val cancellation = CancellationSignal()
        diagnosticsCancellation = cancellation

        worker.execute {
            val result = try {
                BooxDiagnostics(applicationContext).run(cancellation)
            } catch (_: OperationCanceledException) {
                return@execute
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                diagnosticsCancellation = null
                runDiagnostics.isEnabled = true
                showReport(result)
            }
        }
    }

    private fun showReport(text: String) {
        report = text
        diagnosticResult.text = text
        diagnosticResult.visibility = View.VISIBLE
        shareReport.visibility = View.VISIBLE
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(Intent.createChooser(send, getText(R.string.share_report)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.share_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun selectBook() {
        try {
            startActivityForResult(NeoReader.documentPicker(), PICK_DOCUMENT)
        } catch (_: ActivityNotFoundException) {
            showReaderStatus(R.string.picker_unavailable)
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (kindleWidget.handleActivityResult(requestCode, resultCode, data)) {
            updateKindleSetting()
            return
        }
        if (resultCode != RESULT_OK) return
        if (requestCode == PICK_FOLDER) {
            val tree = data?.data
            if (tree == null || !resumeSettings.saveFolder(tree, data.flags)) {
                Toast.makeText(this, R.string.resume_folder_invalid, Toast.LENGTH_LONG).show()
            }
            updateResumeSettings()
            return
        }
        if (requestCode == PICK_KOREADER_SETTINGS) {
            val document = data?.data
            if (document == null || !koReaderBook.link(document)) {
                Toast.makeText(this, R.string.koreader_book_invalid, Toast.LENGTH_LONG).show()
            }
            updateResumeSettings()
            return
        }
        if (requestCode != PICK_DOCUMENT) return

        val document = data?.data
        if (document == null) {
            showReaderStatus(R.string.reader_invalid_file)
            return
        }
        inspectDocument(document)
    }

    private fun inspectDocument(document: Uri) {
        pickBook.isEnabled = false
        readerStatus = null
        readerResult.setText(R.string.reader_checking_file)
        readerResult.visibility = View.VISIBLE
        worker.execute {
            val mimeType = try {
                NeoReader.documentMimeType(contentResolver, document)
            } catch (_: RuntimeException) {
                runOnUiThread { finishReaderTest(R.string.reader_file_error) }
                return@execute
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                val result = if (mimeType == null) {
                    R.string.reader_invalid_file
                } else {
                    NeoReader.launch(this, document, mimeType)
                }
                finishReaderTest(result)
            }
        }
    }

    private fun finishReaderTest(status: Int) {
        if (isDestroyed || isFinishing) return
        pickBook.isEnabled = true
        showReaderStatus(status)
    }

    private fun showReaderStatus(status: Int) {
        readerStatus = status
        readerResult.setText(status)
        readerResult.visibility = View.VISIBLE
    }

    private companion object {
        const val PICK_DOCUMENT = 1
        const val PICK_FOLDER = 2
        const val PICK_KOREADER_SETTINGS = 3
        const val STATE_REPORT = "report"
        const val STATE_READER_STATUS = "readerStatus"
    }
}
