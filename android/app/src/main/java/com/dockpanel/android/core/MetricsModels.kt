package com.dockpanel.android.core

import org.json.JSONArray
import org.json.JSONObject

data class CpuMetrics(
    val available: Boolean = false,
    val totalPct: Double = 0.0,
    val userPct: Double = 0.0,
    val systemPct: Double = 0.0,
    val idlePct: Double = 0.0,
    val coreCount: Int = 0,
    val perfCores: Int = 0,
    val effCores: Int = 0,
    val perCorePct: FloatArray = FloatArray(0),
    val load1: Double = 0.0,
    val load5: Double = 0.0,
    val load15: Double = 0.0
)

data class MemoryMetrics(
    val available: Boolean = false,
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val usedPct: Double = 0.0,
    val activeBytes: Long = 0L,
    val inactiveBytes: Long = 0L,
    val wiredBytes: Long = 0L,
    val compressedBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val swapTotalBytes: Long = 0L,
    val swapUsedBytes: Long = 0L,
    val pressureLevel: Int = 0,
    val pressureLabel: String = "—"
)

data class GpuMetrics(
    val available: Boolean = false,
    val enabled: Boolean = true,
    val model: String = "—",
    val utilPct: Int = -1,
    val rendererPct: Int = -1,
    val tilerPct: Int = -1,
    val inUseMemBytes: Long = 0L,
    val allocMemBytes: Long = 0L,
    val source: String = ""
)

data class SensorRow(val name: String, val celsius: Double)

data class ThermalMetrics(
    val pressureAvailable: Boolean = false,
    val pressureLevel: Int = -1,
    val pressureLabel: String = "—",
    val sensorsAvailable: Boolean = false,
    val selectedSensor: String = "",
    val selectedCelsius: Double = 0.0,
    val sensors: List<SensorRow> = emptyList(),
    val fanRpmAvailable: Boolean = false
)

data class StorageMetrics(
    val capAvailable: Boolean = false,
    val ioAvailable: Boolean = false,
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val availBytes: Long = 0L,
    val usedPct: Double = 0.0,
    val readBps: Double = 0.0,
    val writeBps: Double = 0.0,
    val totalRead: Long = 0L,
    val totalWritten: Long = 0L
)

data class NetworkMetrics(
    val available: Boolean = false,
    val iface: String = "—",
    val up: Boolean = false,
    val downBps: Double = 0.0,
    val upBps: Double = 0.0,
    val totalRx: Long = 0L,
    val totalTx: Long = 0L,
    val unit: String = "MB/s"
)

data class ProcessRow(
    val pid: Int,
    val name: String,
    val cpuPct: Double,
    val residentBytes: Long
)

data class ProcessesMetrics(
    val available: Boolean = false,
    val topCpu: List<ProcessRow> = emptyList(),
    val topMem: List<ProcessRow> = emptyList(),
    val note: String = ""
)

data class MetricsHistory(
    val cpu: FloatArray = FloatArray(0),
    val mem: FloatArray = FloatArray(0),
    val gpu: FloatArray = FloatArray(0),
    val netDown: FloatArray = FloatArray(0),
    val netUp: FloatArray = FloatArray(0),
    val diskRead: FloatArray = FloatArray(0),
    val diskWrite: FloatArray = FloatArray(0),
    val temp: FloatArray = FloatArray(0)
)

