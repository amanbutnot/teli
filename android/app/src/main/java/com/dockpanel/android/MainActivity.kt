package com.dockpanel.android

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import com.dockpanel.android.core.ConfigStore
import com.dockpanel.android.core.ConnectionManager
import com.dockpanel.android.core.DeviceInfo
import com.dockpanel.android.core.PrefsStore
import com.dockpanel.android.layout.DockPanelConfig
import com.dockpanel.android.render.LiquidGlassView
import com.dockpanel.android.theme.ThemeCatalog
import com.dockpanel.android.theme.ThemeTokens
import com.dockpanel.android.ui.DashboardView
import org.json.JSONObject

class MainActivity : Activity(), DashboardView.HostCallbacks {

    private lateinit var rootContainer: FrameLayout
    private var glassView: LiquidGlassView? = null
    private lateinit var dashboardView: DashboardView
    private lateinit var connectionManager: ConnectionManager
    private lateinit var configStore: ConfigStore
    private lateinit var currentConfig: DockPanelConfig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveMode()

        val prefs = PrefsStore(applicationContext)
        configStore = ConfigStore(applicationContext)
        currentConfig = configStore.loadLastValid()
        applyRequestedOrientation(currentConfig.orientationMode)

        val hw = DeviceInfo.readHardwareProfile(applicationContext)

        rootContainer = FrameLayout(this)
        dashboardView = DashboardView(this, this)
        rootContainer.addView(
            dashboardView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setContentView(rootContainer)
        dashboardView.applyConfig(currentConfig, configStore.loadAllLocalFloats())

        connectionManager = ConnectionManager(
            context = applicationContext,
            prefs = prefs,
            hardware = hw,
            onStateChanged = { state ->
                dashboardView.updateState(state)
            },
            onConfigSync = { payload ->
                handleConfigSync(payload)
            },
            onNavigate = { pageId ->
                dashboardView.navigateToPage(pageId, animate = true)
            },
            onThemeUpdate = { themeId ->
                updateLocalConfig(currentConfig.copy(activeThemeId = themeId))
                dashboardView.showToast("Theme: ${ThemeCatalog.byId(themeId).name}")
            }
        )
        connectionManager.updateOrientation(currentOrientationLabel(resources.configuration))
        connectionManager.start()
    }

    private fun handleConfigSync(payload: JSONObject): ConnectionManager.ConfigSyncResult {
        val t0 = SystemClock.elapsedRealtime()
        val parsed = DockPanelConfig.parseAndValidate(payload)
        return if (parsed.isSuccess) {
            val next = parsed.getOrThrow()
            configStore.saveAtomic(next)
            val elapsed = SystemClock.elapsedRealtime() - t0
            runOnUiThread {
                val orientChanged = next.orientationMode != currentConfig.orientationMode
                currentConfig = next
                if (orientChanged) {
                    applyRequestedOrientation(next.orientationMode)
                }
                dashboardView.applyConfig(next)
                dashboardView.showToast("Synced rev ${next.revision}")
            }
            ConnectionManager.ConfigSyncResult(
                ok = true,
                revision = next.revision,
                error = "",
                rolledBack = false,
                applyMs = elapsed
            )
        } else {
            val errMsg = parsed.exceptionOrNull()?.message ?: "Invalid configuration"
            val rev = payload.optInt("revision", -1)
            runOnUiThread {
                dashboardView.showToast("Config rejected — kept rev ${currentConfig.revision}", isError = true)
            }
            ConnectionManager.ConfigSyncResult(
                ok = false,
                revision = rev,
                error = errMsg,
                rolledBack = true,
                applyMs = SystemClock.elapsedRealtime() - t0
            )
        }
    }

    private fun updateLocalConfig(next: DockPanelConfig) {
        currentConfig = next
        configStore.saveAtomic(next)
        dashboardView.applyConfig(next)
    }

