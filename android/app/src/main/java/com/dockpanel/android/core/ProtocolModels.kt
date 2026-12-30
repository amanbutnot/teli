package com.dockpanel.android.core

import org.json.JSONArray
import org.json.JSONObject

object Protocol {
    const val VERSION = 1

    const val TYPE_HELLO = "hello"
    const val TYPE_HELLO_ACK = "hello_ack"
    const val TYPE_PING = "ping"
    const val TYPE_PONG = "pong"
    const val TYPE_HOST_STATUS = "host_status"
    const val TYPE_DEVICE_STATUS = "device_status"
    const val TYPE_ACTION = "action"
    const val TYPE_ACTION_RESULT = "action_result"
    const val TYPE_ACK = "ack"
    const val TYPE_ERROR = "error"
    const val TYPE_CONFIG_SYNC = "config_sync"
    const val TYPE_CONFIG_ACK = "config_ack"
    const val TYPE_THEME_UPDATE = "theme_update"
    const val TYPE_NAVIGATE = "navigate"
    const val TYPE_METRICS_SUBSCRIBE = "metrics_subscribe"
    const val TYPE_METRICS_FRAME = "metrics_frame"
    const val TYPE_CONTROL_STATE = "control_state"
    const val TYPE_TOUCHPAD_EVENT = "touchpad_event"

    fun encode(type: String, id: String, replyTo: String = "", payload: JSONObject? = null): String {
        val env = JSONObject()
        env.put("v", VERSION)
        env.put("type", type)
        env.put("id", id)
        env.put("ts", System.currentTimeMillis())
        if (replyTo.isNotEmpty()) env.put("replyTo", replyTo)
        if (payload != null) env.put("payload", payload)
        return env.toString()
    }

    fun buildHello(deviceId: String, hw: HardwareProfile): JSONObject {
        val caps = JSONArray()
        caps.put("canvas")
        caps.put("touch")
        caps.put("battery")
        if (hw.glesVersion.contains("OpenGL ES", ignoreCase = true)) {
            caps.put("gles2")
        }
        return JSONObject().apply {
            put("role", "android")
            put("protocolVersion", VERSION)
            put("minProtocolVersion", VERSION)
            put("deviceId", deviceId)
            put("model", hw.model)
            put("manufacturer", hw.manufacturer)
            put("androidVersion", hw.androidVersion)
            put("sdkInt", hw.sdkInt)
            put("appVersion", hw.appVersion)
            put("abi", hw.abi)
            put("screenWidth", hw.screenWidth)
            put("screenHeight", hw.screenHeight)
            put("densityDpi", hw.densityDpi)
            put("glesVersion", hw.glesVersion)
            put("glesRenderer", hw.glesRenderer)
            put("capabilities", caps)
        }
    }

    fun buildDeviceStatus(
        battery: BatterySnapshot,
        appMemMb: Double,
        orientation: String,
        renderFps: Double,
        screenOn: Boolean,
        lastRttMs: Double
    ): JSONObject {
        return JSONObject().apply {
            put("batteryPct", battery.percent)
            put("charging", battery.charging)
            put("batteryTempC", battery.tempC.toDouble())
            put("batteryVoltageMv", battery.voltageMv)
            put("uptimeSec", DeviceInfo.uptimeSeconds())
            put("appMemMb", appMemMb)
            put("orientation", orientation)
            put("renderFps", renderFps)
            put("screenOn", screenOn)
            put("lastRttMs", lastRttMs)
        }
    }
}
