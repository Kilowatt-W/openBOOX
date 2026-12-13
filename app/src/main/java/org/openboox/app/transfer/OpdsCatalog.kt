package org.openboox.app.transfer

import org.json.JSONArray
import org.json.JSONObject
import org.openboox.app.library.BookFormat
import org.openboox.app.library.BookInfo
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Base64

internal class OpdsCatalog(val root: URI, user: String, password: String) {
    private val authorization = if (user.isBlank()) null else
        "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray())

    init {
        require(authorization == null || root.scheme == "https")
    }

    data class Source(val href: String, val format: BookFormat) {
        val extension: String get() = format.extension
        val mime: String get() = format.mime
    }

    data class Entry(
        val info: BookInfo,
        val navigate: String? = null,
        val sources: List<Source> = emptyList(),
        val cover: String? = null,
    )
    data class Page(val url: URI, val title: String, val entries: List<Entry>, val next: String?, val search: String?)

    class LoginRequired : IOException()

    fun page(url: URI): Page = get(url, "application/opds+json, application/atom+xml;q=0.8") { connection ->
        val bytes = connection.inputStream.use { input -> readBytes(input, MAX_FEED_BYTES) }
        if (connection.contentType.orEmpty().contains("json", ignoreCase = true) ||
            bytes.decodeToString().trimStart('\uFEFF', ' ', '\r', '\n', '\t').startsWith("{")) {
            jsonPage(url, JSONObject(bytes.decodeToString().removePrefix("\uFEFF")))
        } else {
            atomPage(url, bytes.inputStream())
        }
    }

    fun follow(page: Page, href: String): URI {
        val url = if (href.startsWith('?')) URI.create(page.url.toString().substringBefore('?') + href)
        else page.url.resolve(href)
        require(sameOrigin(url))
        return url
    }

    fun search(page: Page, query: String): URI? {
        val template = page.search ?: return null
        val term = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
        val href = template.replace("{searchTerms}", term).replace("{searchTerms?}", term)
            .replace("{?query}", "?query=$term")
        return follow(page, href)
    }

    fun <T> download(page: Page, source: Source, receive: (InputStream, Long) -> T): T =
        get(follow(page, source.href), "${source.mime}, application/octet-stream;q=0.8") { connection ->
            connection.inputStream.use { receive(it, connection.contentLengthLong) }
        }

    fun cover(page: Page, href: String): ByteArray = get(follow(page, href), "image/*") { connection ->
        connection.inputStream.use { readBytes(it, MAX_COVER_BYTES) }
    }

