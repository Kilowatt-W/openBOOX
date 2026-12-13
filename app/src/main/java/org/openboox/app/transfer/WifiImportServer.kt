package org.openboox.app.transfer

import org.openboox.app.library.LibraryImports
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

internal class WifiImportServer(
    private val address: Inet4Address,
    private val prefixLength: Int,
    private val page: ByteArray,
    private val receive: (List<String>, InputStream, Long) -> Boolean,
    private val imported: () -> Unit,
    private val batchDone: () -> Unit,
) : Closeable {
    private val worker = Executors.newSingleThreadExecutor()
    private val lock = Any()
    private val path = "/" + UUID.randomUUID().toString().replace("-", "")
    @Volatile private var closed = false
    private var listener: ServerSocket? = null
    private var connection: Socket? = null

    fun start(ready: (String) -> Unit, failed: () -> Unit) {
        worker.execute {
            try {
                ServerSocket().use { server ->
                    synchronized(lock) {
                        if (closed) return@execute
                        listener = server
                    }
                    server.bind(InetSocketAddress(address, 0), 4)
                    val host = "${address.hostAddress}:${server.localPort}"
                    ready("http://$host$path")
                    while (!closed) {
                        server.accept().use accept@{ socket ->
                            if (!sameSubnet(socket.inetAddress as? Inet4Address)) return@accept
                            synchronized(lock) {
                                if (closed) return@execute
                                connection = socket
                            }
                            try {
                                socket.soTimeout = 5_000
                                handle(socket, host)
                            } catch (_: IOException) {
                                // A disconnected or incomplete request does not terminate the session.
                            } finally {
                                synchronized(lock) { connection = null }
                            }
                        }
                    }
                }
            } catch (_: IOException) {
                if (!closed) failed()
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            runCatching { connection?.close() }
            runCatching { listener?.close() }
        }
        worker.shutdownNow()
    }

    private fun handle(socket: Socket, host: String) {
        val input = BufferedInputStream(socket.getInputStream())
        val output = BufferedOutputStream(socket.getOutputStream())
        val request = readLine(input)?.split(' ', limit = 3) ?: return
        if (request.size != 3 || request[2] !in setOf("HTTP/1.1", "HTTP/1.0")) {
            respond(output, "400 Bad Request")
            return
        }
        val headers = mutableMapOf<String, String>()
        var complete = false
        for (index in 0 until 32) {
            val line = readLine(input) ?: return
            if (line.isEmpty()) {
                complete = true
                break
            }
            val key = line.substringBefore(':').lowercase(Locale.ROOT)
            val value = line.substringAfter(':', "").trim()
            if (':' !in line || (headers.put(key, value) != null && key in uniqueHeaders)) {
                respond(output, "400 Bad Request")
                return
            }
        }
        if (!complete) {
            respond(output, "431 Request Header Fields Too Large")
            return
        }
        if (headers["host"] != host || (headers["origin"] != null && headers["origin"] != "http://$host")) {
            respond(output, "403 Forbidden")
            return
        }
        val target = request[1]
        if (request[0] == "GET" && target == path) {
            respond(output, "200 OK", "text/html; charset=utf-8", page)
        } else if (request[0] == "POST" && target == "$path/done") {
            batchDone()
            respond(output, "204 No Content")
        } else if (request[0] == "POST" && target.startsWith("$path/book?path=")) {
            socket.soTimeout = 20_000
            upload(target.substringAfter("?path="), headers, input, output)
        } else {
            respond(output, "404 Not Found")
        }
    }

    private fun upload(rawPath: String, headers: Map<String, String>, input: InputStream, output: OutputStream) {
        val segments = try {
            URLDecoder.decode(rawPath, "UTF-8").split('/')
        } catch (_: IllegalArgumentException) {
            respond(output, "400 Bad Request")
            return
        }
        if (segments.size !in 1..16 || !segments.all(LibraryImports::validSegment) ||
            segments.last().substringAfterLast('.').lowercase(Locale.ROOT) !in setOf("epub", "pdf")) {
            respond(output, "400 Bad Request")
            return
        }
        val length = headers["content-length"]?.toLongOrNull()
        if (length == null || length < 1 || headers.containsKey("transfer-encoding")) {
            respond(output, "400 Bad Request")
            return
        }
        if (length > LibraryImports.MAX_BOOK_BYTES) {
            respond(output, "413 Content Too Large")
            return
        }
        if (headers["expect"].equals("100-continue", ignoreCase = true)) {
            output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray())
            output.flush()
        }
        val saved = try {
            receive(segments, input, length)
        } catch (_: Exception) {
            respond(output, "422 Unprocessable Content")
            return
        }
        if (saved) imported()
        respond(output, if (saved) "201 Created" else "409 Conflict")
    }

    private fun sameSubnet(remote: Inet4Address?): Boolean {
        if (remote == null || prefixLength !in 1..32) return false
        val bits = 32 - prefixLength
        fun ipv4(value: Inet4Address): Int =
            value.address.fold(0) { number, byte -> (number shl 8) or (byte.toInt() and 255) }
        return ipv4(address) ushr bits == ipv4(remote) ushr bits
    }

    private fun readLine(input: InputStream): String? {
        val line = ByteArrayOutputStream()
        while (line.size() <= 8192) {
            val byte = input.read()
            if (byte < 0) return null
            if (byte == '\n'.code) {
                val text = line.toString("ISO-8859-1")
                if (!text.endsWith('\r')) throw IOException("Invalid request line")
                return text.dropLast(1)
            }
            line.write(byte)
        }
        throw IOException("Request too long")
    }

    private fun respond(output: OutputStream, status: String, mime: String = "text/plain", body: ByteArray = byteArrayOf()) {
        val header = "HTTP/1.1 $status\r\n" +
            "Content-Type: $mime\r\nContent-Length: ${body.size}\r\nConnection: close\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\n" +
            "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; " +
            "connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'\r\n\r\n"
        output.write(header.toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private companion object {
        val uniqueHeaders = setOf("host", "content-length", "origin", "transfer-encoding")
    }
}
