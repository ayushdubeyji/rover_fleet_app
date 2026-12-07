package com.roverfleet.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class ReconnectingWebSocket(
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit,
    private val onStatusChange: (Boolean) -> Unit,
) {
    private val activeSocket = AtomicReference<WebSocket?>(null)
    private var loopJob: Job? = null
    @Volatile
    private var targetUrl: String = ""

    fun connect(url: String, forceReconnect: Boolean = false) {
        if (!forceReconnect && loopJob != null && url == targetUrl && activeSocket.get() != null) return
        disconnect()
        targetUrl = url
        loopJob = scope.launch(Dispatchers.IO) {
            var backoffMs = 800L
            while (isActive) {
                var openLatch = true
                val latch = kotlinx.coroutines.CompletableDeferred<Unit>()
                val request = try {
                    Request.Builder().url(targetUrl).build()
                } catch (_: IllegalArgumentException) {
                    onStatusChange(false)
                    delay(2500L)
                    continue
                }
                val ws = client.newWebSocket(
                    request,
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            backoffMs = 800L
                            onStatusChange(true)
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            onMessage(text)
                        }

                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            onStatusChange(false)
                            if (openLatch) {
                                openLatch = false
                                latch.complete(Unit)
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            onStatusChange(false)
                            if (openLatch) {
                                openLatch = false
                                latch.complete(Unit)
                            }
                        }
                    },
                )
                activeSocket.set(ws)
                try {
                    latch.await()
                } finally {
                    activeSocket.compareAndSet(ws, null)
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2L).coerceAtMost(3000L)
            }
        }
    }

    fun send(payload: String): Boolean {
        return activeSocket.get()?.send(payload) ?: false
    }

    fun disconnect() {
        loopJob?.cancel()
        loopJob = null
        activeSocket.getAndSet(null)?.close(1000, "switch")
        onStatusChange(false)
    }
}

class CameraFramePoller(
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
    private val onFrame: (Bitmap, String) -> Unit,
    private val onOffline: (String) -> Unit,
) {
    private var job: Job? = null
    @Volatile
    private var targetUrl: String? = null

    fun start(url: String?, labelPrefix: String) {
        if (url.isNullOrBlank()) {
            stop(labelPrefix)
            return
        }
        if (job != null && targetUrl == url) return
        stop(labelPrefix)
        targetUrl = url
        job = scope.launch(Dispatchers.IO) {
            var lastTickNs = System.nanoTime()
            var emaFps = 0f
            while (isActive) {
                val decoded = fetchSingleJpegFrame(url)
                if (decoded != null) {
                    val nowNs = System.nanoTime()
                    val dt = ((nowNs - lastTickNs) / 1e9f).coerceAtLeast(0.03f)
                    lastTickNs = nowNs
                    val instFps = 1f / dt
                    emaFps = if (emaFps == 0f) instFps else emaFps * 0.8f + instFps * 0.2f
                    onFrame(decoded, "$labelPrefix · ${"%.1f".format(emaFps)} FPS")
                    delay(85L)
                } else {
                    onOffline("$labelPrefix · WAITING FOR STREAM")
                    delay(1200L)
                }
            }
        }
    }

    private fun fetchSingleJpegFrame(url: String): Bitmap? {
        val req = try {
            Request.Builder().url(url).build()
        } catch (_: IllegalArgumentException) {
            return null
        }
        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val ctype = resp.header("Content-Type")?.lowercase().orEmpty()
                val body = resp.body ?: return null
                if (!ctype.contains("multipart")) {
                    val bytes = body.bytes()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } else {
                    readFirstJpegFromMjpeg(body.byteStream())
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readFirstJpegFromMjpeg(stream: java.io.InputStream): Bitmap? {
        val out = ByteArrayOutputStream(32768)
        var prev = -1
        var started = false
        var count = 0
        while (count < 512 * 1024) {
            val b = stream.read()
            if (b < 0) break
            count++
            if (!started) {
                if (prev == 0xFF && b == 0xD8) {
                    started = true
                    out.write(0xFF)
                    out.write(0xD8)
                }
            } else {
                out.write(b)
                if (prev == 0xFF && b == 0xD9) {
                    val jpeg = out.toByteArray()
                    return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
                }
            }
            prev = b
        }
        return null
    }

    fun stop(statusMessage: String = "OPTICAL FEED STANDBY") {
        job?.cancel()
        job = null
        targetUrl = null
        onOffline(statusMessage)
    }
}

object FleetHttpHelper {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun createClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .writeTimeout(1500, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun createWsClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3000, TimeUnit.MILLISECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(3000, TimeUnit.MILLISECONDS)
        .pingInterval(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun postJson(client: OkHttpClient, url: String, jsonBody: String): Result<String> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .post(jsonBody.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $text")
                text
            }
        }
    }

    fun getJson(client: OkHttpClient, url: String): Result<String> {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $text")
                text
            }
        }
    }
}

