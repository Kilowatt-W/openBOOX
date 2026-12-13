package org.openboox.app

import android.content.Context

internal class DisplaySettings(context: Context) {
    private val storage = context.getSharedPreferences("display_settings", Context.MODE_PRIVATE)

    var theme: Int
        get() = storage.getInt("theme", 0).coerceIn(0, 3)
        set(value) { storage.edit().putInt("theme", value).apply() }

    val style: Int
        get() = when (theme) {
            1 -> R.style.Theme_OpenBoox_Paper
            2 -> R.style.Theme_OpenBoox_Contrast
            3 -> R.style.Theme_OpenBoox_Warm
            else -> R.style.Theme_OpenBoox
        }

    var libraryOnStart: Boolean
        get() = storage.getBoolean("library_on_start", false)
        set(value) { storage.edit().putBoolean("library_on_start", value).apply() }

    var resumeDelay: Int
        get() = storage.getInt("resume_delay", 3).takeIf { it in DELAYS } ?: 3
        set(value) { storage.edit().putInt("resume_delay", value).apply() }

    companion object {
        val DELAYS = listOf(3, 5, 10, 15)
    }
}
