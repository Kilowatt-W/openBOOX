package org.openboox.app.reader

import android.app.Activity
import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast
import org.openboox.app.R

/** Keeps the external reader above an openBOOX task that we can bring back without reopening its file. */
internal class ComicReaderSession : Activity() {
    private var opened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        opened = savedInstanceState?.getBoolean("opened") == true
    }

    override fun onResume() {
        super.onResume()
        if (opened) {
            finishAndRemoveTask()
            return
        }
        opened = true
        val document = intent.data
        val mime = intent.type
        val packageName = intent.identifier
        val reader = if (document != null && mime != null) {
            ReadingApps.compatibleWith(this, document, mime)
                .firstOrNull { it.component.packageName == packageName }
        } else null
        if (document != null && reader != null) {
            try {
                startActivity(ReadingApps.viewIntent(document, reader.mime).setComponent(reader.component))
                return
            } catch (_: ActivityNotFoundException) {
                // The selected reader may have been uninstalled.
            } catch (_: SecurityException) {
                // The shared book folder may no longer be accessible.
            }
        }
        Toast.makeText(this, R.string.reader_external_unavailable, Toast.LENGTH_SHORT).show()
        finishAndRemoveTask()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("opened", opened)
        super.onSaveInstanceState(outState)
    }
}
