package org.openboox.app.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KoReaderBookTest {
    @Test
    fun onlyReadsTheCurrentTopLevelPath() {
        val settings = """
            return {
                ["recent"] = {
                    ["lastfile"] = "/sdcard/Books/Old.epub",
                },
                ["lastfile"] = "/sdcard/Books/Über den See \"Nord\".epub",
            }
        """.trimIndent()
        assertEquals("/sdcard/Books/Über den See \"Nord\".epub", lastKoReaderPath(settings))
    }

    @Test
    fun rejectsMissingRelativeOrExecutableValues() {
        assertNull(lastKoReaderPath("return {}"))
        assertNull(lastKoReaderPath("    [\"lastfile\"] = \"Books/Example.epub\","))
        assertNull(lastKoReaderPath("    [\"lastfile\"] = os.getenv(\"BOOK\"),"))
        assertNull(lastKoReaderPath("    [\"lastfile\"] = \"/sample.epub\" .. os.getenv(\"BOOK\"),"))
    }

    @Test
    fun readsOnlyTheSavedTopLevelProgress() {
        val metadata = """
            return {
                ["annotations"] = {
                    ["percent_finished"] = 0.95,
                },
                ["percent_finished"] = 0.375,
            }
        """.trimIndent()
        assertEquals(0.375f, koReaderProgress(metadata))
        assertEquals(0f, koReaderProgress("    [\"percent_finished\"] = 0,"))
        assertEquals(1f, koReaderProgress("    [\"percent_finished\"] = 1,"))
    }

    @Test
    fun ignoresMissingAndInvalidProgress() {
        assertNull(koReaderProgress("return {}"))
        assertNull(koReaderProgress("    [\"percent_finished\"] = 1.01,"))
        assertNull(koReaderProgress("    [\"percent_finished\"] = NaN,"))
        assertNull(koReaderProgress("    [\"percent_finished\"] = 1/2,"))
    }

    @Test
    fun resolvesTheSidecarForEachDocumentExtension() {
        assertEquals("/Books/Vol. 2.sdr/metadata.epub.lua", koReaderSidecarPath("/Books/Vol. 2.epub"))
        assertEquals("/Books/Vol. 2.sdr/metadata.pdf.lua", koReaderSidecarPath("/Books/Vol. 2.pdf"))
        assertNull(koReaderSidecarPath("/Books/No extension"))
    }
}
