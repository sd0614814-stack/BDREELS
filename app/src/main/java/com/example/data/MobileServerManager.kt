package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger

data class MobileServerState(
    val isRunning: Boolean = false,
    val port: Int = 8080,
    val localIp: String = "",
    val serverUrl: String = "",
    val requestsServed: Int = 0,
    val errorMessage: String? = null
)

data class MobileServerMetrics(
    val quotaGb: Int,
    val usedBytes: Long,
    val fileCount: Int,
    val deviceName: String,
    val ownerId: String
)

/**
 * Lightweight embedded HTTP server running directly on the logged-in Android phone.
 * Requires no PC or Node.js. Serves live /health JSON and a browser status page on the
 * local Wi-Fi network while the app is open.
 */
class MobileServerManager(
    private val metricsProvider: () -> MobileServerMetrics
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private val requestCounter = AtomicInteger(0)

    private val _state = MutableStateFlow(
        MobileServerState(localIp = findLocalIpv4Address().orEmpty())
    )
    val state: StateFlow<MobileServerState> = _state.asStateFlow()

    fun start(preferredPort: Int = DEFAULT_PORT) {
        if (_state.value.isRunning) return
        stop()

        val detectedIp = findLocalIpv4Address().orEmpty()
        serverJob = scope.launch {
            var boundSocket: ServerSocket? = null
            var activePort = preferredPort
            for (candidate in listOf(preferredPort, preferredPort + 1, 0)) {
                try {
                    boundSocket = ServerSocket(candidate).apply { reuseAddress = true }
                    activePort = boundSocket.localPort
                    break
                } catch (_: Exception) {
                    // Try next fallback port
                }
            }

            if (boundSocket == null) {
                _state.value = MobileServerState(
                    isRunning = false,
                    localIp = detectedIp,
                    errorMessage = "Could not open a local port on this phone."
                )
                return@launch
            }

            serverSocket = boundSocket
            val displayHost = detectedIp.ifBlank { "127.0.0.1" }
            val url = "http://$displayHost:$activePort"
            _state.value = MobileServerState(
                isRunning = true,
                port = activePort,
                localIp = detectedIp,
                serverUrl = url,
                requestsServed = requestCounter.get(),
                errorMessage = null
            )

            try {
                while (isActive && !boundSocket.isClosed) {
                    val client = boundSocket.accept()
                    launch { handleClient(client) }
                }
            } catch (_: SocketException) {
                // Expected when stop() closes the socket
            } catch (e: Exception) {
                if (isActive) {
                    _state.value = _state.value.copy(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "Mobile server stopped unexpectedly."
                    )
                }
            } finally {
                runCatching { boundSocket.close() }
                if (serverSocket === boundSocket) {
                    serverSocket = null
                }
                if (_state.value.isRunning) {
                    _state.value = _state.value.copy(isRunning = false)
                }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
        _state.value = _state.value.copy(
            isRunning = false,
            errorMessage = null,
            localIp = findLocalIpv4Address().orEmpty()
        )
    }

    fun refreshLocalIp() {
        val ip = findLocalIpv4Address().orEmpty()
        val current = _state.value
        val updatedUrl = if (current.isRunning && ip.isNotBlank()) "http://$ip:${current.port}" else current.serverUrl
        _state.value = current.copy(localIp = ip, serverUrl = updatedUrl)
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = 3000
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                // Drain headers
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                }

                val path = requestLine.split(" ").getOrNull(1)?.substringBefore("?").orEmpty()
                val metrics = metricsProvider()
                val quotaBytes = metrics.quotaGb.toLong() * 1024L * 1024L * 1024L
                val freeQuotaBytes = (quotaBytes - metrics.usedBytes).coerceAtLeast(0L)

                val count = requestCounter.incrementAndGet()
                _state.value = _state.value.copy(requestsServed = count)

                val (status, contentType, body) = when (path) {
                    "/health" -> {
                        val safeDevice = escapeJson(metrics.deviceName)
                        val safeOwner = escapeJson(metrics.ownerId.take(12))
                        val json = """{"ok":true,"mode":"mobile_phone","quotaGb":${metrics.quotaGb},"quotaBytes":$quotaBytes,"usedBytes":${metrics.usedBytes},"freeQuotaBytes":$freeQuotaBytes,"fileCount":${metrics.fileCount},"device":"$safeDevice","ownerPrefix":"$safeOwner"}"""
                        Triple("200 OK", "application/json; charset=utf-8", json)
                    }
                    "/", "/status" -> {
                        val usedText = escapeHtml(LocalVideoStorageManager.formatBytes(metrics.usedBytes))
                        val freeText = escapeHtml(LocalVideoStorageManager.formatBytes(freeQuotaBytes))
                        val deviceText = escapeHtml(metrics.deviceName)
                        val html = """
                            <!doctype html>
                            <html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                            <title>bd6shorts Mobile Server</title>
                            <style>body{background:#060A0B;color:#fff;font-family:system-ui,sans-serif;padding:24px;max-width:480px;margin:0 auto}
                            .card{background:#121A1D;border:1px solid #00E5A366;border-radius:16px;padding:18px;margin-top:16px}
                            .badge{color:#00E5A3;font-weight:700;font-size:13px}.val{font-size:24px;font-weight:700;margin:6px 0}</style></head>
                            <body><div class="badge">● ONLINE — ON-PHONE SERVER</div><h2>bd6shorts Mobile Server</h2>
                            <div class="card"><div>Device</div><div class="val">$deviceText</div>
                            <div>Used / Quota</div><div class="val">$usedText / ${metrics.quotaGb} GB</div>
                            <div>Remaining Quota: $freeText • Videos: ${metrics.fileCount}</div></div>
                            <p style="opacity:.65;font-size:12px">Health JSON: <a style="color:#00E5A3" href="/health">/health</a></p></body></html>
                        """.trimIndent()
                        Triple("200 OK", "text/html; charset=utf-8", html)
                    }
                    else -> Triple("404 Not Found", "application/json; charset=utf-8", """{"ok":false,"error":"not_found"}""")
                }

                val bodyBytes = body.toByteArray(Charsets.UTF_8)
                val responseHeaders = buildString {
                    append("HTTP/1.1 $status\r\n")
                    append("Content-Type: $contentType\r\n")
                    append("Content-Length: ${bodyBytes.size}\r\n")
                    append("Connection: close\r\n")
                    append("Cache-Control: no-store\r\n\r\n")
                }.toByteArray(Charsets.UTF_8)

                client.getOutputStream().apply {
                    write(responseHeaders)
                    write(bodyBytes)
                    flush()
                }
            }
        }
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ")

    private fun escapeHtml(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    companion object {
        const val DEFAULT_PORT = 8080

        fun findLocalIpv4Address(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
                var fallback: String? = null
                for (nif in interfaces) {
                    if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
                    val addrs = nif.inetAddresses ?: continue
                    for (addr in addrs) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            val host = addr.hostAddress ?: continue
                            if (nif.name.startsWith("wlan", ignoreCase = true)) {
                                return@runCatching host
                            }
                            if (fallback == null) fallback = host
                        }
                    }
                }
                fallback
            }.getOrNull()
        }
    }
}
