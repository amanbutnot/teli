package com.dockpanel.android.core

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

class PrefsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("dockpanel_prefs", Context.MODE_PRIVATE)

    var host: String
        get() = prefs.getString(KEY_HOST, "127.0.0.1") ?: "127.0.0.1"
        set(value) { prefs.edit().putString(KEY_HOST, value).apply() }

    var port: Int
        get() = prefs.getInt(KEY_PORT, 8765)
        set(value) { prefs.edit().putInt(KEY_PORT, value).apply() }

    val deviceId: String
        get() {
            val existing = prefs.getString(KEY_DEVICE_ID, null)
            if (existing != null && existing.isNotEmpty()) return existing
            val generated = "dp-" + UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            return generated
        }

    companion object {
        private const val KEY_HOST = "ws_host"
        private const val KEY_PORT = "ws_port"
        private const val KEY_DEVICE_ID = "device_id"
    }
}
