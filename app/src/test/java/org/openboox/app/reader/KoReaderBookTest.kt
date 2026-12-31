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
}
