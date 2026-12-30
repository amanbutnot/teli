package com.dockpanel.android.core

import org.json.JSONArray
import org.json.JSONObject

data class AudioSnapshot(
    val available: Boolean = false,
    val volumePct: Int = -1,
    val muted: Boolean = false,
    val canSetVol: Boolean = false,
    val canSetMute: Boolean = false,
    val deviceName: String = ""
)

data class AppStateRow(
    val name: String,
    val installed: Boolean,
    val running: Boolean
)

data class ControlStateSnapshot(
    val audio: AudioSnapshot = AudioSnapshot(),
    val accessibilityOk: Boolean = false,
    val apps: List<AppStateRow> = emptyList(),
    val ts: Long = 0L
) {
    companion object {
        fun parse(obj: JSONObject): ControlStateSnapshot {
            val aObj = obj.optJSONObject("audio")
            val audio = if (aObj != null) {
                AudioSnapshot(
                    available = aObj.optBoolean("available", false),
                    volumePct = aObj.optInt("volumePct", -1),
                    muted = aObj.optBoolean("muted", false),
                    canSetVol = aObj.optBoolean("canSetVol", false),
                    canSetMute = aObj.optBoolean("canSetMute", false),
                    deviceName = aObj.optString("deviceName", "")
                )
            } else AudioSnapshot()

            val appsArr = obj.optJSONArray("apps") ?: JSONArray()
            val apps = ArrayList<AppStateRow>(appsArr.length())
            for (i in 0 until appsArr.length()) {
                val o = appsArr.optJSONObject(i) ?: continue
                apps.add(
                    AppStateRow(
                        name = o.optString("name", ""),
                        installed = o.optBoolean("installed", false),
                        running = o.optBoolean("running", false)
                    )
                )
            }
            return ControlStateSnapshot(
                audio = audio,
                accessibilityOk = obj.optBoolean("accessibilityOk", false),
                apps = apps,
                ts = obj.optLong("ts", 0L)
            )
        }
    }
}
