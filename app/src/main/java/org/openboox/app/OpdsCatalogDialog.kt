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
import org.openboox.app.transfer.OpdsBookImport
import org.openboox.app.transfer.OpdsCatalog
import java.net.URI
import java.util.concurrent.Executors

internal enum class CatalogSource(
    val label: Int,
    val urlHint: Int,
    val userHint: Int,
    val directory: String,
    val preferences: String,
    val defaultPath: String,
    val defaultScheme: String,
) {
    CALIBRE(R.string.import_calibre, R.string.import_calibre_url, R.string.import_calibre_user,
        "Calibre", "calibre_catalog", "/opds", "http"),
    BOOKORBIT(R.string.import_bookorbit, R.string.import_bookorbit_url, R.string.import_bookorbit_user,
        "BookOrbit", "bookorbit_catalog", "/api/v1/opds", "https"),
    KOMGA(R.string.import_komga, R.string.import_komga_url, R.string.import_komga_user,
        "Komga", "komga_catalog", "/opds/v2/catalog", "https"),
}

internal class OpdsCatalogDialog(
    private val activity: Activity,
    private val folder: Uri,
    imports: LibraryImports,
    private val source: CatalogSource,
    private val imported: () -> Unit,
) {
    private val bookImport = OpdsBookImport(activity.applicationContext, imports, folder, source.directory)
    private val preferences = activity.getSharedPreferences(source.preferences, 0)
    private val worker = Executors.newSingleThreadExecutor()
    private var dialog: AlertDialog? = null
    private var formatPicker: AlertDialog? = null
    private var closed = false
    private var busy = false
    private val history = ArrayDeque<OpdsCatalog.Page>()
    private lateinit var client: OpdsCatalog
    private lateinit var body: LinearLayout
    private lateinit var message: android.widget.TextView

    fun show() {
        val address = field(source.urlHint, InputType.TYPE_TEXT_VARIATION_URI).apply {
            setText(preferences.getString("url", ""))
        }
        val user = field(source.userHint)
        val password = field(R.string.import_catalog_password, InputType.TYPE_TEXT_VARIATION_PASSWORD)
        body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(activity.dp(18), 0, activity.dp(18), activity.dp(12))
        }
        message = activity.label("")
        val connect = activity.action(activity.getString(R.string.import_connect)) {
            val root = runCatching { OpdsCatalog.address(address.text.toString(), source.defaultPath, source.defaultScheme) }.getOrNull()
            if (root == null) {
                message.setText(R.string.import_catalog_invalid)
            } else if (user.text.isNotBlank() && root.scheme != "https") {
                message.setText(R.string.import_catalog_https)
            } else {
                client = OpdsCatalog(root, user.text.toString().trim(), password.text.toString())
                preferences.edit().putString("url", root.toString()).apply()
                load(root)
            }
        }
        listOf(address, user, password, connect, message).forEach(body::addView)
        dialog = AlertDialog.Builder(activity).setTitle(source.label).setView(body)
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

    private fun load(url: URI, remember: OpdsCatalog.Page? = null) {
        run(R.string.import_catalog_busy, R.string.import_catalog_failed, { client.page(url) }) { page ->
            if (remember != null) history.addLast(remember)
            showPage(page)
        }
    }

    private fun showPage(page: OpdsCatalog.Page) {
        body.removeAllViews()
        dialog?.setTitle(page.title.ifBlank { activity.getString(source.label) })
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
                val info = entry.info
                val series = info.seriesNumber?.let {
                    activity.getString(R.string.book_series_number, info.series, it.toString().removeSuffix(".0"))
                } ?: info.series
                listOf(info.title, info.author, series).filter(String::isNotBlank).joinToString(" · ")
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

    private fun chooseFormat(page: OpdsCatalog.Page, entry: OpdsCatalog.Entry) {
        val choices = entry.sources.distinctBy(OpdsCatalog.Source::extension)
        formatPicker = AlertDialog.Builder(activity).setTitle(R.string.import_book)
            .setItems(choices.map { it.extension.uppercase() }.toTypedArray()) { _, position ->
                run(R.string.import_book_busy, R.string.import_book_failed, {
                    importBook(page, entry, choices[position])
                }, message::setText)
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun importBook(page: OpdsCatalog.Page, entry: OpdsCatalog.Entry, format: OpdsCatalog.Source): Int {
        val result = bookImport.save(client, page, entry, format)
        if (result != OpdsBookImport.Result.EXISTS) activity.runOnUiThread { imported() }
        return when (result) {
            OpdsBookImport.Result.SAVED -> R.string.import_book_done
            OpdsBookImport.Result.EXISTS -> R.string.import_book_exists
            OpdsBookImport.Result.COVER_UNAVAILABLE -> R.string.import_book_cover_failed
            OpdsBookImport.Result.METADATA_UNAVAILABLE -> R.string.import_book_metadata_failed
        }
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
                    message.setText(if (error is OpdsCatalog.LoginRequired) R.string.import_catalog_auth else failure)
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