    private fun applyRequestedOrientation(mode: String) {
        val target = when (mode) {
            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
        if (requestedOrientation != target) {
            requestedOrientation = target
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
        glassView?.onResume()
        if (::connectionManager.isInitialized) {
            connectionManager.updateScreenState(true)
        }
    }

    override fun onPause() {
        glassView?.onPause()
        if (::connectionManager.isInitialized) {
            connectionManager.updateScreenState(false)
        }
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::connectionManager.isInitialized) {
            connectionManager.updateOrientation(currentOrientationLabel(newConfig))
        }
    }

    override fun onDestroy() {
        if (::connectionManager.isInitialized) {
            connectionManager.stop()
        }
        super.onDestroy()
    }

    override fun onActionRequested(actionId: String) {
        when (actionId) {
            "local.ping" -> {
                connectionManager.triggerPing()
                dashboardView.showToast("Ping sent")
            }
            "dockpanel.test.ping_mac" -> {
                connectionManager.triggerTestAction()
                dashboardView.showToast("Sent test action")
            }
            "local.toggle_theme" -> {
                val nextId = ThemeCatalog.nextThemeId(currentConfig.activeThemeId)
                updateLocalConfig(currentConfig.copy(activeThemeId = nextId))
                dashboardView.showToast("Theme: ${ThemeCatalog.byId(nextId).name}")
            }
            "local.open_diagnostics" -> {
                dashboardView.navigateToPage("diagnostics", animate = true)
            }
            else -> {
                if (actionId.isNotEmpty()) {
                    connectionManager.triggerAction(actionId, emptyMap())
                    dashboardView.showToast(actionId.substringAfterLast('.'))
                }
            }
        }
    }

    override fun onActionWithParams(actionId: String, params: Map<String, String>) {
        connectionManager.triggerAction(actionId, params)
    }

    override fun onTouchpadEvent(kind: String, dx: Float, dy: Float, button: Int, count: Int) {
        connectionManager.sendTouchpadEvent(kind, dx, dy, button, count)
    }

    override fun onToggleConfig(key: String) {
        val next = when (key) {
            "hapticsEnabled" -> currentConfig.copy(hapticsEnabled = !currentConfig.hapticsEnabled)
            "reducedMotion" -> currentConfig.copy(reducedMotion = !currentConfig.reducedMotion)
            "previewSampleData" -> currentConfig.copy(previewSampleData = !currentConfig.previewSampleData)
            else -> currentConfig
        }
        if (next != currentConfig) {
            updateLocalConfig(next)
            val label = when (key) {
                "hapticsEnabled" -> "Haptics: ${if (next.hapticsEnabled) "ON" else "OFF"}"
                "reducedMotion" -> "Calm Motion: ${if (next.reducedMotion) "ON" else "OFF"}"
                "previewSampleData" -> "Preview Data: ${if (next.previewSampleData) "ON (DEV)" else "OFF"}"
                else -> key
            }
            dashboardView.showToast(label)
        }
    }

    override fun onLocalValueChanged(widgetId: String, value: Float) {
        configStore.saveLocalFloat(widgetId, value)
    }

    override fun onPageChanged(pageId: String) {
        if (currentConfig.activePageId != pageId) {
            currentConfig = currentConfig.copy(activePageId = pageId)
            configStore.saveAtomic(currentConfig)
        }
        if (::connectionManager.isInitialized) {
            connectionManager.subscribeForPage(pageId)
        }
    }

    override fun onFpsMeasured(fps: Double) {
        if (::connectionManager.isInitialized) {
            connectionManager.updateRenderFps(fps)
        }
    }

    override fun onGlassSurfaceUpdate(theme: ThemeTokens, rects: List<RectF>, radiiPx: FloatArray, viewW: Float, viewH: Float) {
        if (!theme.glassEnabled) {
            val existing = glassView
            if (existing != null) {
                existing.onPause()
                rootContainer.removeView(existing)
                glassView = null
            }
            return
        }
        var gv = glassView
        if (gv == null) {
            gv = LiquidGlassView(this)
            rootContainer.addView(
                gv,
                0,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            glassView = gv
        }
        gv.configure(
            backgroundName = theme.glassBackground,
            qualityName = theme.glassQuality,
            refraction = theme.glassRefraction,
            blur = theme.glassBlur,
            thickness = theme.glassThickness,
            dispersion = theme.glassDispersion,
            highlight = theme.glassHighlight,
            opacity = theme.glassOpacity
        )
        gv.setGlassRects(rects, radiiPx, viewW, viewH)
    }

    override fun onGlassTouch(x: Float, y: Float, active: Float) {
        val gv = glassView ?: return
        gv.touchX = x
        gv.touchY = y
        gv.touchActive = active
        gv.requestRender()
    }

    private fun currentOrientationLabel(config: Configuration): String {
        return if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}
