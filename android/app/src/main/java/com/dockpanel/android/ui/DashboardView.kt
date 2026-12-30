package com.dockpanel.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.dockpanel.android.core.DashboardState
import com.dockpanel.android.core.LinkState
import com.dockpanel.android.layout.ComputedBounds
import com.dockpanel.android.layout.DockPanelConfig
import com.dockpanel.android.layout.LayoutEngine
import com.dockpanel.android.layout.PageConfig
import com.dockpanel.android.render.AnimationScheduler
import com.dockpanel.android.render.PerfTracker
import com.dockpanel.android.render.Primitives
import com.dockpanel.android.render.ThemeOverviewRenderer
import com.dockpanel.android.render.Typography
import com.dockpanel.android.theme.ThemeResolver
import com.dockpanel.android.theme.ThemeTokens
import com.dockpanel.android.widgets.WidgetCallbacks
import com.dockpanel.android.widgets.WidgetInstance
import com.dockpanel.android.widgets.WidgetRegistry
import com.dockpanel.android.widgets.WidgetRenderContext
import com.dockpanel.android.widgets.WidgetState
import java.util.Locale
import kotlin.math.abs

class DashboardView(
    context: Context,
    private val hostCallbacks: HostCallbacks
) : View(context), WidgetCallbacks {

    interface HostCallbacks {
        fun onActionRequested(actionId: String)
        fun onActionWithParams(actionId: String, params: Map<String, String>)
        fun onTouchpadEvent(kind: String, dx: Float, dy: Float, button: Int, count: Int)
        fun onToggleConfig(key: String)
        fun onLocalValueChanged(widgetId: String, value: Float)
        fun onPageChanged(pageId: String)
        fun onFpsMeasured(fps: Double)
        fun onGlassSurfaceUpdate(theme: ThemeTokens, rects: List<RectF>, radiiPx: FloatArray, viewW: Float, viewH: Float)
        fun onGlassTouch(x: Float, y: Float, active: Float)
    }

    private val density = resources.displayMetrics.density
    private val layoutEngine = LayoutEngine(density)
    private val primitives = Primitives(density)
    private val typography = Typography(density)
    private val overviewRenderer = ThemeOverviewRenderer(density)
    val perf = PerfTracker()
    private val themeResolver = ThemeResolver()
    private val pageRenderer = com.dockpanel.android.render.ThemePageRenderer(density)
    private var lastThemeBounds: com.dockpanel.android.render.ThemeBounds? = null
    private val glassRectsBuf = ArrayList<RectF>(8)
    private val glassRadiiBuf = ArrayList<Float>(8)
    private val anim = AnimationScheduler(this)
    private val widgetRegistry = WidgetRegistry().also {
        com.dockpanel.android.widgets.registerCoreWidgets(it)
        com.dockpanel.android.widgets.registerDetailWidgets(it)
        com.dockpanel.android.widgets.registerHeroWidgets(it)
        com.dockpanel.android.widgets.registerControlDeckWidgets(it)
        com.dockpanel.android.widgets.registerTouchpadWidgets(it)
    }
    private val smoothFrameRunnable = Runnable {
        smoothFrameScheduled = false
        invalidate()
    }
    private var smoothFrameScheduled = false
    private val statusClockFmt = java.text.SimpleDateFormat("HH:mm", Locale.US)
    private val statusClockDate = java.util.Date()
    private val renderCtx = WidgetRenderContext(density, primitives, typography, perf, this)

    private val uiHandler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var config: DockPanelConfig = DockPanelConfig.defaultConfig()
    private var dashboardState: DashboardState? = null
    private var localValues: MutableMap<String, Float> = HashMap()

    private var activePageIndex: Int = 0
    private var pageWidgets: List<WidgetInstance> = emptyList()
    private var layoutBounds: ComputedBounds? = null
    private var lastGridKey: String = ""

    // Nav hit rects (reused)
    private val navHitRects = ArrayList<RectF>(6)
    private val statusDiagRect = RectF()
    private val toastRect = RectF()

    // Animations
    private var pageOffsetPx = 0f
    private var pageAlpha = 1f
    private var statusToast: String? = null
    private var statusToastColor: Int = 0
    private var toastHideMs: Long = 0L

    // Touch / gesture arbitration
    private var claimedWidget: WidgetInstance? = null
    private var downX = 0f
    private var downY = 0f
    private var isSwipingPage = false
    private var pressedNavIndex = -1

    // Clock tick ONLY when a clock widget is visible (no busy redraws on other pages!).
    private val clockTickRunnable = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            val hasClock = pageWidgets.any { it.widgetConfig.type == "system_clock" } || useBespokeOverview() || pageRenderer.tickFocusIfRunning() || currentPage()?.id == "focus"
            if (hasClock) {
                invalidate()
            }
            if (statusToast != null && SystemClock.uptimeMillis() >= toastHideMs) {
                statusToast = null
                invalidate()
            }
            val now = System.currentTimeMillis()
            val delay = (1000L - (now % 1000L)).coerceAtLeast(250L)
            uiHandler.postDelayed(this, delay)
        }
    }

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        uiHandler.removeCallbacks(clockTickRunnable)
        uiHandler.post(clockTickRunnable)
    }

    override fun onDetachedFromWindow() {
        uiHandler.removeCallbacks(clockTickRunnable)
        anim.cancelAll()
        disposeWidgets()
        super.onDetachedFromWindow()
    }

    fun applyConfig(newConfig: DockPanelConfig, localMap: Map<String, Float>? = null) {
        val t0 = SystemClock.elapsedRealtimeNanos()
        val prevTheme = config.activeThemeId
        val prevPageId = currentPage()?.id ?: config.activePageId
        config = newConfig
        if (localMap != null) {
            localValues.clear()
            localValues.putAll(localMap)
        }
        themeResolver.setGlobalTheme(config.activeThemeId)
        anim.reducedMotion = config.reducedMotion
        anim.targetFps = config.perf.targetAnimFps

        val targetIdx = config.pages.indexOfFirst { it.id == config.activePageId }.coerceAtLeast(0)
        val pageChanged = targetIdx != activePageIndex || prevPageId != config.activePageId
        if (targetIdx != activePageIndex) {
            activePageIndex = targetIdx
        }
        rebuildWidgetsForCurrentPage(force = true)
        perf.lastConfigApplyMs = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000L
        if (pageChanged) {
            hostCallbacks.onPageChanged(config.pages[activePageIndex].id)
        }

        if (prevTheme != newConfig.activeThemeId || prevPageId != newConfig.activePageId) {
            anim.startTween(
                id = "page_slide",
                from = renderCtx.dp(10f),
                to = 0f,
                durationMs = themeResolver.global().animationDurationMs,
                sharp = themeResolver.global().style == "monochrome",
                onUpdate = { pageOffsetPx = it }
            )
        }
        invalidate()
    }

    fun updateState(state: DashboardState) {
        dashboardState = state
        val ws = buildWidgetState()
        if (ws != null) {
            for (w in pageWidgets) w.onDataUpdate(ws)
        }
        invalidate()
    }

    fun showToast(message: String, isError: Boolean = false) {
        val th = themeResolver.global()
        statusToast = message
        statusToastColor = if (isError) th.error else th.success
        toastHideMs = SystemClock.uptimeMillis() + 2600L
        invalidate()
    }

    fun navigateToPage(pageId: String, animate: Boolean = true) {
        val idx = config.pages.indexOfFirst { it.id == pageId }
        if (idx < 0) return
        navigateToIndex(idx, animate)
    }

    fun navigateToIndex(idx: Int, animate: Boolean = true) {
        val clamped = idx.coerceIn(0, (config.pages.size - 1).coerceAtLeast(0))
        if (clamped == activePageIndex) return
        val dir = if (clamped > activePageIndex) 1f else -1f
        activePageIndex = clamped
        rebuildWidgetsForCurrentPage(force = true)
        hostCallbacks.onPageChanged(config.pages[clamped].id)

        if (animate && width > 0) {
            val th = themeResolver.global()
            val startOff = dir * width * 0.14f
            anim.startTween(
                id = "page_slide",
                from = startOff,
                to = 0f,
                durationMs = th.animationDurationMs,
                sharp = th.style == "monochrome",
                onUpdate = { pageOffsetPx = it }
            )
        } else {
            pageOffsetPx = 0f
            invalidate()
        }
    }

    private fun currentPage(): PageConfig? = config.pages.getOrNull(activePageIndex)

    private fun buildWidgetState(): WidgetState? {
        val d = dashboardState ?: return null
        return WidgetState(d, config, localValues)
    }

    private fun rebuildWidgetsForCurrentPage(force: Boolean) {
        val page = currentPage() ?: return
        val isLand = if (width > 0 && height > 0) width >= height else (config.orientationMode != "portrait")
        val grid = if (isLand) page.landscape else page.portrait
        val key = "${page.id}:${if (isLand) "L" else "P"}:${width}x${height}:${config.revision}:${config.activeThemeId}:${config.nav.compact}"
        if (!force && key == lastGridKey) return

        val t0 = SystemClock.elapsedRealtimeNanos()
        if (force || !key.startsWith("${page.id}:${if (isLand) "L" else "P"}")) {
            disposeWidgets()
            val list = ArrayList<WidgetInstance>(grid.widgets.size)
            for (wc in grid.widgets) {
                val inst = widgetRegistry.create(wc)
                inst.onCreate(renderCtx)
                inst.onVisible()
                list.add(inst)
            }
            pageWidgets = list
        }
        if (width > 0 && height > 0) {
            val theme = themeResolver.resolveForPage(page.id, page.themeOverrides)
            val computed = layoutEngine.compute(
                width.toFloat(),
                height.toFloat(),
                grid,
                theme.outerPaddingDp,
                theme.widgetSpacingDp,
                config.nav.compact
            )
            layoutBounds = computed
            for (inst in pageWidgets) {
                val rect = computed.widgetRects[inst.widgetConfig.id]
                if (rect != null) inst.onLayout(rect)
            }
            notifyGlassHost(theme, computed)
            lastGridKey = key
        }
        perf.recordLayoutNs(SystemClock.elapsedRealtimeNanos() - t0)
    }

    private fun useBespokeOverview(): Boolean {
        val p = currentPage() ?: return false
        return p.id == "system" && width >= height && width > 0 && height > 0 && config.themeApplyMode != "appearance_only"
    }

    private fun useThemePageRenderer(): Boolean {
        val p = currentPage() ?: return false
        return width >= height && width > 0 && height > 0 && config.themeApplyMode != "appearance_only" && pageRenderer.supportsPage(p.id)
    }

    private fun notifyGlassHost(theme: ThemeTokens, computed: ComputedBounds) {
        if (!theme.glassEnabled) {
            hostCallbacks.onGlassSurfaceUpdate(theme, emptyList(), FloatArray(0), width.toFloat(), height.toFloat())
            return
        }
        val tb = com.dockpanel.android.render.ThemeChrome.computeBounds(width.toFloat(), height.toFloat(), density, theme, config.nav.compact, useBespokeOverview())
        if (useBespokeOverview()) {
            overviewRenderer.computeGlassPanels(width.toFloat(), height.toFloat(), tb.navBar, theme)
            hostCallbacks.onGlassSurfaceUpdate(theme, ArrayList(overviewRenderer.glassRects), overviewRenderer.glassRadii.toFloatArray(), width.toFloat(), height.toFloat())
            return
        }
        val p = currentPage()
        if (useThemePageRenderer() && p != null) {
            pageRenderer.computeGlassPanels(p.id, tb.content, tb.navBar, width.toFloat(), theme, glassRectsBuf, glassRadiiBuf)
            hostCallbacks.onGlassSurfaceUpdate(theme, ArrayList(glassRectsBuf), glassRadiiBuf.toFloatArray(), width.toFloat(), height.toFloat())
            return
        }
        val rects = ArrayList<RectF>(pageWidgets.size + 1)
        val radii = ArrayList<Float>(pageWidgets.size + 1)
        for (inst in pageWidgets) {
            val r = computed.widgetRects[inst.widgetConfig.id]
            if (r != null) {
                rects.add(RectF(r))
                val wt = themeResolver.resolveForWidget(currentPage()?.id ?: "", currentPage()?.themeOverrides, inst.widgetConfig.id, inst.widgetConfig.themeOverrides)
                radii.add(renderCtx.dp(wt.cardCornerRadiusDp))
            }
        }
        val navCap = com.dockpanel.android.render.ThemeChrome.floatingNavRect(tb.navBar, width.toFloat(), density, theme.style)
        rects.add(navCap)
        radii.add(renderCtx.dp(20f))
        hostCallbacks.onGlassSurfaceUpdate(theme, rects, radii.toFloatArray(), width.toFloat(), height.toFloat())
    }

    private fun disposeWidgets() {
        for (w in pageWidgets) {
            w.onHidden()
            w.onDispose()
        }
        pageWidgets = emptyList()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildWidgetsForCurrentPage(force = true)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val drawStartNs = SystemClock.elapsedRealtimeNanos()
        val page = currentPage() ?: return
        if (layoutBounds == null) {
            rebuildWidgetsForCurrentPage(force = true)
        }
        val bounds = layoutBounds ?: return
        val baseTheme = themeResolver.resolveForPage(page.id, page.themeOverrides)

        if (baseTheme.glassEnabled) {
            canvas.drawColor(0x00000000, android.graphics.PorterDuff.Mode.CLEAR)
        } else {
            canvas.drawColor(baseTheme.background)
            if (!useBespokeOverview()) {
                primitives.drawBackgroundDecorations(canvas, width.toFloat(), height.toFloat(), baseTheme)
            }
        }

        val isBespoke = useBespokeOverview()
        val isThemePage = useThemePageRenderer()
        val tb = com.dockpanel.android.render.ThemeChrome.computeBounds(width.toFloat(), height.toFloat(), density, baseTheme, config.nav.compact, isBespoke)
        lastThemeBounds = tb

        if (tb.statusBar.height() > 1f) {
            drawStatusBar(canvas, tb.statusBar, baseTheme, page)
        }

        if (isBespoke) {
            overviewRenderer.updateMetrics(dashboardState, config.reducedMotion)
            if (overviewRenderer.stepAnimations()) onRequestSmoothFrame()
            if (baseTheme.glassEnabled) {
                overviewRenderer.computeGlassPanels(width.toFloat(), height.toFloat(), tb.navBar, baseTheme)
            }
            val leftOff = tb.content.left
            val topY = if (tb.statusBar.height() > 1f) tb.statusBar.bottom else tb.content.top + renderCtx.dp(8f)
            if (leftOff > 0.5f) {
                canvas.save()
                canvas.translate(leftOff, 0f)
                overviewRenderer.render(canvas, primitives, typography, baseTheme, dashboardState, tb.content.width(), height.toFloat(), topY, tb.content.bottom)
                canvas.restore()
            } else {
                overviewRenderer.render(canvas, primitives, typography, baseTheme, dashboardState, width.toFloat(), height.toFloat(), topY, tb.content.bottom)
            }
        } else if (isThemePage) {
            val translated = pageOffsetPx != 0f
            if (translated) {
                canvas.save()
                canvas.clipRect(tb.content)
                canvas.translate(pageOffsetPx, 0f)
            }
            pageRenderer.render(canvas, primitives, typography, baseTheme, page.id, dashboardState, tb.content)
            if (translated) canvas.restore()
        } else {
            val ws = buildWidgetState()
            if (ws != null) {
                val translated = pageOffsetPx != 0f
                if (translated) {
                    canvas.save()
                    canvas.clipRect(0f, bounds.statusBar.bottom, width.toFloat(), bounds.navBar.top)
                    canvas.translate(pageOffsetPx, 0f)
                }

                for (inst in pageWidgets) {
                    val wTheme = themeResolver.resolveForWidget(
                        page.id,
                        page.themeOverrides,
                        inst.widgetConfig.id,
                        inst.widgetConfig.themeOverrides
                    )
                    inst.onDraw(canvas, renderCtx, wTheme, ws)
                }

                if (translated) {
                    canvas.restore()
                }
            }
        }

        com.dockpanel.android.render.ThemeChrome.drawNavigation(
            canvas, primitives, typography, density, baseTheme, tb,
            width.toFloat(), height.toFloat(), config.primaryPages(), currentPage()?.id,
            pressedNavIndex, config.nav.compact, navHitRects
        )

        if (baseTheme.scanlineAlpha > 0) {
            primitives.drawScanlines(canvas, width.toFloat(), height.toFloat(), baseTheme)
        }

        val toast = statusToast
        if (toast != null) {
            val toastY = if (tb.statusBar.height() > 1f) tb.statusBar.centerY() else tb.navBar.bottom + renderCtx.dp(12f)
            drawToast(canvas, toast, statusToastColor, baseTheme, toastY)
        }

        if (config.perf.showDebugOverlay) {
            drawPerfOverlay(canvas, baseTheme, bounds.statusBar.bottom)
        }

        perf.recordDrawNs(SystemClock.elapsedRealtimeNanos() - drawStartNs)
        hostCallbacks.onFpsMeasured(perf.measuredFps)
    }

    private fun drawStatusBar(canvas: Canvas, rect: RectF, theme: ThemeTokens, page: PageConfig) {
        val s = dashboardState
        val cy = rect.centerY() + renderCtx.dp(1f)
        val pad = renderCtx.dp(12f)

        val isPortrait = width < height
        val hideTitleForToast = isPortrait && statusToast != null
        val hideRightForToast = isPortrait && statusToast != null

        if (!hideTitleForToast) {
            val dotColor = when (s?.linkState) {
                LinkState.CONNECTED -> theme.success
                LinkState.CONNECTING -> theme.warning
                else -> theme.error
            }
            val titleX = rect.left + pad
            primitives.fillPaint.color = dotColor
            canvas.drawCircle(titleX + renderCtx.dp(3.5f), cy, renderCtx.dp(3.5f), primitives.fillPaint)

            val titleText = page.title.uppercase(Locale.US)
            val statusTextColor = if (theme.style == "maximalism") 0xFFFFFFFF.toInt() else theme.textPrimary
            typography.configure(primitives.textPaint, theme.monoFamily, true, 9.5f, statusTextColor)
            canvas.drawText(if (theme.style == "retro_terminal") "> $titleText" else titleText, titleX + renderCtx.dp(13f), typography.baselineY(cy, primitives.textPaint), primitives.textPaint)
        }

        if (!hideRightForToast) {
            // Clean production status bar: compact clock, short host status, phone battery (tap for Diagnostics).
            statusClockDate.time = System.currentTimeMillis()
            val rightText = buildString {
                if (s != null && s.host.hostName != "—") {
                    val shortHost = s.host.hostName.replace("’s ", " ").take(14)
                    append(shortHost)
                    append("  •  ")
                }
                if (s != null && s.battery.percent >= 0) {
                    append("${s.battery.percent}%")
                    append("  •  ")
                }
                append(statusClockFmt.format(statusClockDate))
            }
            val rightColor = if (theme.style == "maximalism") 0xEEFFFFFF.toInt() else theme.textMuted
            typography.configure(primitives.textPaint, theme.monoFamily, false, 9.0f, rightColor, Paint.Align.RIGHT)
            canvas.drawText(rightText, rect.right - pad, typography.baselineY(cy, primitives.textPaint), primitives.textPaint)
        }

        // Tap target covering the right half of the status bar to open Diagnostics cleanly.
        statusDiagRect.set(rect.width() * 0.55f, rect.top, rect.right, rect.bottom + renderCtx.dp(6f))
    }

    private fun drawBottomNav(canvas: Canvas, rect: RectF, theme: ThemeTokens) {
        if (!theme.glassEnabled) {
            primitives.fillPaint.color = theme.navBackground
            canvas.drawRect(rect, primitives.fillPaint)
            if (theme.style == "retro_terminal" || theme.style == "nothing" || theme.style == "neo_brutalism" || theme.style == "maximalism") {
                primitives.strokePaint.style = Paint.Style.STROKE
                primitives.strokePaint.strokeWidth = renderCtx.dp(if (theme.style == "neo_brutalism" || theme.style == "maximalism") 2f else 1f)
                primitives.strokePaint.color = theme.border
                canvas.drawLine(rect.left, rect.top, rect.right, rect.top, primitives.strokePaint)
            }
        }

        val primaries = config.primaryPages()
        if (primaries.isEmpty()) return
        // Constrain Liquid Glass floating nav capsule width cleanly to match GL lens!
        val navLeft = if (theme.glassEnabled) (width - kotlin.math.min(width - renderCtx.dp(32f), renderCtx.dp(460f))) * 0.5f else rect.left
        val navRight = if (theme.glassEnabled) width - navLeft else rect.right
        val tabW = (navRight - navLeft) / primaries.size
        val activePageId = currentPage()?.id

        while (navHitRects.size < primaries.size) navHitRects.add(RectF())

        for (i in primaries.indices) {
            val p = primaries[i]
            val l = navLeft + i * tabW
            val r = l + tabW
            val hit = navHitRects[i]
            hit.set(l, rect.top, r, rect.bottom)

            val isActive = p.id == activePageId
            val isPressed = i == pressedNavIndex
            val cx = hit.centerX()

            when (theme.navStyle) {
                "pill_bar", "glass_bar" -> {
                    if (isActive || isPressed) {
                        primitives.tmpRect.set(l + renderCtx.dp(10f), rect.top + renderCtx.dp(7f), r - renderCtx.dp(10f), rect.bottom - renderCtx.dp(7f))
                        primitives.fillPaint.color = if (isActive) theme.navActive else primitives.withAlpha(theme.navActive, 120)
                        canvas.drawRoundRect(primitives.tmpRect, renderCtx.dp(15f), renderCtx.dp(15f), primitives.fillPaint)
                    }
                }
                "nothing_dots" -> {
                    if (isActive) {
                        primitives.fillPaint.color = theme.navActive
                        canvas.drawCircle(cx, rect.top + renderCtx.dp(5f), renderCtx.dp(3f), primitives.fillPaint)
                    }
                }
                "brutal_tabs" -> {
                    if (isActive || isPressed) {
                        primitives.tmpRect.set(l + renderCtx.dp(6f), rect.top + renderCtx.dp(6f), r - renderCtx.dp(6f), rect.bottom - renderCtx.dp(6f))
                        primitives.fillPaint.color = theme.navActive
                        canvas.drawRect(primitives.tmpRect, primitives.fillPaint)
                        primitives.strokePaint.style = Paint.Style.STROKE
                        primitives.strokePaint.strokeWidth = renderCtx.dp(2f)
                        primitives.strokePaint.color = theme.border
                        canvas.drawRect(primitives.tmpRect, primitives.strokePaint)
                    }
                }
                "terminal_cmd" -> {
                    if (isActive) {
                        primitives.tmpRect.set(l + renderCtx.dp(6f), rect.top + renderCtx.dp(7f), r - renderCtx.dp(6f), rect.bottom - renderCtx.dp(7f))
                        primitives.fillPaint.color = theme.navActive
                        canvas.drawRect(primitives.tmpRect, primitives.fillPaint)
                    }
                }
                "maximal_blocks" -> {
                    if (isActive) {
                        primitives.tmpRect.set(l + renderCtx.dp(6f), rect.top + renderCtx.dp(6f), r - renderCtx.dp(6f), rect.bottom - renderCtx.dp(6f))
                        primitives.fillPaint.color = theme.navActive
                        canvas.drawRoundRect(primitives.tmpRect, renderCtx.dp(10f), renderCtx.dp(10f), primitives.fillPaint)
                    }
                }
                else -> {
                    // Minimal Monochrome: razor-thin underline indicator only
                    if (isActive) {
                        primitives.fillPaint.color = theme.navActive
                        canvas.drawRect(l + renderCtx.dp(18f), rect.top, r - renderCtx.dp(18f), rect.top + renderCtx.dp(1.5f), primitives.fillPaint)
                    }
                }
            }

            val color = when {
                theme.navStyle == "terminal_cmd" && isActive -> theme.background
                theme.navStyle == "maximal_blocks" && isActive -> 0xFF0B0B10.toInt()
                theme.navStyle == "brutal_tabs" && isActive -> 0xFF000000.toInt()
                theme.navStyle == "pill_bar" && isActive -> if (theme.isLightTheme) theme.textPrimary else theme.accent
                theme.navStyle == "glass_bar" && isActive -> if (theme.isLightTheme) theme.textPrimary else 0xFFFFFFFF.toInt()
                isActive -> theme.textPrimary
                else -> theme.navInactive
            }
            val compact = config.nav.compact || !config.nav.showLabels
            if (theme.navStyle == "terminal_cmd") {
                val cmd = "F${i + 1}:${p.title.take(3).uppercase(Locale.US)}"
                typography.configure(primitives.textPaint, theme.monoFamily, isActive, 10f, color, Paint.Align.CENTER)
                canvas.drawText(cmd, cx, typography.baselineY(hit.centerY(), primitives.textPaint), primitives.textPaint)
            } else if (theme.navStyle == "minimal_text") {
                typography.configure(primitives.textPaint, theme.fontFamily, isActive, 10.5f, color, Paint.Align.CENTER)
                canvas.drawText(p.title, cx, typography.baselineY(hit.centerY(), primitives.textPaint), primitives.textPaint)
            } else if (compact) {
                primitives.drawIcon(canvas, p.icon, cx, hit.centerY(), 18f, color)
            } else {
                primitives.drawIcon(canvas, p.icon, cx, hit.centerY() - renderCtx.dp(6.5f), 15f, color)
                typography.configure(primitives.textPaint, if (theme.style == "nothing") theme.monoFamily else theme.fontFamily, isActive, 8.8f, color, Paint.Align.CENTER)
                canvas.drawText(p.title, cx, hit.centerY() + renderCtx.dp(12.5f), primitives.textPaint)
            }
        }
    }

    // Renders temporary notifications neatly inside the status bar with automatic light/dark contrast.
    private fun drawToast(canvas: Canvas, msg: String, color: Int, theme: ThemeTokens, centerY: Float) {
        val lum = (0.299 * android.graphics.Color.red(color) + 0.587 * android.graphics.Color.green(color) + 0.114 * android.graphics.Color.blue(color))
        val fgColor = if (lum < 140) 0xFFFFFFFF.toInt() else 0xFF0A0D12.toInt()
        typography.configure(primitives.textPaint, theme.monoFamily, true, 8.6f, fgColor, Paint.Align.CENTER)
        val maxTextW = if (width < height) width - renderCtx.dp(40f) else width * 0.42f
        val clipped = typography.fit(msg, primitives.textPaint, maxTextW)
        val tw = primitives.textPaint.measureText(clipped) + renderCtx.dp(16f)
        val th = renderCtx.dp(17f)
        toastRect.set(width / 2f - tw / 2f, centerY - th / 2f, width / 2f + tw / 2f, centerY + th / 2f)
        primitives.fillPaint.color = color
        canvas.drawRoundRect(toastRect, th / 2f, th / 2f, primitives.fillPaint)
        canvas.drawText(clipped, toastRect.centerX(), typography.baselineY(toastRect.centerY(), primitives.textPaint), primitives.textPaint)
    }

    private fun drawPerfOverlay(canvas: Canvas, theme: ThemeTokens, topY: Float) {
        val txt = String.format(Locale.US, "draw %.1fms  avg %.1fms  layout %.1fms  cfg %dms  slow %d", perf.lastDrawMs, perf.avgDrawMs, perf.lastLayoutMs, perf.lastConfigApplyMs, perf.slowFrameCount)
        typography.configure(primitives.textPaint, theme.monoFamily, false, 8.5f, theme.warning, Paint.Align.LEFT)
        val w = primitives.textPaint.measureText(txt) + renderCtx.dp(12f)
        primitives.tmpRect.set(renderCtx.dp(10f), topY + renderCtx.dp(2f), renderCtx.dp(10f) + w, topY + renderCtx.dp(18f))
        primitives.fillPaint.color = 0xCC000000.toInt()
        canvas.drawRoundRect(primitives.tmpRect, renderCtx.dp(4f), renderCtx.dp(4f), primitives.fillPaint)
        canvas.drawText(txt, primitives.tmpRect.left + renderCtx.dp(6f), typography.baselineY(primitives.tmpRect.centerY(), primitives.textPaint), primitives.textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        val ws = buildWidgetState()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hostCallbacks.onGlassTouch(x, y, 1f)
                downX = x
                downY = y
                isSwipingPage = false
                claimedWidget = null
                pressedNavIndex = -1

                // 1. Check theme-positioned navigation (bottom / top / left rail)
                val tb = lastThemeBounds
                if (tb != null && tb.navBar.contains(x, y)) {
                    val primaries = config.primaryPages()
                    for (i in primaries.indices) {
                        if (i < navHitRects.size && navHitRects[i].contains(x, y)) {
                            pressedNavIndex = i
                            invalidate()
                            return true
                        }
                    }
                }

                // 2. Check status bar diagnostics shortcut
                if (statusDiagRect.contains(x, y)) {
                    return true
                }

                // 3. Check independent theme page renderer hit zones / touchpad
                val curPage = currentPage()
                if (curPage != null && useThemePageRenderer()) {
                    if (pageRenderer.onTouch(event, curPage.id, this)) {
                        isSwipingPage = false
                        return true
                    }
                }

                // 4. Check grid widgets (interactive controls claim gesture immediately so slider/knob drags never swipe pages!)
                if (!useThemePageRenderer() && !useBespokeOverview() && ws != null) {
                    for (w in pageWidgets) {
                        if (w.bounds.contains(x, y) && w.onTouch(event, renderCtx, ws)) {
                            claimedWidget = w
                            return true
                        }
                    }
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val curPage = currentPage()
                if (curPage != null && useThemePageRenderer() && (curPage.id == "touchpad" || curPage.id == "controls")) {
                    if (pageRenderer.onTouch(event, curPage.id, this)) return true
                }
                val cw = claimedWidget
                if (cw != null && ws != null) {
                    cw.onTouch(event, renderCtx, ws)
                    return true
                }
                val dx = x - downX
                val dy = y - downY
                if (!isSwipingPage && abs(dx) > touchSlop * 1.4f && abs(dx) > abs(dy) * 1.3f) {
                    isSwipingPage = true
                }
                if (isSwipingPage) {
                    pageOffsetPx = dx * 0.25f
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                hostCallbacks.onGlassTouch(x, y, 0f)
                if (pressedNavIndex >= 0) {
                    val idx = pressedNavIndex
                    pressedNavIndex = -1
                    val primaries = config.primaryPages()
                    if (event.actionMasked == MotionEvent.ACTION_UP && idx < primaries.size && navHitRects[idx].contains(x, y)) {
                        onHaptic(false)
                        navigateToPage(primaries[idx].id, animate = true)
                    } else {
                        invalidate()
                    }
                    return true
                }

                val cw = claimedWidget
                if (cw != null && ws != null) {
                    cw.onTouch(event, renderCtx, ws)
                    claimedWidget = null
                    return true
                }

                val curPage = currentPage()
                if (curPage != null && useThemePageRenderer() && !isSwipingPage) {
                    if (pageRenderer.onTouch(event, curPage.id, this)) return true
                }

                if (event.actionMasked == MotionEvent.ACTION_UP && !isSwipingPage && useBespokeOverview()) {
                    val leftOff = lastThemeBounds?.content?.left ?: 0f
                    val dest = overviewRenderer.hitTest(x - leftOff, y)
                    if (dest != null) {
                        onHaptic(false)
                        navigateToPage(dest, animate = true)
                        return true
                    }
                }

                if (event.actionMasked == MotionEvent.ACTION_UP && !isSwipingPage && statusDiagRect.contains(downX, downY) && statusDiagRect.contains(x, y)) {
                    onHaptic(false)
                    navigateToPage("diagnostics", animate = true)
                    return true
                }

                if (isSwipingPage) {
                    val dx = x - downX
                    val threshold = width * 0.14f
                    isSwipingPage = false
                    if (event.actionMasked == MotionEvent.ACTION_UP && dx < -threshold && activePageIndex < config.pages.size - 1) {
                        onHaptic(false)
                        navigateToIndex(activePageIndex + 1, animate = true)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP && dx > threshold && activePageIndex > 0) {
                        onHaptic(false)
                        navigateToIndex(activePageIndex - 1, animate = true)
                    } else {
                        anim.startTween("snap_back", pageOffsetPx, 0f, 160, false, { pageOffsetPx = it })
                    }
                    return true
                }

                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onAction(actionId: String) {
        hostCallbacks.onActionRequested(actionId)
    }

    override fun onActionWithParams(actionId: String, params: Map<String, String>) {
        hostCallbacks.onActionWithParams(actionId, params)
    }

    override fun onTouchpadEvent(kind: String, dx: Float, dy: Float, button: Int, count: Int) {
        hostCallbacks.onTouchpadEvent(kind, dx, dy, button, count)
    }

    override fun onRequestSmoothFrame() {
        if (!smoothFrameScheduled && !config.reducedMotion) {
            smoothFrameScheduled = true
            postDelayed(smoothFrameRunnable, 32L) // ~30 FPS cap; stops immediately when metric settles!
        }
    }

    override fun onToggleConfig(key: String) {
        hostCallbacks.onToggleConfig(key)
    }

    override fun onLocalControlChanged(widgetId: String, value: Float) {
        localValues[widgetId] = value
        hostCallbacks.onLocalValueChanged(widgetId, value)
        invalidate()
    }

    override fun onHaptic(strong: Boolean) {
        if (!config.hapticsEnabled) return
        performHapticFeedback(
            if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.VIRTUAL_KEY,
            HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
        )
    }

    override fun onRequestRedraw() {
        invalidate()
    }

    override fun onNavigate(pageId: String) {
        navigateToPage(pageId, animate = true)
    }
}
