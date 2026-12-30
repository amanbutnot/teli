package com.dockpanel.android.core

import android.content.Context
import com.dockpanel.android.layout.DockPanelConfig
import org.json.JSONObject
import java.io.File

/**
 * Atomic local persistence for the last-known-good DockPanelConfig and local UI state.
 */
class ConfigStore(context: Context) {
    private val file = File(context.filesDir, "dashboard-config.json")
    private val tmpFile = File(context.filesDir, "dashboard-config.json.tmp")
    private val localPrefs = context.getSharedPreferences("dockpanel_local_controls", Context.MODE_PRIVATE)

    fun loadLastValid(): DockPanelConfig {
        return try {
            if (!file.exists()) return DockPanelConfig.defaultConfig()
            val text = file.readText(Charsets.UTF_8)
            val obj = JSONObject(text)
            DockPanelConfig.parseAndValidate(obj).getOrElse { DockPanelConfig.defaultConfig() }
        } catch (_: Throwable) {
            DockPanelConfig.defaultConfig()
        }
    }

    fun saveAtomic(config: DockPanelConfig): Boolean {
        return try {
            val json = config.toJson().toString()
            tmpFile.writeText(json, Charsets.UTF_8)
            if (tmpFile.renameTo(file)) {
                true
            } else {
                file.writeText(json, Charsets.UTF_8)
                tmpFile.delete()
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun loadLocalFloat(key: String, default: Float): Float = localPrefs.getFloat(key, default)
    fun saveLocalFloat(key: String, value: Float) {
        localPrefs.edit().putFloat(key, value).apply()
    }

    fun loadAllLocalFloats(): Map<String, Float> {
        val out = HashMap<String, Float>()
        for ((k, v) in localPrefs.all) {
            if (v is Float) out[k] = v
        }
        return out
    }
}
