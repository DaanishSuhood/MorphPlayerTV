package io.github.daanishsuhood.morphplayertv.net

import io.github.daanishsuhood.morphplayertv.ui.Themes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

/**
 * A small web page on the box, at http://<box address>:8080, where a phone or PC can paste a stream link to play
 * on the TV: much easier than typing one with the remote. It runs while MorphPlayerTV is open.
 *
 * It also sets a custom accent colour, since a phone's colour picker is far easier than one worked by a remote.
 *
 * Anyone on the same network can reach it, so it only ever accepts a stream address to play, never a local file,
 * and a colour.
 *
 * @param accent the accent colour in use, "#RRGGBB", for the page's own colour and its picker.
 * @param onAccent called on the main thread with a colour chosen on the page.
 */
class LinkServer(
    private val scope: CoroutineScope,
    private val accent: () -> String,
    private val onAccent: (String) -> Unit,
) {
    private val _address = MutableStateFlow<String?>(null)

    /** The page's address, such as "http://192.168.1.20:8080", or null when it isn't running or there's no network. */
    val address: StateFlow<String?> = _address.asStateFlow()

    private val _links = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Stream addresses sent from the page. */
    val links: SharedFlow<String> = _links.asSharedFlow()

    private var server: ServerSocket? = null
    private var job: Job? = null

    fun start() {
        if (job != null) return
        job = scope.launch(Dispatchers.IO) {
            val socket = PORTS.firstNotNullOfOrNull { port ->
                try { ServerSocket(port) } catch (_: IOException) { null }
            } ?: return@launch
            server = socket
            _address.value = lanAddress()?.let { "http://$it:${socket.localPort}" }
            try {
                while (isActive) {
                    val client = socket.accept()
                    launch { handle(client) }
                }
            } catch (_: IOException) {
                // Closed by stop().
            } finally {
                _address.value = null
            }
        }
    }

    fun stop() {
        try { server?.close() } catch (_: IOException) {}
        server = null
        job?.cancel()
        job = null
        _address.value = null
    }

    private fun handle(client: Socket) {
        client.use { socket ->
            try {
                socket.soTimeout = 5_000
                val input = socket.getInputStream()
                val request = readLine(input) ?: return
                var contentLength = 0
                while (true) {
                    val header = readLine(input) ?: return
                    if (header.isEmpty()) break
                    if (header.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = header.substringAfter(':').trim().toIntOrNull() ?: 0
                    }
                }
                val parts = request.split(' ')
                val method = parts.getOrNull(0) ?: return
                val path = parts.getOrNull(1) ?: return
                val out = socket.getOutputStream()
                when {
                    method == "GET" && (path == "/" || path.startsWith("/?")) -> {
                        val message = when {
                            path.contains("sent=1") -> "Sent to your TV."
                            path.contains("bad=1") -> "That doesn't look like a stream address. It should start with http://, https://, rtsp:// or similar."
                            path.contains("colour=1") -> "Accent colour set on your TV."
                            else -> null
                        }
                        respond(out, "200 OK", page(message))
                    }
                    method == "POST" && path == "/play" -> {
                        if (contentLength !in 0..MAX_BODY) return respond(out, "413 Payload Too Large", page("That link is too long."))
                        val body = String(readExactly(input, contentLength), Charsets.UTF_8)
                        val url = formValue(body, "url")?.trim()
                        if (url != null && isStreamAddress(url)) {
                            _links.tryEmit(url)
                            redirect(out, "/?sent=1")
                        } else {
                            redirect(out, "/?bad=1")
                        }
                    }
                    method == "POST" && path == "/accent" -> {
                        if (contentLength !in 0..MAX_BODY) return respond(out, "413 Payload Too Large", page(null))
                        val body = String(readExactly(input, contentLength), Charsets.UTF_8)
                        val colour = Themes.parse(formValue(body, "accent")?.trim())
                        if (colour != null) {
                            val hex = Themes.toHex(colour)
                            scope.launch(Dispatchers.Main) { onAccent(hex) }
                            redirect(out, "/?colour=1")
                        } else {
                            redirect(out, "/")
                        }
                    }
                    else -> respond(out, "404 Not Found", page("Nothing here."))
                }
            } catch (_: IOException) {
            }
        }
    }

    private fun respond(out: java.io.OutputStream, status: String, html: String) {
        val body = html.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.ISO_8859_1))
        out.write(body)
        out.flush()
    }

    private fun redirect(out: java.io.OutputStream, location: String) {
        // Post, then redirect: refreshing the page afterwards doesn't send the link again.
        out.write("HTTP/1.1 303 See Other\r\nLocation: $location\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
        out.flush()
    }

    private fun page(message: String?): String {
        // The page is always dark; its accent is the TV's, made readable on it as the TV's own screens do.
        val chosen = Themes.normalizeAccent(accent())
        val shown = Themes.readable(Themes.parse(chosen)!!, 0x141414, 0x1C1C1C)
        val pageAccent = Themes.toHex(shown)
        val onAccent = Themes.toHex(Themes.inkOn(shown))
        return """
        <!doctype html>
        <html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>MorphPlayerTV</title>
        <style>
          body{margin:0;background:#141414;color:#e6e6e6;font:16px/1.5 system-ui,sans-serif;padding:24px}
          main{max-width:560px;margin:0 auto}
          h1{font-size:22px;margin:0 0 4px} h1 span{color:$pageAccent}
          h2{font-size:17px;margin:32px 0 4px}
          p{color:#9a9a9a;margin:0 0 20px}
          input{width:100%;box-sizing:border-box;padding:14px;font-size:16px;border-radius:10px;border:1px solid #444;background:#1c1c1c;color:#e6e6e6}
          button{margin-top:12px;width:100%;padding:14px;font-size:16px;font-weight:600;border:0;border-radius:10px;background:$pageAccent;color:$onAccent}
          .colour{display:flex;gap:12px;align-items:center}
          .colour input{width:64px;height:48px;padding:2px;flex:none} .colour button{margin-top:0}
          .msg{margin-top:16px;color:#e6e6e6;background:#2a2a2a;border-radius:10px;padding:12px}
        </style></head>
        <body><main>
          <h1>MorphPlayer<span>TV</span></h1>
          <p>Paste a stream link to play it on your TV: an HLS (.m3u8), M3U or PLS playlist, a direct video or audio
          file on a web server, or an rtsp:// camera.</p>
          <form method="post" action="/play">
            <input name="url" type="url" inputmode="url" placeholder="https://…" required autofocus>
            <button type="submit">Play on TV</button>
          </form>
          ${if (message != null) "<div class=\"msg\">${escape(message)}</div>" else ""}
          <h2>Accent colour</h2>
          <p>Pick any colour for the seek bar, icons and highlights on the TV. The named ones are in the TV's
          Settings.</p>
          <form method="post" action="/accent" class="colour">
            <input name="accent" type="color" value="$chosen" aria-label="Accent colour">
            <button type="submit">Set on TV</button>
          </form>
        </main></body></html>
    """.trimIndent()
    }

    companion object {
        private val PORTS = 8080..8089
        private const val MAX_BODY = 16 * 1024
        private val SCHEMES = setOf("http", "https", "rtsp", "rtsps", "rtmp", "rtmps", "rtp", "udp", "mms", "mmsh", "srt")

        fun isStreamAddress(url: String): Boolean {
            if (url.length > 4096 || url.any { it.isWhitespace() }) return false
            val scheme = url.substringBefore("://", "").lowercase()
            return scheme in SCHEMES && url.length > scheme.length + 3
        }

        private fun escape(text: String) = text
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

        private fun formValue(body: String, name: String): String? =
            body.split('&').firstNotNullOfOrNull { pair ->
                val key = pair.substringBefore('=')
                if (key == name) URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8") else null
            }

        private fun readLine(input: InputStream): String? {
            val line = ByteArrayOutputStream()
            while (true) {
                val b = input.read()
                if (b < 0) return if (line.size() == 0) null else line.toString("ISO-8859-1")
                if (b == '\n'.code) return line.toString("ISO-8859-1").trimEnd('\r')
                line.write(b)
                if (line.size() > 8 * 1024) throw IOException("Header line too long")
            }
        }

        private fun readExactly(input: InputStream, count: Int): ByteArray {
            val bytes = ByteArray(count)
            var read = 0
            while (read < count) {
                val n = input.read(bytes, read, count - read)
                if (n < 0) break
                read += n
            }
            return bytes.copyOf(read)
        }

        /** The box's address on the local network: Ethernet or Wi-Fi, IPv4. */
        fun lanAddress(): String? = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .sortedBy { if (it.name.startsWith("eth")) 0 else if (it.name.startsWith("wlan")) 1 else 2 }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        } catch (_: Exception) {
            null
        }
    }
}