data class DiscoveredHub(
    val host: String,
    val httpPort: Int,
    val vioPort: Int,
    val roverIp: String,
    val roverConnected: Boolean,
)

object FleetLanDiscovery {
    fun discoverDashboardHub(discoveryPort: Int = 14552, timeoutMs: Int = 900): DiscoveredHub? {
        val probe = "ROVER2WD_DISCOVER".toByteArray(Charsets.UTF_8)
        val targets = linkedSetOf<InetAddress>()
        runCatching { targets.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.interfaceAddresses) {
                    val bcast = addr.broadcast ?: continue
                    targets.add(bcast)
                }
            }
        }
        val socket = try {
            DatagramSocket().apply {
                broadcast = true
                soTimeout = timeoutMs
            }
        } catch (_: Exception) {
            return null
        }
        return try {
            for (dest in targets) {
                runCatching { socket.send(DatagramPacket(probe, probe.size, dest, discoveryPort)) }
            }
            val deadlineNs = System.nanoTime() + timeoutMs.toLong() * 1_000_000L
            val buf = ByteArray(1024)
            while (System.nanoTime() < deadlineNs) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(pkt)
                } catch (_: SocketTimeoutException) {
                    break
                } catch (_: Exception) {
                    break
                }
                val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                val obj = runCatching { JSONObject(text) }.getOrNull() ?: continue
                if (obj.optString("service") != "rover2wd_dashboard") continue
                val host = pkt.address?.hostAddress?.takeIf { it.isNotBlank() } ?: continue
                return DiscoveredHub(
                    host = host,
                    httpPort = obj.optInt("http_port", 8080),
                    vioPort = obj.optInt("vio_port", 8443),
                    roverIp = obj.optString("rover_ip", ""),
                    roverConnected = obj.optBoolean("rover_connected", false),
                )
            }
            null
        } finally {
            runCatching { socket.close() }
        }
    }

    fun localIpv4Prefix(): String? {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    val ip = addr.hostAddress ?: continue
                    if (addr.isLoopbackAddress || ip.contains(':')) continue
                    val parts = ip.split('.')
                    if (parts.size == 4 && (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172."))) {
                        return "${parts[0]}.${parts[1]}.${parts[2]}."
                    }
                }
            }
            null
        }.getOrNull()
    }

    suspend fun scanSubnetForDashboard(httpClient: OkHttpClient, port: Int = 8080): String? {
        val prefix = localIpv4Prefix() ?: return null
        val fastClient = httpClient.newBuilder()
            .connectTimeout(450, TimeUnit.MILLISECONDS)
            .readTimeout(650, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val orderedLastOctets = (100..125) + (1..20) + (126..254) + (21..99)
        return coroutineScope {
            for (batch in orderedLastOctets.chunked(24)) {
                val found = batch.map { oct ->
                    async(Dispatchers.IO) {
                        val host = "$prefix$oct"
                        val res = FleetHttpHelper.getJson(fastClient, "http://$host:$port/api/health")
                        val body = res.getOrNull() ?: return@async null
                        val obj = runCatching { JSONObject(body) }.getOrNull() ?: return@async null
                        if (obj.optBoolean("ok", false) && obj.has("runtime_mode")) host else null
                    }
                }.awaitAll().firstOrNull { it != null }
                if (found != null) return@coroutineScope found
            }
            null
        }
    }
}
