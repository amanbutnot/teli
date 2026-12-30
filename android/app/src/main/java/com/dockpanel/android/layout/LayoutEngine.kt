package com.dockpanel.android.layout

import android.graphics.RectF

data class ComputedBounds(
    val statusBar: RectF,
    val contentArea: RectF,
    val navBar: RectF,
    val widgetRects: Map<String, RectF>
)

/**
 * Deterministic logical-grid layout engine shared conceptually with DockPanel Studio.
 * All spacing budgets are expressed in dp and scaled uniformly by display density.
 */
class LayoutEngine(private val density: Float) {
    fun dp(value: Float): Float = value * density

    fun compute(
        viewWidthPx: Float,
        viewHeightPx: Float,
        grid: GridLayout,
        outerPaddingDp: Float,
        widgetSpacingDp: Float,
        compactNav: Boolean
    ): ComputedBounds {
        val isLandscape = viewWidthPx >= viewHeightPx
        val statusH = dp(if (isLandscape) 26f else 28f)
        val navH = dp(
            when {
                compactNav -> 36f
                isLandscape -> 44f
                else -> 48f
            }
        )
        val outerPad = dp(outerPaddingDp)
        val gap = dp(widgetSpacingDp)

        val statusBar = RectF(0f, 0f, viewWidthPx, statusH)
        val navBar = RectF(0f, viewHeightPx - navH, viewWidthPx, viewHeightPx)
        val contentArea = RectF(
            outerPad,
            statusH + dp(4f),
            viewWidthPx - outerPad,
            (viewHeightPx - navH - dp(6f)).coerceAtLeast(statusH + dp(20f))
        )

        val totalGapX = gap * (grid.cols - 1).coerceAtLeast(0)
        val totalGapY = gap * (grid.rows - 1).coerceAtLeast(0)
        val cellW = ((contentArea.width() - totalGapX) / grid.cols.coerceAtLeast(1)).coerceAtLeast(1f)
        val cellH = ((contentArea.height() - totalGapY) / grid.rows.coerceAtLeast(1)).coerceAtLeast(1f)

        val rects = HashMap<String, RectF>(grid.widgets.size)
        for (w in grid.widgets) {
            val left = contentArea.left + w.col * (cellW + gap)
            val top = contentArea.top + w.row * (cellH + gap)
            val right = left + w.colSpan * cellW + (w.colSpan - 1) * gap
            val bottom = top + w.rowSpan * cellH + (w.rowSpan - 1) * gap
            rects[w.id] = RectF(left, top, right, bottom)
        }
        return ComputedBounds(statusBar, contentArea, navBar, rects)
    }
}