data class MetricsSnapshot(
    val seq: Long = 0L,
    val ts: Long = 0L,
    val receivedAtMs: Long = 0L,
    val uptimeSec: Long = 0L,
    val cpu: CpuMetrics = CpuMetrics(),
    val memory: MemoryMetrics = MemoryMetrics(),
    val gpu: GpuMetrics = GpuMetrics(),
    val thermal: ThermalMetrics = ThermalMetrics(),
    val storage: StorageMetrics = StorageMetrics(),
    val network: NetworkMetrics = NetworkMetrics(),
    val processes: ProcessesMetrics = ProcessesMetrics(),
    val history: MetricsHistory = MetricsHistory()
) {
    fun isStale(nowElapsedMs: Long, thresholdMs: Long = 5000L): Boolean {
        return receivedAtMs <= 0L || (nowElapsedMs - receivedAtMs) > thresholdMs
    }

    companion object {
        fun merge(prev: MetricsSnapshot?, obj: JSONObject, receivedAtMs: Long): MetricsSnapshot {
            val base = prev ?: MetricsSnapshot()
            val cObj = obj.optJSONObject("cpu")
            val mObj = obj.optJSONObject("memory")
            val gObj = obj.optJSONObject("gpu")
            val tObj = obj.optJSONObject("thermal")
            val sObj = obj.optJSONObject("storage")
            val nObj = obj.optJSONObject("network")
            val pObj = obj.optJSONObject("processes")
            val hObj = obj.optJSONObject("history")

            val cpu = if (cObj != null && cObj.optBoolean("available", false)) {
                CpuMetrics(
                    available = true,
                    totalPct = cObj.optDouble("totalPct", 0.0),
                    userPct = cObj.optDouble("userPct", 0.0),
                    systemPct = cObj.optDouble("systemPct", 0.0),
                    idlePct = cObj.optDouble("idlePct", 0.0),
                    coreCount = cObj.optInt("coreCount", 0),
                    perfCores = cObj.optInt("perfCores", 0),
                    effCores = cObj.optInt("effCores", 0),
                    perCorePct = parseFloatArray(cObj.optJSONArray("perCorePct")),
                    load1 = cObj.optDouble("load1", 0.0),
                    load5 = cObj.optDouble("load5", 0.0),
                    load15 = cObj.optDouble("load15", 0.0)
                )
            } else base.cpu

            val mem = if (mObj != null && mObj.optBoolean("available", false)) {
                MemoryMetrics(
                    available = true,
                    totalBytes = mObj.optLong("totalBytes", 0L),
                    usedBytes = mObj.optLong("usedBytes", 0L),
                    usedPct = mObj.optDouble("usedPct", 0.0),
                    activeBytes = mObj.optLong("activeBytes", 0L),
                    inactiveBytes = mObj.optLong("inactiveBytes", 0L),
                    wiredBytes = mObj.optLong("wiredBytes", 0L),
                    compressedBytes = mObj.optLong("compressedBytes", 0L),
                    freeBytes = mObj.optLong("freeBytes", 0L),
                    swapTotalBytes = mObj.optLong("swapTotalBytes", 0L),
                    swapUsedBytes = mObj.optLong("swapUsedBytes", 0L),
                    pressureLevel = mObj.optInt("pressureLevel", 0),
                    pressureLabel = mObj.optString("pressureLabel", "UNKNOWN")
                )
            } else base.memory

            val gpu = if (gObj != null && gObj.has("enabled")) {
                GpuMetrics(
                    available = gObj.optBoolean("available", false),
                    enabled = gObj.optBoolean("enabled", true),
                    model = gObj.optString("model", "Apple GPU"),
                    utilPct = gObj.optInt("utilPct", -1),
                    rendererPct = gObj.optInt("rendererPct", -1),
                    tilerPct = gObj.optInt("tilerPct", -1),
                    inUseMemBytes = gObj.optLong("inUseMemBytes", 0L),
                    allocMemBytes = gObj.optLong("allocMemBytes", 0L),
                    source = gObj.optString("source", "")
                )
            } else base.gpu

            val thermal = if (tObj != null && (tObj.optBoolean("pressureAvailable", false) || tObj.optBoolean("sensorsAvailable", false))) {
                ThermalMetrics(
                    pressureAvailable = tObj.optBoolean("pressureAvailable", false),
                    pressureLevel = tObj.optInt("pressureLevel", -1),
                    pressureLabel = tObj.optString("pressureLabel", "—"),
                    sensorsAvailable = tObj.optBoolean("sensorsAvailable", false),
                    selectedSensor = tObj.optString("selectedSensor", ""),
                    selectedCelsius = tObj.optDouble("selectedCelsius", 0.0),
                    sensors = parseSensors(tObj.optJSONArray("sensors")),
                    fanRpmAvailable = tObj.optBoolean("fanRpmAvailable", false)
                )
            } else base.thermal

            val storage = if (sObj != null && (sObj.optBoolean("capAvailable", false) || sObj.optBoolean("ioAvailable", false))) {
                StorageMetrics(
                    capAvailable = sObj.optBoolean("capAvailable", false),
                    ioAvailable = sObj.optBoolean("ioAvailable", false),
                    totalBytes = sObj.optLong("totalBytes", 0L),
                    usedBytes = sObj.optLong("usedBytes", 0L),
                    availBytes = sObj.optLong("availBytes", 0L),
                    usedPct = sObj.optDouble("usedPct", 0.0),
                    readBps = sObj.optDouble("readBps", 0.0),
                    writeBps = sObj.optDouble("writeBps", 0.0),
                    totalRead = sObj.optLong("totalRead", 0L),
                    totalWritten = sObj.optLong("totalWritten", 0L)
                )
            } else base.storage

            val network = if (nObj != null && nObj.optBoolean("available", false)) {
                NetworkMetrics(
                    available = true,
                    iface = nObj.optString("interface", "—"),
                    up = nObj.optBoolean("up", false),
                    downBps = nObj.optDouble("downBps", 0.0),
                    upBps = nObj.optDouble("upBps", 0.0),
                    totalRx = nObj.optLong("totalRx", 0L),
                    totalTx = nObj.optLong("totalTx", 0L),
                    unit = nObj.optString("unit", "MB/s")
                )
            } else base.network

            val procs = if (pObj != null && pObj.optBoolean("available", false)) {
                ProcessesMetrics(
                    available = true,
                    topCpu = parseProcs(pObj.optJSONArray("topCpu")),
                    topMem = parseProcs(pObj.optJSONArray("topMem")),
                    note = pObj.optString("note", "")
                )
            } else base.processes

            val hist = if (hObj != null) {
                MetricsHistory(
                    cpu = if (hObj.has("cpu")) parseFloatArray(hObj.optJSONArray("cpu")) else base.history.cpu,
                    mem = if (hObj.has("mem")) parseFloatArray(hObj.optJSONArray("mem")) else base.history.mem,
                    gpu = if (hObj.has("gpu")) parseFloatArray(hObj.optJSONArray("gpu")) else base.history.gpu,
                    netDown = if (hObj.has("netDown")) parseFloatArray(hObj.optJSONArray("netDown")) else base.history.netDown,
                    netUp = if (hObj.has("netUp")) parseFloatArray(hObj.optJSONArray("netUp")) else base.history.netUp,
                    diskRead = if (hObj.has("diskRead")) parseFloatArray(hObj.optJSONArray("diskRead")) else base.history.diskRead,
                    diskWrite = if (hObj.has("diskWr")) parseFloatArray(hObj.optJSONArray("diskWr")) else base.history.diskWrite,
                    temp = if (hObj.has("temp")) parseFloatArray(hObj.optJSONArray("temp")) else base.history.temp
                )
            } else base.history

            return MetricsSnapshot(
                seq = obj.optLong("seq", base.seq),
                ts = obj.optLong("ts", base.ts),
                receivedAtMs = receivedAtMs,
                uptimeSec = obj.optLong("uptimeSec", base.uptimeSec),
                cpu = cpu,
                memory = mem,
                gpu = gpu,
                thermal = thermal,
                storage = storage,
                network = network,
                processes = procs,
                history = hist
            )
        }

        private fun parseFloatArray(arr: JSONArray?): FloatArray {
            if (arr == null || arr.length() == 0) return FloatArray(0)
            val out = FloatArray(arr.length())
            for (i in 0 until arr.length()) out[i] = arr.optDouble(i, 0.0).toFloat()
            return out
        }

        private fun parseSensors(arr: JSONArray?): List<SensorRow> {
            if (arr == null || arr.length() == 0) return emptyList()
            val out = ArrayList<SensorRow>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(SensorRow(o.optString("name", "sensor"), o.optDouble("celsius", 0.0)))
            }
            return out
        }

        private fun parseProcs(arr: JSONArray?): List<ProcessRow> {
            if (arr == null || arr.length() == 0) return emptyList()
            val out = ArrayList<ProcessRow>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    ProcessRow(
                        pid = o.optInt("pid", 0),
                        name = o.optString("name", "?"),
                        cpuPct = o.optDouble("cpuPct", 0.0),
                        residentBytes = o.optLong("residentBytes", 0L)
                    )
                )
            }
            return out
        }
    }
}
