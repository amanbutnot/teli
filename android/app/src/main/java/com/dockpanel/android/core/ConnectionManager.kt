package com.dockpanel.android.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class LinkState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class HostSnapshot(
    val hostName: String = "—",
    val hostModel: String = "—",
    val hostOS: String = "—",
    val cpuCount: Int = 0,
    val perfCores: Int = 0,
    val effCores: Int = 0,
    val memTotalGb: Double = 0.0,
    val coreVersion: String = "—",
    val adbSerial: String = "—",
    val adbState: String = "—",
    val note: String = ""
)

data class RttSnapshot(
    val samples: Int = 0,
    val lastMs: Double = 0.0,
    val minMs: Double = 0.0,
    val avgMs: Double = 0.0,
    val maxMs: Double = 0.0,
    val history: FloatArray = FloatArray(0)
)

data class DashboardState(
    val linkState: LinkState = LinkState.DISCONNECTED,
    val statusDetail: String = "Waiting for USB link",
    val wsEndpoint: String = "ws://127.0.0.1:8765/ws",
    val sessionId: String = "",
    val host: HostSnapshot = HostSnapshot(),
    val hardware: HardwareProfile,
    val battery: BatterySnapshot = BatterySnapshot(-1, false, 0f, 0),
    val appMemMb: Double = 0.0,
    val rtt: RttSnapshot = RttSnapshot(),
    val lastActionResult: String = "—",
    val messagesSent: Long = 0,
    val messagesRecv: Long = 0,
    val recentLogs: List<String> = emptyList(),
    val orientation: String = "landscape",
    val metrics: MetricsSnapshot? = null,
    val controlState: ControlStateSnapshot = ControlStateSnapshot()
)

