package org.openboox.app.reader

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.openboox.app.resume.ResumeSettings
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReaderSelectionTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun remembersEachAppAndUsesOnlyTheEligiblePackages() {
        context.getSharedPreferences("reader_history", Context.MODE_PRIVATE).edit()
            .putString("last_reader_package", "legacy.reader")
            .putLong("last_reader_time", 1)
            .apply()
        val history = ReaderHistory(context)
        history.remember("custom.reader")

        assertEquals("custom.reader", history.latest(setOf("legacy.reader", "custom.reader")))
        assertEquals("legacy.reader", history.latest(setOf("legacy.reader")))
        assertNull(history.latest(setOf("another.reader")))
        assertNull(history.latest(emptySet()))
    }

    @Test
    fun explicitlyEmptySelectionSurvivesReopeningSettings() {
        val settings = ResumeSettings(context)
        assertNull(settings.selectedReaderPackages)
        settings.selectedReaderPackages = emptySet()
        assertEquals(emptySet<String>(), ResumeSettings(context).selectedReaderPackages)
        settings.selectedReaderPackages = setOf("custom.reader")
        assertEquals(setOf("custom.reader"), ResumeSettings(context).selectedReaderPackages)
    }
}
