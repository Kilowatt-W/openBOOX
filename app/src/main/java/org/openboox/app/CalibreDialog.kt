package org.openboox.app

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import org.openboox.app.library.LibraryImports
import org.openboox.app.library.LibraryStore
import org.openboox.app.transfer.CalibreCatalog
import java.net.URI
import java.util.concurrent.Executors

internal class CalibreDialog(
    private val activity: Activity,
    private val folder: Uri,
    private val imports: LibraryImports,
    private val imported: () -> Unit,
) {
    private val preferences = activity.getSharedPreferences("calibre_catalog", 0)
    private val worker = Executors.newSingleThreadExecutor()
    private var dialog: AlertDialog? = null
    private var formatPicker: AlertDialog? = null
    private var closed = false
    private var busy = false
    private val history = ArrayDeque<CalibreCatalog.Page>()
    private lateinit var client: CalibreCatalog
    private lateinit var body: LinearLayout
    private lateinit var message: android.widget.TextView

    fun show() {
        val address = field(R.string.import_calibre_url, InputType.TYPE_TEXT_VARIATION_URI).apply {
            setText(preferences.getString("url", ""))
        }
        val user = field(R.string.import_calibre_user)
        val password = field(R.string.import_calibre_password, InputType.TYPE_TEXT_VARIATION_PASSWORD)
        body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(activity.dp(18), 0, activity.dp(18), activity.dp(12))
        }
        message = activity.label("")
        val connect = activity.action(activity.getString(R.string.import_connect)) {
            val root = runCatching { CalibreCatalog.address(address.text.toString()) }.getOrNull()
            if (root == null) {
                message.setText(R.string.import_catalog_invalid)
            } else if (user.text.isNotBlank() && root.scheme != "https") {
                message.setText(R.string.import_calibre_https)
            } else {
                client = CalibreCatalog(root, user.text.toString().trim(), password.text.toString())
                preferences.edit().putString("url", root.toString()).apply()
                load(root)
            }
        }
        listOf(address, user, password, connect, message).forEach(body::addView)
        dialog = AlertDialog.Builder(activity).setTitle(R.string.import_calibre).setView(body)
            .setNegativeButton(android.R.string.cancel, null).create().apply {
                setOnDismissListener { close() }
                show()
            }
    }

    fun close() {
        if (closed) return
        closed = true
        worker.shutdownNow()
        formatPicker?.dismiss()
        dialog?.dismiss()
    }

    private fun load(url: URI, remember: CalibreCatalog.Page? = null) {
        run(R.string.import_catalog_busy, R.string.import_catalog_failed, { client.page(url) }) { page ->
            if (remember != null) history.addLast(remember)
            showPage(page)
        }
    }

    private fun showPage(page: CalibreCatalog.Page) {
        body.removeAllViews()
        dialog?.setTitle(page.title.ifBlank { activity.getString(R.string.import_calibre) })
        if (history.isNotEmpty()) body.addView(activity.action(activity.getString(R.string.import_catalog_back)) {
            if (!busy) showPage(history.removeLast())
        })
        if (page.search != null) {
            val query = field(R.string.import_catalog_search)
            val row = LinearLayout(activity)
            row.addView(query, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(activity.action(activity.getString(R.string.import_catalog_go)) {
                if (query.text.isNotBlank()) follow(R.string.import_catalog_failed) {
                    client.search(page, query.text.toString().trim())?.let { load(it, page) }
                }
            })
            body.addView(row)
        }
        val list = ListView(activity).apply {
            adapter = ArrayAdapter(activity, android.R.layout.simple_list_item_1, page.entries.map { entry ->
                listOf(entry.info.title, entry.info.author, entry.info.series).filter(String::isNotBlank).joinToString(" · ")
            })
            setOnItemClickListener { _, _, position, _ ->
                if (!busy) {
                    val entry = page.entries[position]
                    if (entry.sources.isNotEmpty()) chooseFormat(page, entry)
                    else entry.navigate?.let { href -> follow(R.string.import_catalog_failed) { load(client.follow(page, href), page) } }
                }
            }
        }
        if (page.entries.isNotEmpty()) body.addView(list, LinearLayout.LayoutParams(-1, activity.dp(275)))
        page.next?.let { href ->
            body.addView(activity.action(activity.getString(R.string.import_catalog_next)) {
                follow(R.string.import_catalog_failed) { load(client.follow(page, href), page) }
            })
        }
        message = activity.label(if (page.entries.isEmpty()) activity.getString(R.string.import_catalog_empty) else "")
        body.addView(message)
    }

    private fun chooseFormat(page: CalibreCatalog.Page, entry: CalibreCatalog.Entry) {
        val choices = entry.sources.distinctBy(CalibreCatalog.Source::extension)
        formatPicker = AlertDialog.Builder(activity).setTitle(R.string.import_book)
            .setItems(choices.map { it.extension.uppercase() }.toTypedArray()) { _, position ->
                val source = choices[position]
                val info = entry.info
                val author = LibraryImports.filename(info.author, "Calibre")
                val filename = LibraryImports.filename(info.title, "Buch") + "." + source.extension
                run(R.string.import_book_busy, R.string.import_book_failed, {
                    val uri = client.download(page, source) { stream, size ->
                        imports.save(folder, listOf("Calibre", author, filename), stream, size)
                    }
                    if (uri == null) {
                        R.string.import_book_exists
                    } else {
                        val saved = runCatching {
                            LibraryStore(activity.applicationContext).use { it.saveImportMetadata(folder, uri, info) }
                        }.isSuccess
                        activity.runOnUiThread { imported() }
                        if (saved) R.string.import_book_done else R.string.import_book_metadata_failed
                    }
                }, message::setText)
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun <T> run(status: Int, failure: Int, job: () -> T, done: (T) -> Unit) {
        if (busy || closed) return
        busy = true
        message.setText(status)
        worker.execute {
            val result = runCatching(job)
            activity.runOnUiThread {
                if (closed || activity.isDestroyed) return@runOnUiThread
                busy = false
                result.fold(done) { error ->
                    message.setText(if (error is CalibreCatalog.LoginRequired) R.string.import_catalog_auth else failure)
                }
            }
        }
    }

    private fun follow(failure: Int, action: () -> Unit) {
        if (!busy && runCatching(action).isFailure) message.setText(failure)
    }

    private fun field(hint: Int, variation: Int = 0) = EditText(activity).apply {
        setHint(hint)
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT or variation
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }
}
