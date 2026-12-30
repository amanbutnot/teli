package com.dockpanel.android

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import com.dockpanel.android.ambient.AmbientState
import com.dockpanel.android.ambient.CanvasScreensaverView
import com.dockpanel.android.ambient.GLScreensaverView
import com.dockpanel.android.ambient.ScreensaverCatalog
import com.dockpanel.android.ambient.ScreensaverParams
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
    private var saverCanvasView: CanvasScreensaverView? = null
    private var saverGLView: GLScreensaverView? = null
    private var displayView: com.dockpanel.android.display.DisplayHostView? = null
    private var saverParams = ScreensaverParams()
    private var ambientState = AmbientState.DASHBOARD_ACTIVE
    private var lastTouchMs = SystemClock.elapsedRealtime()
    private var savedBrightness = -1f
    private var latestBatTempC = 0f
    private var latestMacIdleSec = 0.0
    private var saverEnteredAtMs = 0L
    private var displayStreamingActive = false
    private var latestCpuLabel = ""
    private var latestTempLabel = ""
    private val ambientHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val idleWatchdog = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val phoneIdleSec = (now - lastTouchMs) / 1000.0
            val timeout = saverParams.idleTimeoutSec.toDouble()
            val shouldEnter = when {
                !saverParams.idleEnabled || displayStreamingActive -> false
                saverParams.activationMode == "disabled" || saverParams.activationMode == "manual" -> false
                saverParams.activationMode == "mac_idle" -> latestMacIdleSec >= timeout
                saverParams.activationMode == "both" -> phoneIdleSec >= timeout && latestMacIdleSec >= timeout
                saverParams.activationMode == "either" -> phoneIdleSec >= timeout || latestMacIdleSec >= timeout
                else -> phoneIdleSec >= timeout // phone_idle
            }
            if (ambientState == AmbientState.DASHBOARD_ACTIVE && shouldEnter) {
                enterScreensaver(saverParams.id, saverParams.variant)
            }
            if (ambientState == AmbientState.SCREENSAVER_ACTIVE) {
                // Thermal guard: switch to lightweight clock if Vivo battery gets warm
                val guard = latestBatTempC >= saverParams.thermalLimitC
                if (guard) {
                    enterScreensaver("dot_matrix_clock", "mono")
                }
                val isGl = ScreensaverCatalog.byId(saverParams.id).isGL
                val fps = if (isGl) (saverGLView?.measuredFps ?: 0.0) else (saverCanvasView?.measuredFps ?: 0.0)
                val fms = if (isGl) (saverGLView?.lastFrameMs ?: 0f) else 0f
                val ageMs = now - saverEnteredAtMs
                val fpsState = when {
                    ageMs < 900L || fps <= 0.1 -> "warming_up"
                    ageMs < 2200L -> "measuring"
                    else -> "ready"
                }
                if (::connectionManager.isInitialized) {
                    connectionManager.sendScreensaverState(true, ambientState.name, saverParams.id, saverParams.variant, fps, fms, latestBatTempC, guard, fpsState)
                }
            }
            ambientHandler.postDelayed(this, 2000L)
        }
    }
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
                latestBatTempC = state.battery.tempC
                state.metrics?.cpu?.let { if (it.available) latestCpuLabel = String.format(java.util.Locale.US, "CPU %.0f%%", it.totalPct) }
                state.metrics?.thermal?.let { if (it.sensorsAvailable) latestTempLabel = String.format(java.util.Locale.US, "%.0f°C", it.selectedCelsius) }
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
            },
            onScreensaverCmd = { payload -> handleScreensaverCmd(payload) },
            onScreensaverConfig = { payload -> handleScreensaverConfig(payload) },
            onDisplayCmd = { payload -> handleDisplayCmd(payload) }
        )
        connectionManager.updateOrientation(currentOrientationLabel(resources.configuration))
        connectionManager.start()
        ambientHandler.postDelayed(idleWatchdog, 2000L)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastTouchMs = SystemClock.elapsedRealtime()
        if (ambientState == AmbientState.SCREENSAVER_ACTIVE && saverGLView?.visibility == View.VISIBLE) {
            saverGLView?.let { gv ->
                gv.touchX = (ev.x / gv.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                gv.touchY = (ev.y / gv.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                gv.touchActive = if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) 0f else 1f
            }
            val meta = ScreensaverCatalog.byId(saverParams.id)
            if (!meta.interactive && ev.actionMasked == MotionEvent.ACTION_UP && saverParams.exitOnTap) {
                exitScreensaver()
                return true
            }
            if (meta.interactive && ev.actionMasked == MotionEvent.ACTION_UP && ev.y < 48f * resources.displayMetrics.density) {
                exitScreensaver()
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun handleDisplayCmd(payload: JSONObject) {
        val action = payload.optString("action", "open")
        if (action == "close") {
            exitDisplayMode()
        } else {
            enterDisplayMode(payload.optInt("width", 1280), payload.optInt("height", 720))
        }
    }

    private fun enterDisplayMode(width: Int, height: Int) {
        exitScreensaver()
        displayStreamingActive = true
        glassView?.onPause()
        dashboardView.visibility = View.GONE
        var dv = displayView
        if (dv == null) {
            dv = com.dockpanel.android.display.DisplayHostView(
                this,
                onTouchpadEvent = { k, dx, dy, btn, cnt -> onTouchpadEvent(k, dx, dy, btn, cnt) },
                onExit = { exitDisplayMode() }
            )
            rootContainer.addView(dv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            displayView = dv
        }
        dv.visibility = View.VISIBLE
        dv.bringToFront()
        dv.startSession(width, height)
    }

    private fun exitDisplayMode() {
        if (!displayStreamingActive && displayView == null) return
        displayStreamingActive = false
        displayView?.stopSession()
        displayView?.visibility = View.GONE
        dashboardView.visibility = View.VISIBLE
        if (ThemeCatalog.byId(currentConfig.activeThemeId).glassEnabled) {
            glassView?.onResume()
        }
        lastTouchMs = SystemClock.elapsedRealtime()
        dashboardView.invalidate()
    }

    private fun handleScreensaverCmd(payload: JSONObject) {
        when (payload.optString("cmd", "start")) {
            "stop" -> exitScreensaver()
            "next" -> {
                val n = ScreensaverCatalog.step(saverParams.id, 1)
                enterScreensaver(n.id, n.defaultVariant)
            }
            "prev" -> {
                val p = ScreensaverCatalog.step(saverParams.id, -1)
                enterScreensaver(p.id, p.defaultVariant)
            }
            else -> {
                val id = payload.optString("id", saverParams.id)
                val meta = ScreensaverCatalog.byId(id)
                val requestedVariant = payload.optString("variant", "")
                val variant = if (requestedVariant.isNotEmpty()) requestedVariant else meta.defaultVariant
                val overlay = payload.optString("overlay", saverParams.overlay)
                val quality = payload.optString("quality", saverParams.quality)
                val greeting = payload.optString("greeting", saverParams.greeting)
                val seed = payload.optInt("seed", saverParams.seed)
                val activeStyle = ThemeCatalog.byId(currentConfig.activeThemeId).style
                saverParams = saverParams.copy(
                    id = meta.id, variant = variant, overlay = overlay, quality = quality,
                    greeting = greeting, seed = seed, activeThemeStyle = activeStyle
                )
                enterScreensaver(meta.id, variant)
            }
        }
    }

    private fun handleScreensaverConfig(p: JSONObject) {
        saverParams = saverParams.copy(
            id = p.optString("activeId", saverParams.id),
            variant = p.optString("activeVariant", saverParams.variant),
            quality = p.optString("qualityProfile", saverParams.quality),
            overlay = p.optString("overlayMode", saverParams.overlay),
            greeting = p.optString("customGreeting", saverParams.greeting),
            seed = p.optInt("genArtSeed", saverParams.seed),
            idleEnabled = p.optBoolean("idleEnabled", saverParams.idleEnabled),
            idleTimeoutSec = p.optInt("idleTimeoutSec", saverParams.idleTimeoutSec),
            activationMode = p.optString("activationMode", saverParams.activationMode),
            nightDim = p.optBoolean("nightDimEnabled", saverParams.nightDim),
            nightBrightness = p.optDouble("nightBrightness", saverParams.nightBrightness.toDouble()).toFloat(),
            exitOnTap = p.optBoolean("exitOnTap", saverParams.exitOnTap),
            thermalWarnC = p.optDouble("thermalWarnC", saverParams.thermalWarnC.toDouble()).toFloat(),
            thermalLimitC = p.optDouble("thermalLimitC", saverParams.thermalLimitC.toDouble()).toFloat()
        )
        if (ambientState == AmbientState.SCREENSAVER_ACTIVE) {
            enterScreensaver(saverParams.id, saverParams.variant)
        }
    }

    private fun enterScreensaver(id: String, variant: String) {
        val meta = ScreensaverCatalog.byId(id)
        val effQuality = if (latestBatTempC >= saverParams.thermalWarnC) "eco" else saverParams.quality
        val activeStyle = ThemeCatalog.byId(currentConfig.activeThemeId).style
        saverParams = saverParams.copy(id = meta.id, variant = variant, activeThemeStyle = activeStyle)
        saverEnteredAtMs = SystemClock.elapsedRealtime()
        ambientState = AmbientState.SCREENSAVER_ACTIVE

        // Save & optionally dim window brightness (restored cleanly on exit)
        if (savedBrightness < 0f) savedBrightness = window.attributes.screenBrightness
        if (saverParams.nightDim) {
            val lp = window.attributes
            lp.screenBrightness = saverParams.nightBrightness.coerceIn(0.05f, 1f)
            window.attributes = lp
        }

        // Pause dashboard Liquid Glass GL while ambient display runs (prevents dual GL contention)
        glassView?.onPause()
        dashboardView.visibility = View.GONE

        if (meta.isGL) {
            saverCanvasView?.stopLoop()
            saverCanvasView?.visibility = View.GONE
            var gv = saverGLView
            if (gv == null) {
                gv = GLScreensaverView(this)
                rootContainer.addView(gv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                saverGLView = gv
            }
            gv.select(meta.id, variant, effQuality)
            gv.visibility = View.VISIBLE
            gv.onResume()
            // For liquid_time, float a crisp transparent clock overlay over the live GL optical lens!
            if (meta.id == "liquid_time") {
                var lo = saverCanvasView
                if (lo == null) {
                    lo = CanvasScreensaverView(this) { exitScreensaver() }
                    rootContainer.addView(lo, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    saverCanvasView = lo
                }
                lo.configure(saverParams.copy(id = "liquid_time_overlay", quality = effQuality), latestCpuLabel, latestTempLabel)
                lo.visibility = View.VISIBLE
                lo.bringToFront()
                lo.startLoop()
            }
        } else {
            saverGLView?.onPause()
            saverGLView?.visibility = View.GONE
            var cv = saverCanvasView
            if (cv == null) {
                cv = CanvasScreensaverView(this) { exitScreensaver() }
                rootContainer.addView(cv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                saverCanvasView = cv
            }
            cv.configure(saverParams.copy(quality = effQuality), latestCpuLabel, latestTempLabel)
            cv.visibility = View.VISIBLE
            cv.startLoop()
        }
        if (::connectionManager.isInitialized) {
            connectionManager.sendScreensaverState(true, ambientState.name, meta.id, variant, 0.0, 0f, latestBatTempC, latestBatTempC >= saverParams.thermalLimitC, "warming_up")
        }
    }

    private fun exitScreensaver() {
        if (ambientState == AmbientState.DASHBOARD_ACTIVE) return
        ambientState = AmbientState.DASHBOARD_ACTIVE
        lastTouchMs = SystemClock.elapsedRealtime()
        saverCanvasView?.stopLoop()
        saverCanvasView?.visibility = View.GONE
        saverGLView?.onPause()
        saverGLView?.visibility = View.GONE
        dashboardView.visibility = View.VISIBLE
        glassView?.onResume()
        if (savedBrightness >= -1f && saverParams.nightDim) {
            val lp = window.attributes
            lp.screenBrightness = savedBrightness
            window.attributes = lp
            savedBrightness = -1f
        }
        if (::connectionManager.isInitialized) {
            connectionManager.sendScreensaverState(false, ambientState.name, saverParams.id, saverParams.variant, 0.0, 0f, latestBatTempC, false)
        }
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
        ambientHandler.removeCallbacks(idleWatchdog)
        saverCanvasView?.stopLoop()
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
