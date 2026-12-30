package com.dockpanel.android.widgets

import android.graphics.Canvas
import android.graphics.RectF
import android.view.MotionEvent
import com.dockpanel.android.core.DashboardState
import com.dockpanel.android.layout.DockPanelConfig
import com.dockpanel.android.layout.WidgetConfig
import com.dockpanel.android.render.PerfTracker
import com.dockpanel.android.render.Primitives
import com.dockpanel.android.render.Typography
import com.dockpanel.android.theme.ThemeTokens

interface WidgetCallbacks {
    fun onAction(actionId: String)
    fun onActionWithParams(actionId: String, params: Map<String, String>) {}
    fun onTouchpadEvent(kind: String, dx: Float, dy: Float, button: Int, count: Int) {}
    fun onToggleConfig(key: String)
    fun onLocalControlChanged(widgetId: String, value: Float)
    fun onHaptic(strong: Boolean = false)
    fun onRequestRedraw()
    fun onRequestSmoothFrame() {}
    fun onNavigate(pageId: String)
}

class WidgetRenderContext(
    val density: Float,
    val primitives: Primitives,
    val typography: Typography,
    val perf: PerfTracker,
    val callbacks: WidgetCallbacks
) {
    fun dp(v: Float): Float = v * density
}

class WidgetState(
    var dashboard: DashboardState,
    var config: DockPanelConfig,
    var localValues: Map<String, Float>
)

/**
 * Modular widget lifecycle contract.
 * Widgets never own WebSocket connections or perform network I/O.
 */
interface WidgetInstance {
    val widgetConfig: WidgetConfig
    val bounds: RectF
    var visible: Boolean

    fun onCreate(ctx: WidgetRenderContext) {}
    fun onLayout(rect: RectF) { bounds.set(rect) }
    fun onDataUpdate(state: WidgetState) {}
    fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState)
    /** Returns true if this widget claims the touch sequence (preventing page swipe). */
    fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean = false
    fun onLongPress(ctx: WidgetRenderContext, state: WidgetState): Boolean = false
    fun onVisible() { visible = true }
    fun onHidden() { visible = false }
    fun onDispose() {}
}

typealias WidgetFactory = (WidgetConfig) -> WidgetInstance

class WidgetRegistry {
    private val factories = HashMap<String, WidgetFactory>()

    fun register(type: String, factory: WidgetFactory) {
        factories[type] = factory
    }

    fun create(config: WidgetConfig): WidgetInstance {
        val f = factories[config.type]
        return if (f != null) f(config) else PlaceholderWidget(config)
    }
}
