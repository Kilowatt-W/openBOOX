package org.openboox.app.library

internal enum class BookFormat(val extension: String, val mime: String, val readerMime: String = mime) {
    EPUB("epub", "application/epub+zip"),
    PDF("pdf", "application/pdf"),
    CBZ("cbz", "application/vnd.comicbook+zip", "application/x-cbz"),
    CBR("cbr", "application/vnd.comicbook-rar", "application/x-cbr");

    val androidMimeTypes: List<String>
        get() = listOf(mime, readerMime).distinct()

    companion object {

        fun fromName(name: String): BookFormat? {
            val extension = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { it.extension == extension }
        }

        fun fromMime(mime: String?): BookFormat? =
            entries.firstOrNull { it.mime == mime || it.readerMime == mime }
    }
}
