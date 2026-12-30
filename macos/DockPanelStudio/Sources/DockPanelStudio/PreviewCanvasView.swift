import SwiftUI

/// Interactive visual preview canvas matching Android's logical dp layout engine
/// (640x360 dp landscape / 360x640 dp portrait) and theme tokens.
struct PreviewCanvasView: View {
    @ObservedObject var store: EditorStore
    @ObservedObject var client: CoreClient

    @State private var dragWidgetId: String?
    @State private var dragStartCol: Int = 0
    @State private var dragStartRow: Int = 0
    @State private var dragStartColSpan: Int = 1
    @State private var dragStartRowSpan: Int = 1
    @State private var isResizing: Bool = false

    var body: some View {
        let logical = store.orientation.logicalSize
        let scale = CGFloat(store.zoom)
        let page = store.selectedPage
        let grid = store.currentGrid
        let themeId = store.draft?.activeThemeId ?? "expressive_dark"
        let baseTheme = StudioThemeTokens.resolve(themeId: themeId, pageOverrides: page?.themeOverrides, widgetOverrides: nil)
        let compactNav = store.draft?.nav.compact ?? false

        let statusH = CGFloat(store.orientation == .landscape ? 26 : 28)
        let navH = CGFloat(compactNav ? 36 : (store.orientation == .landscape ? 44 : 48))
        let outerPad = CGFloat(baseTheme.outerPaddingDp)
        let gap = CGFloat(baseTheme.widgetSpacingDp)

        let contentOriginX = outerPad
        let contentOriginY = statusH + 4
        let contentW = logical.width - outerPad * 2
        let contentH = max(20, logical.height - navH - 6 - contentOriginY)

        ScrollView([.horizontal, .vertical]) {
            VStack(spacing: 10) {
                if store.previewMode == .sample {
                    Label("SAMPLE DATA PREVIEW — Not live hardware telemetry", systemImage: "exclamationmark.triangle.fill")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.orange)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color.orange.opacity(0.14), in: Capsule())
                }

                // Device bezel frame
                ZStack(alignment: .topLeading) {
                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                        .fill(Color(hex: "#0A0C10"))
                        .frame(width: (logical.width + 24) * scale, height: (logical.height + 24) * scale)
                        .overlay(
                            RoundedRectangle(cornerRadius: 24, style: .continuous)
                                .stroke(Color.white.opacity(0.12), lineWidth: 1)
                        )
                        .shadow(color: .black.opacity(0.45), radius: 22, y: 10)

                    // Logical Android screen surface
                    ZStack(alignment: .topLeading) {
                        Color(hex: baseTheme.background)

                        if baseTheme.dotGridOverlay {
                            Canvas { ctx, size in
                                let step = 12 * scale
                                let dotColor = Color(hex: baseTheme.border).opacity(0.6)
                                var y = step / 2
                                while y < size.height {
                                    var x = step / 2
                                    while x < size.width {
                                        ctx.fill(Path(ellipseIn: CGRect(x: x - 0.75, y: y - 0.75, width: 1.5, height: 1.5)), with: .color(dotColor))
                                        x += step
                                    }
                                    y += step
                                }
                            }
                            .allowsHitTesting(false)
                        }

                        // Status bar (exact match with DashboardView.kt)
                        statusBar(pageTitle: page?.title ?? "SYSTEM", theme: baseTheme, width: logical.width * scale, height: statusH * scale, scale: scale)

                        // Grid guides overlay
                        if store.showGrid, let grid {
                            let cellW = (contentW - gap * CGFloat(max(0, grid.cols - 1))) / CGFloat(max(1, grid.cols))
                            let cellH = (contentH - gap * CGFloat(max(0, grid.rows - 1))) / CGFloat(max(1, grid.rows))
                            ForEach(0..<grid.rows, id: \.self) { r in
                                ForEach(0..<grid.cols, id: \.self) { c in
                                    let x = (contentOriginX + CGFloat(c) * (cellW + gap)) * scale
                                    let y = (contentOriginY + CGFloat(r) * (cellH + gap)) * scale
                                    Rectangle()
                                        .stroke(Color.white.opacity(0.08), style: StrokeStyle(lineWidth: 0.75, dash: [2, 2]))
                                        .frame(width: cellW * scale, height: cellH * scale)
                                        .position(x: x + cellW * scale / 2, y: y + cellH * scale / 2)
                                        .allowsHitTesting(false)
                                }
                            }
                        }

                        // Widgets
                        if let grid {
                            let collisions = store.collidingWidgetIds(in: grid)
                            let cellW = (contentW - gap * CGFloat(max(0, grid.cols - 1))) / CGFloat(max(1, grid.cols))
                            let cellH = (contentH - gap * CGFloat(max(0, grid.rows - 1))) / CGFloat(max(1, grid.rows))

                            ForEach(grid.widgets) { w in
                                let wx = (contentOriginX + CGFloat(w.col) * (cellW + gap)) * scale
                                let wy = (contentOriginY + CGFloat(w.row) * (cellH + gap)) * scale
                                let ww = (CGFloat(w.colSpan) * cellW + CGFloat(w.colSpan - 1) * gap) * scale
                                let wh = (CGFloat(w.rowSpan) * cellH + CGFloat(w.rowSpan - 1) * gap) * scale
                                let wt = StudioThemeTokens.resolve(themeId: themeId, pageOverrides: page?.themeOverrides, widgetOverrides: w.themeOverrides)
                                let isSelected = store.selectedWidgetIds.contains(w.id)
                                let isColliding = collisions.contains(w.id)

                                widgetPreview(w, theme: wt, width: ww, height: wh, scale: scale, isSelected: isSelected, isColliding: isColliding)
                                    .position(x: wx + ww / 2, y: wy + wh / 2)
                                    .onTapGesture {
                                        if NSEvent.modifierFlags.contains(.shift) {
                                            if store.selectedWidgetIds.contains(w.id) {
                                                store.selectedWidgetIds.remove(w.id)
                                            } else {
                                                store.selectedWidgetIds.insert(w.id)
                                            }
                                        } else {
                                            store.selectedWidgetIds = [w.id]
                                        }
                                    }
                                    .gesture(
                                        DragGesture(minimumDistance: 3)
                                            .onChanged { val in
                                                if dragWidgetId != w.id {
                                                    dragWidgetId = w.id
                                                    isResizing = false
                                                    dragStartCol = w.col
                                                    dragStartRow = w.row
                                                    store.selectedWidgetIds = [w.id]
                                                    store.recordUndoCheckpoint()
                                                }
                                                let stepX = (cellW + gap) * scale
                                                let stepY = (cellH + gap) * scale
                                                let dc = Int((val.translation.width / max(1, stepX)).rounded())
                                                let dr = Int((val.translation.height / max(1, stepY)).rounded())
                                                store.updateWidget(w.id, checkpoint: false, client: client) { item in
                                                    item.col = dragStartCol + dc
                                                    item.row = dragStartRow + dr
                                                }
                                            }
                                            .onEnded { _ in
                                                dragWidgetId = nil
                                            }
                                    )
                                    .overlay(alignment: .bottomTrailing) {
                                        if isSelected {
                                            Circle()
                                                .fill(Color(hex: wt.accent))
                                                .frame(width: 11, height: 11)
                                                .overlay(Circle().stroke(Color.black, lineWidth: 1.5))
                                                .position(x: wx + ww - 2, y: wy + wh - 2)
                                                .gesture(
                                                    DragGesture(minimumDistance: 2)
                                                        .onChanged { val in
                                                            if dragWidgetId != w.id || !isResizing {
                                                                dragWidgetId = w.id
                                                                isResizing = true
                                                                dragStartColSpan = w.colSpan
                                                                dragStartRowSpan = w.rowSpan
                                                                store.recordUndoCheckpoint()
                                                            }
                                                            let stepX = (cellW + gap) * scale
                                                            let stepY = (cellH + gap) * scale
                                                            let dsC = Int((val.translation.width / max(1, stepX)).rounded())
                                                            let dsR = Int((val.translation.height / max(1, stepY)).rounded())
                                                            store.updateWidget(w.id, checkpoint: false, client: client) { item in
                                                                item.colSpan = max(1, dragStartColSpan + dsC)
                                                                item.rowSpan = max(1, dragStartRowSpan + dsR)
                                                            }
                                                        }
                                                        .onEnded { _ in
                                                            dragWidgetId = nil
                                                            isResizing = false
                                                        }
                                                )
                                        }
                                    }
                            }
                        }

                        // Bottom navigation bar
                        bottomNavBar(theme: baseTheme, width: logical.width * scale, height: navH * scale, scale: scale, compact: compactNav)
                            .position(x: logical.width * scale / 2, y: logical.height * scale - navH * scale / 2)
                    }
                    .frame(width: logical.width * scale, height: logical.height * scale)
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    .offset(x: 12 * scale, y: 12 * scale)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        store.selectedWidgetIds.removeAll()
                    }
                }
            }
            .padding(28)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(Color(nsColor: .underPageBackgroundColor))
    }

    private func statusBar(pageTitle: String, theme: StudioThemeTokens, width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let dotColor: Color = {
            switch store.previewMode {
            case .offline: return Color(hex: theme.error)
            case .stale: return Color(hex: theme.warning)
            case .sample: return Color(hex: theme.accentSecondary)
            case .live: return client.snapshot?.connected == true ? Color(hex: theme.success) : Color(hex: theme.error)
            }
        }()
        let hostShort = (client.snapshot?.host.hostName ?? "Mac mini").replacingOccurrences(of: "’s ", with: " ").prefix(14)
        let bat = client.snapshot?.client?.deviceStatus.batteryPct ?? 100
        let rightTxt = "\(hostShort)  •  \(bat >= 0 ? "\(bat)%" : "—")  •  10:24"

        return HStack {
            HStack(spacing: 6 * scale) {
                Circle().fill(dotColor).frame(width: 7 * scale, height: 7 * scale)
                Text(pageTitle.uppercased())
                    .font(.system(size: 9.5 * scale, weight: .bold, design: .monospaced))
                    .foregroundStyle(Color(hex: theme.textPrimary))
            }
            Spacer()
            Text(rightTxt)
                .font(.system(size: 9 * scale, design: .monospaced))
                .foregroundStyle(Color(hex: theme.textMuted))
        }
        .padding(.horizontal, 12 * scale)
        .frame(width: width, height: height)
    }

    private func bottomNavBar(theme: StudioThemeTokens, width: CGFloat, height: CGFloat, scale: CGFloat, compact: Bool) -> some View {
        let primaries = (store.draft?.pages ?? []).filter(\.primary)
        let activeId = store.selectedPageId
        return HStack(spacing: 0) {
            ForEach(primaries) { p in
                let active = p.id == activeId
                let fg = active ? Color(hex: theme.navStyle == "pill_bar" ? theme.accent : theme.textPrimary) : Color(hex: theme.navInactive)
                ZStack {
                    if theme.navStyle == "pill_bar" && active {
                        RoundedRectangle(cornerRadius: 14 * scale, style: .continuous)
                            .fill(Color(hex: theme.navActive))
                            .padding(.horizontal, 8 * scale)
                            .padding(.vertical, 5 * scale)
                    } else if theme.navStyle != "pill_bar" && active {
                        VStack {
                            Rectangle().fill(Color(hex: theme.navActive)).frame(height: 2.5 * scale)
                                .padding(.horizontal, 14 * scale)
                            Spacer()
                        }
                    }
                    VStack(spacing: 2 * scale) {
                        Image(systemName: sfSymbol(for: p.icon))
                            .font(.system(size: (compact ? 15 : 13) * scale))
                        if !compact {
                            Text(p.title)
                                .font(.system(size: 8.5 * scale, weight: active ? .bold : .regular, design: theme.isMonospace ? .monospaced : .default))
                        }
                    }
                    .foregroundStyle(fg)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
                .onTapGesture { store.selectedPageId = p.id; store.selectedWidgetIds.removeAll() }
            }
        }
        .frame(width: width, height: height)
        .background(Color(hex: theme.navBackground))
        .overlay(alignment: .top) {
            if theme.showCardBorders {
                Rectangle().fill(Color(hex: theme.border)).frame(height: max(0.5, scale))
            }
        }
    }

    @ViewBuilder
    private func widgetPreview(_ w: WidgetConfig, theme: StudioThemeTokens, width: CGFloat, height: CGFloat, scale: CGFloat, isSelected: Bool, isColliding: Bool) -> some View {
        let shape = RoundedRectangle(cornerRadius: CGFloat(theme.cardCornerRadiusDp) * scale, style: .continuous)
        let title = (w.title ?? w.type).uppercased()
        let isOffline = store.previewMode == .offline
        let isStale = store.previewMode == .stale
        let isSample = store.previewMode == .sample
        let m = client.metrics

        let cpuVal: Double? = isOffline ? nil : (isSample ? 34.2 : (m?.cpu.available == true ? m?.cpu.totalPct : nil))
        let memPct: Double? = isOffline ? nil : (isSample ? 62.5 : (m?.memory.available == true ? m?.memory.usedPct : nil))
        let gpuVal: Int? = isOffline ? nil : (isSample ? 28 : (m?.gpu.available == true ? m?.gpu.utilPct : nil))
        let tempVal: Double? = isOffline ? nil : (isSample ? 48.5 : (m?.thermal.sensorsAvailable == true ? m?.thermal.selectedCelsius : nil))
        let downBps: Double? = isOffline ? nil : (isSample ? 4_200_000 : (m?.network.available == true ? m?.network.downBps : nil))
        let upBps: Double? = isOffline ? nil : (isSample ? 850_000 : (m?.network.available == true ? m?.network.upBps : nil))

        ZStack(alignment: .topLeading) {
            shape.fill(Color(hex: theme.surface))
            if theme.showCardBorders || theme.borderWidthDp > 0 {
                shape.stroke(Color(hex: theme.border), lineWidth: max(1, CGFloat(theme.borderWidthDp) * scale))
            }

            VStack(alignment: .leading, spacing: 4 * scale) {
                HStack {
                    Text(title)
                        .font(.system(size: 8.5 * scale, weight: .bold, design: .monospaced))
                        .foregroundStyle(Color(hex: theme.textMuted))
                    Spacer()
                    if isStale {
                        Text("STALE")
                            .font(.system(size: 7 * scale, weight: .bold, design: .monospaced))
                            .foregroundStyle(Color(hex: theme.warning))
                    }
                }

                switch w.type {
                case "cpu_hero":
                    HStack(alignment: .firstTextBaseline, spacing: 3 * scale) {
                        Text(cpuVal.map { String(format: "%.0f", $0) } ?? "—")
                            .font(.system(size: min(36, height / scale * 0.34) * scale, weight: .bold, design: theme.isMonospace ? .monospaced : .default))
                            .foregroundStyle(Color(hex: theme.textPrimary))
                        Text("%")
                            .font(.system(size: 12 * scale, design: .monospaced))
                            .foregroundStyle(Color(hex: theme.textSecondary))
                    }
                    Spacer(minLength: 0)
                    HStack(alignment: .bottom, spacing: 2 * scale) {
                        ForEach(0..<10, id: \.self) { i in
                            let hRatio = isSample ? CGFloat([0.45, 0.32, 0.58, 0.25, 0.68, 0.2, 0.3, 0.18, 0.28, 0.22][i]) : CGFloat(max(0.08, (cpuVal ?? 8) / 100.0))
                            RoundedRectangle(cornerRadius: 2 * scale)
                                .fill(Color(hex: i < 4 ? theme.accent : theme.accentSecondary).opacity(cpuVal == nil ? 0.25 : 0.9))
                                .frame(height: max(3 * scale, 28 * scale * hRatio))
                        }
                    }

                case "mem_hero":
                    let usedGb = isSample ? 10.0 : Double(m?.memory.usedBytes ?? 0) / 1_073_741_824.0
                    let totalGb = isSample ? 16.0 : max(1.0, Double(m?.memory.totalBytes ?? 17_179_869_184) / 1_073_741_824.0)
                    HStack(alignment: .firstTextBaseline, spacing: 4 * scale) {
                        Text(memPct != nil ? String(format: "%.1f", usedGb) : "—")
                            .font(.system(size: min(32, height / scale * 0.30) * scale, weight: .bold, design: theme.isMonospace ? .monospaced : .default))
                            .foregroundStyle(Color(hex: theme.textPrimary))
                        Text("/ \(String(format: "%.0f GB", totalGb))")
                            .font(.system(size: 10 * scale, design: .monospaced))
                            .foregroundStyle(Color(hex: theme.textSecondary))
                    }
                    Spacer(minLength: 0)
                    GeometryReader { geo in
                        let frac = CGFloat(min(1, max(0, (memPct ?? 0) / 100.0)))
                        ZStack(alignment: .leading) {
                            RoundedRectangle(cornerRadius: 5 * scale).fill(Color(hex: theme.surfaceElevated))
                            RoundedRectangle(cornerRadius: 5 * scale).fill(Color(hex: theme.accentSecondary))
                                .frame(width: geo.size.width * frac)
                        }
                    }
                    .frame(height: 10 * scale)

                case "gpu_tile":
                    Text(gpuVal.map { "\($0)%" } ?? "—")
                        .font(.system(size: 28 * scale, weight: .bold, design: theme.isMonospace ? .monospaced : .default))
                        .foregroundStyle(Color(hex: theme.textPrimary))
                    Spacer(minLength: 0)
                    Text(isOffline ? "OFFLINE" : "Apple M4 GPU")
                        .font(.system(size: 8.5 * scale, design: .monospaced))
                        .foregroundStyle(Color(hex: theme.textSecondary))

                case "thermal_tile":
                    Text(tempVal.map { String(format: "%.0f°", $0) } ?? "—")
                        .font(.system(size: 28 * scale, weight: .bold, design: theme.isMonospace ? .monospaced : .default))
                        .foregroundStyle(Color(hex: theme.warning))
                    Spacer(minLength: 0)
                    Text(isOffline ? "OFFLINE" : (m?.thermal.pressureLabel.capitalized ?? "Nominal"))
                        .font(.system(size: 8.5 * scale, design: .monospaced))
                        .foregroundStyle(Color(hex: theme.textSecondary))

                case "metric_sparkline":
                    VStack(alignment: .leading, spacing: 2 * scale) {
                        Text("↓ \(formatBps(downBps))")
                            .font(.system(size: 13 * scale, weight: .bold, design: .monospaced))
                            .foregroundStyle(Color(hex: theme.success))
                        Text("↑ \(formatBps(upBps))")
                            .font(.system(size: 11 * scale, weight: .semibold, design: .monospaced))
                            .foregroundStyle(Color(hex: theme.accent))
                    }
                    Spacer(minLength: 0)
                    Path { p in
                        p.move(to: CGPoint(x: 0, y: 20 * scale))
                        p.addLine(to: CGPoint(x: width * 0.25, y: 12 * scale))
                        p.addLine(to: CGPoint(x: width * 0.5, y: 16 * scale))
                        p.addLine(to: CGPoint(x: width * 0.85, y: 6 * scale))
                    }
                    .stroke(Color(hex: theme.success), lineWidth: 1.5 * scale)
                    .frame(height: 22 * scale)

                case "system_clock":
                    Spacer(minLength: 0)
                    Text("10:24")
                        .font(.system(size: 40 * scale, weight: .bold, design: theme.isMonospace ? .monospaced : .default))
                        .foregroundStyle(Color(hex: theme.textPrimary))
                    Text("Wednesday, Dec 30")
                        .font(.system(size: 10 * scale))
                        .foregroundStyle(Color(hex: theme.textSecondary))
                    Spacer(minLength: 0)

                case "control_deck":
                    Spacer(minLength: 0)
                    HStack(spacing: 8 * scale) {
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())], spacing: 6 * scale) {
                            ForEach(["Play", "Next", "Mute", "Shot", "Space", "Lock"], id: \.self) { label in
                                RoundedRectangle(cornerRadius: 8 * scale)
                                    .fill(Color(hex: theme.surfaceElevated))
                                    .frame(height: 36 * scale)
                                    .overlay(Text(label).font(.system(size: 8.5 * scale, weight: .semibold)).foregroundStyle(Color(hex: theme.textPrimary)))
                            }
                        }
                        Circle()
                            .stroke(Color(hex: theme.accent), lineWidth: 5 * scale)
                            .frame(width: 58 * scale, height: 58 * scale)
                            .overlay(Text("63%").font(.system(size: 11 * scale, weight: .bold, design: .monospaced)).foregroundStyle(Color(hex: theme.textPrimary)))
                    }
                    Spacer(minLength: 0)

                default:
                    Spacer(minLength: 0)
                    Text(w.settings?["subtitle"]?.stringValue ?? w.type)
                        .font(.system(size: 10 * scale))
                        .foregroundStyle(Color(hex: theme.textSecondary))
                        .lineLimit(2)
                    Spacer(minLength: 0)
                }
            }
            .padding(10 * scale)

            if isColliding {
                shape.stroke(Color.red, lineWidth: 2.5)
                    .background(shape.fill(Color.red.opacity(0.18)))
            } else if isSelected {
                shape.stroke(Color(hex: theme.accent), lineWidth: 2)
            }
        }
        .frame(width: width, height: height)
        .contentShape(Rectangle())
    }

    private func formatBps(_ bps: Double?) -> String {
        guard let bps else { return "—" }
        if bps >= 1_000_000 { return String(format: "%.1f MB/s", bps / 1_000_000) }
        if bps >= 1_000 { return String(format: "%.0f KB/s", bps / 1_000) }
        return String(format: "%.0f B/s", bps)
    }

    private func sfSymbol(for icon: String) -> String {
        switch icon {
        case "grid": return "square.grid.2x2"
        case "sliders": return "slider.horizontal.3"
        case "music": return "music.note"
        case "clock": return "clock"
        case "touch": return "hand.draw"
        case "pulse": return "waveform.path.ecg"
        default: return "square.grid.2x2"
        }
    }
}