    private fun <T> get(url: URI, accept: String, read: (HttpURLConnection) -> T): T {
        require(sameOrigin(url))
        val connection = url.toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", accept)
            authorization?.let { connection.setRequestProperty("Authorization", it) }
            when (connection.responseCode) {
                200 -> return read(connection)
                401, 403 -> throw LoginRequired()
                else -> throw IOException("OPDS HTTP status ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun sameOrigin(url: URI): Boolean =
        url.scheme.equals(root.scheme, ignoreCase = true) && url.host.equals(root.host, ignoreCase = true) &&
            port(url) == port(root) && url.userInfo == null && url.fragment == null

    private fun port(url: URI): Int = if (url.port >= 0) url.port else if (url.scheme == "https") 443 else 80

    private fun readBytes(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return output.toByteArray()
            if (output.size() + count > limit) throw IOException("OPDS response too large")
            output.write(buffer, 0, count)
        }
    }

    companion object {
        private const val MAX_FEED_BYTES = 4 * 1024 * 1024
        private const val MAX_COVER_BYTES = 4 * 1024 * 1024
        private const val SERIES_REL = "http://opds-spec.org/sort/series"
        private const val COVER_REL = "http://opds-spec.org/image"
        private const val THUMBNAIL_REL = "http://opds-spec.org/image/thumbnail"
        private val seriesLine = Regex("""(?im)^\s*(?:series|serie|série|serie de libros)\s*:\s*(.+?)\s*\[([0-9.,]+)]\s*$""")

        private val seriesPosition = Regex("""(.+) #([+-]?[0-9]+(?:[.,][0-9]+)?(?:[eE][+-]?[0-9]+)?)""")

        fun address(raw: String, defaultPath: String, defaultScheme: String): URI {
            val text = raw.trim()
            val uri = URI.create(if ("://" in text) text else "$defaultScheme://$text").normalize()
            require(uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank() &&
                uri.userInfo == null && uri.fragment == null && uri.port in -1..65535)
            return if (uri.path.isEmpty() || uri.path == "/") {
                URI(uri.scheme, null, uri.host, uri.port, defaultPath, uri.query, null)
            } else uri
        }

        fun jsonPage(url: URI, json: JSONObject): Page {
            val metadata = json.optJSONObject("metadata") ?: throw IOException("Invalid OPDS feed")
            val entries = buildList {
                fun addSection(section: JSONObject) {
                    for (link in objects(section.optJSONArray("navigation"))) {
                        val href = link.optString("href").ifBlank { continue }
                        add(Entry(BookInfo(title = link.optString("title").ifBlank { href }), navigate = href))
                    }
                    for (publication in objects(section.optJSONArray("publications"))) {
                        val value = publication.optJSONObject("metadata") ?: continue
                        val title = value.optString("title").ifBlank { continue }
                        val sources = objects(publication.optJSONArray("links")).mapNotNull { link ->
                            link.relations().firstNotNullOfOrNull { rel ->
                                source(link.optString("href"), link.optString("type"), rel)
                            }
                        }
                        if (sources.isEmpty()) continue
                        val seriesValue = value.optJSONObject("belongsTo")?.opt("series")
                        val series = if (seriesValue is JSONArray) seriesValue.optJSONObject(0) else seriesValue as? JSONObject
                        val authors = value.opt("author")
                        val names = if (authors is JSONArray) (0 until authors.length()).mapNotNull {
                            authorName(authors.opt(it))
                        } else listOfNotNull(authorName(authors))
                        add(Entry(BookInfo(
                            title = title, author = names.joinToString(", "),
                            series = series?.optString("name").orEmpty(),
                            seriesNumber = series?.optDouble("position")?.takeIf(Double::isFinite),
                            identifier = value.optString("identifier"),
                        ), sources = sources, cover = objects(publication.optJSONArray("images"))
                            .map { it.optString("href") }.firstOrNull(String::isNotBlank)))
                    }
                }
                addSection(json)
                objects(json.optJSONArray("groups")).forEach(::addSection)
            }
            val links = objects(json.optJSONArray("links"))
            return Page(url, metadata.optString("title"), entries,
                links.find { "next" in it.relations() }?.optString("href")?.takeIf(String::isNotBlank),
                links.firstNotNullOfOrNull {
                    searchTemplate(it.optString("href"), if ("search" in it.relations()) "search" else "")
                })
        }

        fun atomPage(url: URI, input: InputStream): Page {
            val xml = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            xml.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            xml.setInput(input, null)
            if (xml.nextTag() != XmlPullParser.START_TAG || xml.name != "feed") throw IOException("Invalid OPDS feed")
            var title = ""
            var next: String? = null
            var search: String? = null
            val entries = buildList {
                xml.children {
                    when (xml.name) {
                        "title" -> title = xml.textContent()
                        "entry" -> atomEntry(xml)?.let(::add)
                        "link" -> {
                            val href = xml.attribute("href")
                            val rel = xml.attribute("rel")
                            if (rel == "next" && href.isNotBlank()) next = href
                            if (search == null) search = searchTemplate(href, rel)
                        }
                    }
                }
            }
            return Page(url, title, entries, next, search)
        }

        private fun atomEntry(xml: XmlPullParser): Entry? {
            var title = ""
            var id = ""
            var content = ""
            var seriesTitle = ""
            var cover: String? = null
            var thumbnail: String? = null
            var navigate: String? = null
            val authors = mutableListOf<String>()
            val sources = mutableListOf<Source>()
            xml.children {
                when (xml.name) {
                    "title" -> title = xml.textContent()
                    "id" -> id = xml.textContent()
                    "content" -> content = xml.textContent()
                    "author" -> xml.children {
                        if (xml.name == "name") authors.add(xml.textContent())
                    }
                    "link" -> {
                        val href = xml.attribute("href")
                        val mime = xml.attribute("type")
                        val rel = xml.attribute("rel")
                        source(href, mime, rel)?.let(sources::add)
                        when (rel) {
                            SERIES_REL -> seriesTitle = xml.attribute("title").trim()
                            COVER_REL -> cover = href.takeIf(String::isNotBlank)
                            THUMBNAIL_REL -> thumbnail = href.takeIf(String::isNotBlank)
                            else -> if (mime.startsWith("application/atom+xml") && href.isNotBlank()) navigate = href
                        }
                    }
                }
            }
            if (title.isBlank() || (navigate == null && sources.isEmpty())) return null
            val linkedPosition = seriesPosition.matchEntire(seriesTitle)
            val describedSeries = if (seriesTitle.isBlank()) seriesLine.find(content) else null
            val position = linkedPosition ?: describedSeries
            val series = position?.groupValues?.get(1) ?: seriesTitle
            val number = position
                ?.groupValues?.get(2)?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite)
            return Entry(BookInfo(title, authors.joinToString(", "), series, number, id),
                navigate, sources, thumbnail ?: cover)
        }

        private fun source(href: String, mime: String, rel: String): Source? {
            val format = BookFormat.fromMime(mime.substringBefore(';').trim()) ?: return null
            return if (href.isNotBlank() && "http://opds-spec.org/acquisition" in rel) Source(href, format) else null
        }

        private fun searchTemplate(href: String, rel: String): String? =
            href.takeIf { rel == "search" && ("{searchTerms}" in it || "{searchTerms?}" in it || "{?query}" in it) }

        private fun JSONObject.relations(): List<String> = when (val value = opt("rel")) {
            is String -> listOf(value)
            is JSONArray -> (0 until value.length()).mapNotNull { value.opt(it) as? String }
            else -> emptyList()
        }

        private fun objects(array: JSONArray?): List<JSONObject> =
            if (array == null) emptyList() else (0 until array.length()).mapNotNull(array::optJSONObject)

        private fun authorName(value: Any?): String? = when (value) {
            is String -> value
            is JSONObject -> value.optString("name").takeIf(String::isNotBlank)
            else -> null
        }

        private fun XmlPullParser.attribute(name: String): String = getAttributeValue(null, name).orEmpty()

        private inline fun XmlPullParser.children(read: () -> Unit) {
            val parentDepth = depth
            while (true) {
                when (next()) {
                    XmlPullParser.END_DOCUMENT -> throw IOException("Incomplete OPDS feed")
                    XmlPullParser.END_TAG -> if (depth == parentDepth) return
                    XmlPullParser.START_TAG -> if (depth == parentDepth + 1) read()
                }
            }
        }

        private fun XmlPullParser.textContent(): String {
            val parentDepth = depth
            return buildString {
                while (true) {
                    when (next()) {
                        XmlPullParser.END_DOCUMENT -> throw IOException("Incomplete OPDS feed")
                        XmlPullParser.END_TAG -> if (depth == parentDepth) break
                        XmlPullParser.TEXT -> append(text)
                        XmlPullParser.START_TAG -> if (name == "br" || name == "p") append('\n')
                    }
                }
            }.trim()
        }
    }
}
