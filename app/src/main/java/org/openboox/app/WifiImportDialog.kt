package org.openboox.app

import android.app.Activity
import android.app.AlertDialog
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.NetworkCapabilities
import android.net.Uri
import android.view.WindowManager
import android.widget.LinearLayout
import org.openboox.app.library.LibraryImports
import org.openboox.app.transfer.WifiImportServer
import java.net.Inet4Address

internal class WifiImportDialog(
    private val activity: Activity,
    private val folder: Uri,
    private val imports: LibraryImports,
    private val refresh: () -> Unit,
) {
    private var dialog: AlertDialog? = null
    private var server: WifiImportServer? = null
    private var closed = false
    private var received = 0
    private var changed = false

    fun show() {
        val status = activity.label(activity.getString(R.string.import_wifi_starting))
        val address = activity.label("", 18f).apply { setTextIsSelectable(true) }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(activity.dp(20), 0, activity.dp(20), activity.dp(14))
            addView(activity.label(activity.getString(R.string.import_wifi_instructions)))
            addView(address)
            addView(status)
        }
        dialog = AlertDialog.Builder(activity).setTitle(R.string.import_wifi).setView(body)
            .setPositiveButton(R.string.import_wifi_end, null).create().apply {
                setOnDismissListener { close() }
                show()
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        val link = localWifi()
        val page = runCatching { activity.assets.open("wifi_import.html").use { it.readBytes() } }.getOrNull()
        if (link == null || page == null) {
            status.setText(R.string.import_wifi_failed)
            return
        }
        server = WifiImportServer(link.address as Inet4Address, link.prefixLength, page, { parts, input, length ->
            imports.save(folder, parts, input, length) != null
        }, imported = {
            activity.runOnUiThread {
                received++
                changed = true
                if (closed) {
                    refreshIfChanged()
                } else {
                    status.text = activity.resources.getQuantityString(R.plurals.import_wifi_received, received, received)
                }
            }
        }, batchDone = {
            activity.runOnUiThread { refreshIfChanged() }
        }).also {
            it.start({ url ->
                activity.runOnUiThread {
                    if (!closed) {
                        address.text = url
                        status.text = ""
                    }
                }
            }, {
                activity.runOnUiThread { if (!closed) status.setText(R.string.import_wifi_failed) }
            })
        }
    }

    fun close() {
        if (closed) return
        closed = true
        server?.close()
        dialog?.dismiss()
        refreshIfChanged()
    }

    private fun refreshIfChanged() {
        if (!changed) return
        changed = false
        refresh()
    }

    @Suppress("DEPRECATION")
    private fun localWifi(): LinkAddress? {
        val manager = activity.getSystemService(ConnectivityManager::class.java)
        val candidates = (listOfNotNull(manager.activeNetwork) + manager.allNetworks).distinct()
        return candidates.asSequence()
            .filter { manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
            .flatMap { manager.getLinkProperties(it)?.linkAddresses.orEmpty().asSequence() }
            .firstOrNull {
                val address = it.address
                address is Inet4Address && (address.isSiteLocalAddress || address.isLinkLocalAddress)
            }
    }
}