class ConnectionManager(
    private val context: Context,
    private val prefs: PrefsStore,
    private val hardware: HardwareProfile,
    private val onStateChanged: (DashboardState) -> Unit,
    private val onConfigSync: (JSONObject) -> ConfigSyncResult = { ConfigSyncResult(false, 0, "not handled", false, 0) },
    private val onNavigate: (String) -> Unit = {},
    private val onThemeUpdate: (String) -> Unit = {},
    private val onScreensaverCmd: (JSONObject) -> Unit = {},
    private val onScreensaverConfig: (JSONObject) -> Unit = {},
    private val onDisplayCmd: (JSONObject) -> Unit = {}
) {
    data class ConfigSyncResult(
        val ok: Boolean,
        val revision: Int,
        val error: String,
        val rolledBack: Boolean,
        val applyMs: Long
    )
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sendExecutor = Executors.newSingleThreadExecutor()
    private val running = AtomicBoolean(false)
    private val reqSeq = AtomicLong(0)
    private val pingSeq = AtomicLong(0)
    private val sentCount = AtomicLong(0)
    private val recvCount = AtomicLong(0)

    private val priorityQueue = ArrayBlockingQueue<String>(32)
    private val lock = Any()

    @Volatile
    private var activeClient: WebSocketClient? = null
    @Volatile
    private var workerThread: Thread? = null
    @Volatile
    private var senderThread: Thread? = null

    private var linkState = LinkState.DISCONNECTED
    private var statusDetail = "Initializing…"
    private var sessionId = ""
    private var hostSnapshot = HostSnapshot()
    private var batterySnapshot = BatterySnapshot(-1, false, 0f, 0)
    private var lastActionResult = "—"
    private var orientationLabel = "landscape"
    private var screenOn = true
    private var renderFps = 0.0
    private var latestMetrics: MetricsSnapshot? = null
    private var latestControlState: ControlStateSnapshot = ControlStateSnapshot()
    private var tpSeq = AtomicLong(0)
    private var currentSubTopics: List<String> = listOf("cpu", "memory", "gpu", "thermal", "network")

    // Pre-allocated ring buffer for RTT latency sparkline.
    private val rttRing = FloatArray(32)
    private var rttRingPos = 0
    private var rttCount = 0
    private var rttLast = 0.0
    private var rttMin = Double.MAX_VALUE
    private var rttMax = 0.0
    private var rttSum = 0.0
    private var rttSamples = 0

    private val logRing = ArrayDeque<String>(6)

    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            if (!running.get()) return
            if (linkState == LinkState.CONNECTED) {
                sendPing()
                sendDeviceStatus()
            } else {
                refreshLocalStatsAndEmit()
            }
            mainHandler.postDelayed(this, 2000L)
        }
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        batterySnapshot = DeviceInfo.readBattery(context)
        addLog("Starting USB link to ${endpoint()}")
        emitState()

        val st = Thread({ senderLoop() }, "DockPanel-Sender").apply { isDaemon = true }
        senderThread = st
        st.start()

        val wt = Thread({ connectLoop() }, "DockPanel-WS").apply { isDaemon = true }
        workerThread = wt
        wt.start()

        mainHandler.removeCallbacks(heartbeatRunnable)
        mainHandler.postDelayed(heartbeatRunnable, 1500L)
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        mainHandler.removeCallbacks(heartbeatRunnable)
        activeClient?.close()
        workerThread?.interrupt()
        senderThread?.interrupt()
        sendExecutor.shutdownNow()
    }

    fun updateOrientation(label: String) {
        synchronized(lock) { orientationLabel = label }
        emitState()
    }

    fun updateScreenState(isOn: Boolean) {
        synchronized(lock) { screenOn = isOn }
    }

    fun updateRenderFps(fps: Double) {
        synchronized(lock) { renderFps = fps }
    }

    fun sendScreensaverState(
        active: Boolean,
        state: String,
        id: String,
        variant: String,
        fps: Double,
        frameMs: Float,
        tempC: Float,
        thermalGuard: Boolean,
        fpsState: String = "ready"
    ) {
        val p = JSONObject()
            .put("active", active)
            .put("state", state)
            .put("currentId", id)
            .put("currentVariant", variant)
            .put("measuredFps", fps)
            .put("fpsState", fpsState)
            .put("presentedFpsCap", 61.02)
            .put("frameTimeMs", frameMs.toDouble())
            .put("batteryTempC", tempC.toDouble())
            .put("thermalGuard", thermalGuard)
        priorityQueue.offer(Protocol.encode("screensaver_state", nextId("sst"), "", p))
    }

    fun triggerPing() {
        if (linkState != LinkState.CONNECTED) {
            addLog("Cannot ping: not connected")
            emitState()
            return
        }
        sendPing()
        addLog("Ping sent to Mac")
        emitState()
    }

    fun triggerTestAction() {
        triggerAction("dockpanel.test.ping_mac", emptyMap())
    }

    fun triggerAction(actionId: String, params: Map<String, String>) {
        if (linkState != LinkState.CONNECTED) {
            addLog("Cannot run $actionId: offline")
            emitState()
            return
        }
        val payload = JSONObject().put("actionId", actionId)
        if (params.isNotEmpty()) {
            val po = JSONObject()
            for ((k, v) in params) po.put(k, v)
            payload.put("params", po)
        }
        val msg = Protocol.encode(Protocol.TYPE_ACTION, nextId("act"), "", payload)
        enqueue(msg)
        addLog("Action: $actionId")
        emitState()
    }

    fun sendTouchpadEvent(kind: String, dx: Float, dy: Float, button: Int, count: Int) {
        if (linkState != LinkState.CONNECTED) return
        val payload = JSONObject().apply {
            put("kind", kind)
            put("dx", dx.toDouble())
            put("dy", dy.toDouble())
            put("button", button)
            put("count", count)
            put("seq", tpSeq.incrementAndGet())
        }
        enqueue(Protocol.encode(Protocol.TYPE_TOUCHPAD_EVENT, nextId("tp"), "", payload))
    }

    fun reconnectNow() {
        addLog("Manual reconnect requested")
        activeClient?.close()
        emitState()
    }

    fun subscribeForPage(pageId: String) {
        val topics = when (pageId) {
            "system" -> listOf("cpu", "memory", "gpu", "thermal", "network")
            "cpu_detail" -> listOf("cpu_detail")
            "mem_detail" -> listOf("mem_detail")
            "net_detail" -> listOf("net_detail")
            "storage_detail" -> listOf("storage_detail")
            "gpu_detail" -> listOf("gpu_detail")
            else -> listOf("none")
        }
        synchronized(lock) { currentSubTopics = topics }
        if (linkState == LinkState.CONNECTED) {
            sendSubscribe(topics)
        }
    }

    private fun sendSubscribe(topics: List<String>) {
        val arr = org.json.JSONArray()
        for (t in topics) arr.put(t)
        val payload = JSONObject().apply {
            put("topics", arr)
            put("maxPoints", 40)
        }
        enqueue(Protocol.encode(Protocol.TYPE_METRICS_SUBSCRIBE, nextId("sub"), "", payload))
    }

    private fun endpoint(): String = "ws://${prefs.host}:${prefs.port}/ws"

    private fun nextId(prefix: String): String = "$prefix-${reqSeq.incrementAndGet()}"

    private fun enqueue(msg: String) {
        if (!priorityQueue.offer(msg)) {
            priorityQueue.poll()
            priorityQueue.offer(msg)
        }
    }

    private fun senderLoop() {
        while (running.get()) {
            try {
                val msg = priorityQueue.take()
                val client = activeClient ?: continue
                if (client.sendText(msg)) {
                    sentCount.incrementAndGet()
                }
            } catch (_: InterruptedException) {
                if (!running.get()) return
            }
        }
    }

    private fun connectLoop() {
        var backoffMs = 250L
        while (running.get()) {
            synchronized(lock) {
                linkState = LinkState.CONNECTING
                statusDetail = "Connecting via USB…"
            }
            emitState()

            val client = WebSocketClient(prefs.host, prefs.port, "/ws")
            activeClient = client
            val connectedSuccessfully = AtomicBoolean(false)

            client.connectAndRead(object : WebSocketClient.Listener {
                override fun onOpen() {
                    priorityQueue.clear()
                    val hello = Protocol.encode(
                        Protocol.TYPE_HELLO,
                        nextId("hello"),
                        "",
                        Protocol.buildHello(prefs.deviceId, hardware)
                    )
                    if (client.sendText(hello)) {
                        sentCount.incrementAndGet()
                    }
                    connectedSuccessfully.set(true)
                    addLog("Socket open — hello sent")
                    emitState()
                }

                override fun onTextMessage(text: String) {
                    recvCount.incrementAndGet()
                    handleMessage(text)
                }

                override fun onClosed(reason: String) {
                    synchronized(lock) {
                        if (linkState != LinkState.DISCONNECTED) {
                            linkState = LinkState.DISCONNECTED
                            statusDetail = "Reconnecting (${reason.take(28)})"
                        }
                    }
                    addLog("Closed: ${reason.take(36)}")
                    emitState()
                }
            })

            activeClient = null
            if (!running.get()) break

            if (connectedSuccessfully.get()) {
                backoffMs = 250L
            } else {
                backoffMs = (backoffMs * 2L).coerceAtMost(5000L)
            }
            try {
                Thread.sleep(backoffMs)
            } catch (_: InterruptedException) {
                // Immediate reconnect wakeup
            }
        }
    }

    private fun handleMessage(text: String) {
        try {
            val env = JSONObject(text)
            val type = env.optString("type", "")
            val replyTo = env.optString("replyTo", "")
            val payload = env.optJSONObject("payload") ?: JSONObject()

            when (type) {
                Protocol.TYPE_HELLO_ACK -> {
                    val accepted = payload.optBoolean("accepted", false)
                    if (accepted) {
                        synchronized(lock) {
                            linkState = LinkState.CONNECTED
                            sessionId = payload.optString("sessionId", "")
                            statusDetail = "USB linked • v${payload.optInt("protocolVersion", 1)}"
                            hostSnapshot = hostSnapshot.copy(
                                hostName = payload.optString("hostName", hostSnapshot.hostName),
                                hostModel = payload.optString("hostModel", hostSnapshot.hostModel),
                                hostOS = payload.optString("hostOS", hostSnapshot.hostOS),
                                coreVersion = payload.optString("serverVersion", hostSnapshot.coreVersion)
                            )
                        }
                        addLog("Connected to ${hostSnapshot.hostName}")
                        sendSubscribe(synchronized(lock) { currentSubTopics })
                        // Slightly delay initial ping so startup draw/EGL warm-up doesn't skew RTT.
                        mainHandler.postDelayed({
                            if (linkState == LinkState.CONNECTED) {
                                sendPing()
                                sendDeviceStatus()
                            }
                        }, 350L)
                    } else {
                        synchronized(lock) {
                            linkState = LinkState.ERROR
                            statusDetail = payload.optString("reason", "Handshake rejected")
                        }
                        addLog("Handshake rejected")
                    }
                }

                Protocol.TYPE_PING -> {
                    val pong = JSONObject().apply {
                        put("seq", payload.optLong("seq", 0))
                        put("clientMonotonicNs", payload.optLong("clientMonotonicNs", 0))
                        put("serverTs", System.currentTimeMillis())
                    }
                    enqueue(Protocol.encode(Protocol.TYPE_PONG, nextId("pong"), env.optString("id", ""), pong))
                }

                Protocol.TYPE_PONG -> {
                    val sentNs = payload.optLong("clientMonotonicNs", 0L)
                    if (sentNs > 0L) {
                        val rttMs = (System.nanoTime() - sentNs) / 1_000_000.0
                        recordRtt(rttMs)
                    }
                }

                Protocol.TYPE_HOST_STATUS -> {
                    val note = payload.optString("note", "")
                    synchronized(lock) {
                        hostSnapshot = HostSnapshot(
                            hostName = payload.optString("hostName", hostSnapshot.hostName),
                            hostModel = payload.optString("hostModel", hostSnapshot.hostModel),
                            hostOS = payload.optString("hostOS", hostSnapshot.hostOS),
                            cpuCount = payload.optInt("cpuCount", 0),
                            perfCores = payload.optInt("perfCores", 0),
                            effCores = payload.optInt("effCores", 0),
                            memTotalGb = payload.optDouble("memTotalBytes", 0.0) / (1024.0 * 1024.0 * 1024.0),
                            coreVersion = payload.optString("coreVersion", "0.1.0"),
                            adbSerial = payload.optString("adbSerial", "—"),
                            adbState = payload.optString("adbState", "—"),
                            note = note
                        )
                    }
                    if (note.isNotEmpty()) {
                        addLog("Mac: ${note.take(40)}")
                    }
                }

                Protocol.TYPE_ACTION_RESULT -> {
                    val ok = payload.optBoolean("ok", false)
                    val msg = payload.optString("message", "")
                    val dedup = payload.optBoolean("deduped", false)
                    synchronized(lock) {
                        lastActionResult = (if (ok) "OK" else "ERR") + (if (dedup) " (dedup)" else "") + ": " + msg
                    }
                    addLog("Action: $msg")
                }

                Protocol.TYPE_ERROR -> {
                    val msg = payload.optString("message", "protocol error")
                    addLog("Err: ${msg.take(36)}")
                }

                Protocol.TYPE_CONFIG_SYNC -> {
                    val res = onConfigSync(payload)
                    val ack = JSONObject().apply {
                        put("revision", res.revision)
                        put("ok", res.ok)
                        put("applied", res.ok)
                        put("rolledBack", res.rolledBack)
                        put("applyMs", res.applyMs)
                        if (res.error.isNotEmpty()) put("error", res.error)
                    }
                    enqueue(Protocol.encode(Protocol.TYPE_CONFIG_ACK, nextId("cfgack"), env.optString("id", ""), ack))
                    addLog(if (res.ok) "Config rev ${res.revision} applied (${res.applyMs}ms)" else "Config rejected: ${res.error.take(28)}")
                }

                Protocol.TYPE_NAVIGATE -> {
                    val pid = payload.optString("pageId", "")
                    if (pid.isNotEmpty()) {
                        mainHandler.post { onNavigate(pid) }
                    }
                }

                Protocol.TYPE_THEME_UPDATE -> {
                    val tid = payload.optString("themeId", "")
                    if (tid.isNotEmpty()) {
                        mainHandler.post { onThemeUpdate(tid) }
                    }
                }

                Protocol.TYPE_METRICS_FRAME -> {
                    val merged = MetricsSnapshot.merge(
                        synchronized(lock) { latestMetrics },
                        payload,
                        android.os.SystemClock.elapsedRealtime()
                    )
                    synchronized(lock) { latestMetrics = merged }
                }

                Protocol.TYPE_CONTROL_STATE -> {
                    val cs = ControlStateSnapshot.parse(payload)
                    synchronized(lock) { latestControlState = cs }
                }

                "screensaver_cmd" -> {
                    mainHandler.post { onScreensaverCmd(payload) }
                }

                "screensaver_config" -> {
                    mainHandler.post { onScreensaverConfig(payload) }
                }

                "display_cmd" -> {
                    mainHandler.post { onDisplayCmd(payload) }
                }

                else -> {
                    if (replyTo.isNotEmpty()) {
                        addLog("Recv $type")
                    }
                }
            }
            emitState()
        } catch (t: Throwable) {
            addLog("Parse error: ${t.javaClass.simpleName}")
            emitState()
        }
    }

    private fun sendPing() {
        val p = JSONObject().apply {
            put("seq", pingSeq.incrementAndGet())
            put("clientMonotonicNs", System.nanoTime())
        }
        enqueue(Protocol.encode(Protocol.TYPE_PING, nextId("ping"), "", p))
    }

    private fun sendDeviceStatus() {
        val bat = DeviceInfo.readBattery(context)
        val mem = DeviceInfo.readAppPssMb()
        val orient: String
        val scrOn: Boolean
        val fps: Double
        val lastR: Double
        synchronized(lock) {
            batterySnapshot = bat
            orient = orientationLabel
            scrOn = screenOn
            fps = renderFps
            lastR = rttLast
        }
        val payload = Protocol.buildDeviceStatus(bat, mem, orient, fps, scrOn, lastR)
        enqueue(Protocol.encode(Protocol.TYPE_DEVICE_STATUS, nextId("dev"), "", payload))
        emitState()
    }

    private fun refreshLocalStatsAndEmit() {
        val bat = DeviceInfo.readBattery(context)
        synchronized(lock) { batterySnapshot = bat }
        emitState()
    }

    private fun recordRtt(ms: Double) {
        if (ms < 0.0 || ms > 60_000.0) return
        synchronized(lock) {
            rttLast = ms
            if (ms < rttMin) rttMin = ms
            if (ms > rttMax) rttMax = ms
            rttSum += ms
            rttSamples++
            rttRing[rttRingPos] = ms.toFloat()
            rttRingPos = (rttRingPos + 1) % rttRing.size
            if (rttCount < rttRing.size) rttCount++
        }
    }

    private fun addLog(line: String) {
        synchronized(lock) {
            if (logRing.size >= 5) {
                logRing.removeFirst()
            }
            logRing.addLast(line)
        }
    }

    private fun emitState() {
        val snapshot: DashboardState
        synchronized(lock) {
            val hist = FloatArray(rttCount)
            val start = if (rttCount < rttRing.size) 0 else rttRingPos
            for (i in 0 until rttCount) {
                hist[i] = rttRing[(start + i) % rttRing.size]
            }
            val rttSnap = RttSnapshot(
                samples = rttSamples,
                lastMs = rttLast,
                minMs = if (rttSamples > 0) rttMin else 0.0,
                avgMs = if (rttSamples > 0) rttSum / rttSamples else 0.0,
                maxMs = rttMax,
                history = hist
            )
            snapshot = DashboardState(
                linkState = linkState,
                statusDetail = statusDetail,
                wsEndpoint = endpoint(),
                sessionId = sessionId,
                host = hostSnapshot,
                hardware = hardware,
                battery = batterySnapshot,
                appMemMb = DeviceInfo.readAppPssMb(),
                rtt = rttSnap,
                lastActionResult = lastActionResult,
                messagesSent = sentCount.get(),
                messagesRecv = recvCount.get(),
                recentLogs = logRing.toList(),
                orientation = orientationLabel,
                metrics = latestMetrics,
                controlState = latestControlState
            )
        }
        mainHandler.post { onStateChanged(snapshot) }
    }
}
