import Foundation
import Combine

enum EditorOrientation: String, CaseIterable, Identifiable {
    case landscape
    case portrait
    var id: String { rawValue }
    var label: String { self == .landscape ? "Landscape" : "Portrait" }
    var logicalSize: CGSize { self == .landscape ? CGSize(width: 640, height: 360) : CGSize(width: 360, height: 640) }
}

enum PreviewDataMode: String, CaseIterable, Identifiable {
    case live = "Live"
    case sample = "Sample"
    case offline = "Offline"
    case stale = "Stale"
    var id: String { rawValue }
}

enum ApplyStatus: Equatable {
    case clean
    case unsaved
    case applying
    case applied(rev: Int)
    case offline
    case validationFailed(String)
}

@MainActor
final class EditorStore: ObservableObject {
    @Published var draft: DashboardConfig?
    @Published var selectedPageId: String = "system"
    @Published var selectedWidgetIds: Set<String> = []
    @Published var orientation: EditorOrientation = .landscape
    @Published var previewMode: PreviewDataMode = .live
    @Published var zoom: Double = 1.15
    @Published var showGrid: Bool = true
    @Published var snapToGrid: Bool = true
    @Published var liveEditMode: Bool = false
    @Published var applyStatus: ApplyStatus = .clean
    @Published var validationErrors: [String] = []
    @Published var customThemes: [StudioThemeTokens] = [.expressiveDark, .monochrome]

    private var undoStack: [DashboardConfig] = []
    private var redoStack: [DashboardConfig] = []
    private var liveDebounceTask: Task<Void, Never>?
    private var clipboardWidgets: [WidgetConfig] = []
    private let maxUndo = 40

    var canUndo: Bool { !undoStack.isEmpty }
    var canRedo: Bool { !redoStack.isEmpty }

    var selectedPage: PageConfig? {
        guard let d = draft else { return nil }
        return d.pages.first { $0.id == selectedPageId } ?? d.pages.first
    }

    var currentGrid: GridLayout? {
        guard let p = selectedPage else { return nil }
        return orientation == .landscape ? p.landscape : p.portrait
    }

    var primarySelectedWidget: WidgetConfig? {
        guard let g = currentGrid, let firstId = selectedWidgetIds.first else { return nil }
        return g.widgets.first { $0.id == firstId }
    }

    func loadIfNeeded(from config: DashboardConfig?) {
        guard draft == nil, let config else { return }
        draft = config
        selectedPageId = config.activePageId
        validate()
        applyStatus = .clean
    }

    func replaceDraft(with config: DashboardConfig, markClean: Bool = false) {
        draft = config
        if !config.pages.contains(where: { $0.id == selectedPageId }) {
            selectedPageId = config.activePageId
        }
        selectedWidgetIds.removeAll()
        validate()
        if markClean {
            undoStack.removeAll()
            redoStack.removeAll()
            applyStatus = .clean
        } else {
            applyStatus = .unsaved
        }
    }

    // MARK: - Undo / Redo

    func recordUndoCheckpoint() {
        guard let d = draft else { return }
        if undoStack.last == d { return }
        undoStack.append(d)
        if undoStack.count > maxUndo {
            undoStack.removeFirst()
        }
        redoStack.removeAll()
    }

    func undo() {
        guard let prev = undoStack.popLast(), let cur = draft else { return }
        redoStack.append(cur)
        draft = prev
        validate()
        applyStatus = .unsaved
    }

    func redo() {
        guard let next = redoStack.popLast(), let cur = draft else { return }
        undoStack.append(cur)
        draft = next
        validate()
        applyStatus = .unsaved
    }

    // MARK: - Page Operations

    func addPage(title: String = "Custom Page", icon: String = "grid") {
        guard var d = draft else { return }
        recordUndoCheckpoint()
        let id = "page_\(UUID().uuidString.prefix(6).lowercased())"
        let newPage = PageConfig(
            id: id,
            title: title,
            icon: icon,
            primary: true,
            themeOverrides: nil,
            landscape: GridLayout(cols: 12, rows: 6, widgets: []),
            portrait: GridLayout(cols: 6, rows: 10, widgets: [])
        )
        d.pages.append(newPage)
        commit(d, client: nil)
        selectedPageId = id
        selectedWidgetIds.removeAll()
    }

    func duplicateSelectedPage() {
        guard var d = draft, let src = selectedPage else { return }
        recordUndoCheckpoint()
        let suffix = UUID().uuidString.prefix(4).lowercased()
        var copy = src
        copy.id = "\(src.id)_\(suffix)"
        copy.title = "\(src.title) Copy"
        copy.landscape.widgets = copy.landscape.widgets.map { w in var cw = w; cw.id = "\(w.id)_\(suffix)"; return cw }
        copy.portrait.widgets = copy.portrait.widgets.map { w in var cw = w; cw.id = "\(w.id)_\(suffix)"; return cw }
        d.pages.append(copy)
        commit(d, client: nil)
        selectedPageId = copy.id
    }

    func deletePage(id: String) {
        guard var d = draft, d.pages.count > 1 else { return }
        recordUndoCheckpoint()
        d.pages.removeAll { $0.id == id }
        if d.activePageId == id, let first = d.pages.first {
            d.activePageId = first.id
        }
        if selectedPageId == id, let first = d.pages.first {
            selectedPageId = first.id
        }
        commit(d, client: nil)
    }

    func renameSelectedPage(title: String) {
        guard var d = draft, let idx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        d.pages[idx].title = title
        commit(d, client: nil)
    }

    func setSelectedPageIcon(_ icon: String) {
        guard var d = draft, let idx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        d.pages[idx].icon = icon
        commit(d, client: nil)
    }

    func setSelectedPagePrimary(_ isPrimary: Bool) {
        guard var d = draft, let idx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        d.pages[idx].primary = isPrimary
        commit(d, client: nil)
    }

    func movePage(id: String, delta: Int) {
        guard var d = draft, let idx = d.pages.firstIndex(where: { $0.id == id }) else { return }
        let target = idx + delta
        guard target >= 0 && target < d.pages.count else { return }
        recordUndoCheckpoint()
        let item = d.pages.remove(at: idx)
        d.pages.insert(item, at: target)
        commit(d, client: nil)
    }

    func copyLayout(from source: EditorOrientation, to dest: EditorOrientation) {
        guard var d = draft, let idx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        let srcGrid = source == .landscape ? d.pages[idx].landscape : d.pages[idx].portrait
        let dstCols = dest == .landscape ? 12 : 6
        let dstRows = dest == .landscape ? 6 : 10
        var placed: [WidgetConfig] = []
        var curCol = 0
        var curRow = 0
        for w in srcGrid.widgets {
            var nw = w
            nw.id = "\(dest == .portrait ? "p_" : "l_")\(UUID().uuidString.prefix(5).lowercased())"
            nw.colSpan = min(w.colSpan, dstCols)
            nw.rowSpan = min(w.rowSpan, dstRows)
            if curCol + nw.colSpan > dstCols {
                curCol = 0
                curRow += max(1, nw.rowSpan)
            }
            if curRow + nw.rowSpan <= dstRows {
                nw.col = curCol
                nw.row = curRow
                placed.append(nw)
                curCol += nw.colSpan
            }
        }
        let newGrid = GridLayout(cols: dstCols, rows: dstRows, widgets: placed)
        if dest == .landscape { d.pages[idx].landscape = newGrid }
        else { d.pages[idx].portrait = newGrid }
        commit(d, client: nil)
    }

    // MARK: - Widget Operations

    func addWidget(from entry: WidgetCatalogEntry, atCol: Int? = nil, atRow: Int? = nil, client: CoreClient?) {
        guard var d = draft, let pIdx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        var grid = orientation == .landscape ? d.pages[pIdx].landscape : d.pages[pIdx].portrait
        let spanC = min(entry.defaultColSpan, grid.cols)
        let spanR = min(entry.defaultRowSpan, grid.rows)

        var targetPos: (Int, Int)?
        if let c = atCol, let r = atRow, canPlace(col: c, row: r, colSpan: spanC, rowSpan: spanR, in: grid, ignoring: nil) {
            targetPos = (c, r)
        } else {
            outer: for r in 0...(grid.rows - spanR) {
                for c in 0...(grid.cols - spanC) {
                    if canPlace(col: c, row: r, colSpan: spanC, rowSpan: spanR, in: grid, ignoring: nil) {
                        targetPos = (c, r)
                        break outer
                    }
                }
            }
        }
        guard let (c, r) = targetPos else {
            validationErrors = ["No free \(spanC)×\(spanR) space on this page"]
            return
        }
        recordUndoCheckpoint()
        let w = WidgetConfig(
            id: "w_\(UUID().uuidString.prefix(6).lowercased())",
            type: entry.type,
            title: entry.defaultTitle,
            col: c, row: r,
            colSpan: spanC, rowSpan: spanR,
            settings: entry.defaultSettings,
            themeOverrides: nil
        )
        grid.widgets.append(w)
        if orientation == .landscape { d.pages[pIdx].landscape = grid }
        else { d.pages[pIdx].portrait = grid }
        selectedWidgetIds = [w.id]
        commit(d, client: client)
    }

    func updateWidget(_ id: String, checkpoint: Bool = true, client: CoreClient?, mutate: (inout WidgetConfig) -> Void) {
        guard var d = draft,
              let pIdx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        var grid = orientation == .landscape ? d.pages[pIdx].landscape : d.pages[pIdx].portrait
        guard let wIdx = grid.widgets.firstIndex(where: { $0.id == id }) else { return }
        if checkpoint { recordUndoCheckpoint() }
        mutate(&grid.widgets[wIdx])
        // Clamp to grid bounds
        grid.widgets[wIdx].colSpan = max(1, min(grid.cols, grid.widgets[wIdx].colSpan))
        grid.widgets[wIdx].rowSpan = max(1, min(grid.rows, grid.widgets[wIdx].rowSpan))
        grid.widgets[wIdx].col = max(0, min(grid.cols - grid.widgets[wIdx].colSpan, grid.widgets[wIdx].col))
        grid.widgets[wIdx].row = max(0, min(grid.rows - grid.widgets[wIdx].rowSpan, grid.widgets[wIdx].row))
        if orientation == .landscape { d.pages[pIdx].landscape = grid }
        else { d.pages[pIdx].portrait = grid }
        commit(d, client: client)
    }

    func nudgeSelected(dx: Int, dy: Int, client: CoreClient?) {
        guard !selectedWidgetIds.isEmpty else { return }
        recordUndoCheckpoint()
        for id in selectedWidgetIds {
            updateWidget(id, checkpoint: false, client: client) { w in
                w.col += dx
                w.row += dy
            }
        }
    }

    func deleteSelectedWidgets(client: CoreClient?) {
        guard var d = draft,
              !selectedWidgetIds.isEmpty,
              let pIdx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        if orientation == .landscape {
            d.pages[pIdx].landscape.widgets.removeAll { selectedWidgetIds.contains($0.id) }
        } else {
            d.pages[pIdx].portrait.widgets.removeAll { selectedWidgetIds.contains($0.id) }
        }
        selectedWidgetIds.removeAll()
        commit(d, client: client)
    }

    func copySelectedWidgets() {
        guard let g = currentGrid else { return }
        clipboardWidgets = g.widgets.filter { selectedWidgetIds.contains($0.id) }
    }

    func pasteWidgets(client: CoreClient?) {
        guard !clipboardWidgets.isEmpty,
              var d = draft,
              let pIdx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        var grid = orientation == .landscape ? d.pages[pIdx].landscape : d.pages[pIdx].portrait
        recordUndoCheckpoint()
        var newSel: Set<String> = []
        for src in clipboardWidgets {
            var placed: (Int, Int)?
            outer: for r in 0...(grid.rows - src.rowSpan) {
                for c in 0...(grid.cols - src.colSpan) {
                    if canPlace(col: c, row: r, colSpan: src.colSpan, rowSpan: src.rowSpan, in: grid, ignoring: nil) {
                        placed = (c, r)
                        break outer
                    }
                }
            }
            if let (c, r) = placed {
                var nw = src
                nw.id = "w_\(UUID().uuidString.prefix(6).lowercased())"
                nw.col = c; nw.row = r
                grid.widgets.append(nw)
                newSel.insert(nw.id)
            }
        }
        if !newSel.isEmpty {
            if orientation == .landscape { d.pages[pIdx].landscape = grid }
            else { d.pages[pIdx].portrait = grid }
            selectedWidgetIds = newSel
            commit(d, client: client)
        }
    }

    func duplicateSelectedWidget(client: CoreClient?) {
        copySelectedWidgets()
        pasteWidgets(client: client)
    }

    // MARK: - Theme Overrides

    func setGlobalTheme(_ themeId: String, client: CoreClient?) {
        guard var d = draft else { return }
        recordUndoCheckpoint()
        d.activeThemeId = themeId
        commit(d, client: client)
    }

    func setPageThemeOverride(key: String, value: JSONValue?, client: CoreClient?) {
        guard var d = draft, let pIdx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        var ov = d.pages[pIdx].themeOverrides ?? [:]
        if let value { ov[key] = value } else { ov.removeValue(forKey: key) }
        d.pages[pIdx].themeOverrides = ov.isEmpty ? nil : ov
        commit(d, client: client)
    }

    func resetPageThemeOverrides(client: CoreClient?) {
        guard var d = draft, let pIdx = d.pages.firstIndex(where: { $0.id == selectedPageId }) else { return }
        recordUndoCheckpoint()
        d.pages[pIdx].themeOverrides = nil
        commit(d, client: client)
    }

    func setWidgetThemeOverride(widgetId: String, key: String, value: JSONValue?, client: CoreClient?) {
        updateWidget(widgetId, checkpoint: true, client: client) { w in
            var ov = w.themeOverrides ?? [:]
            if let value { ov[key] = value } else { ov.removeValue(forKey: key) }
            w.themeOverrides = ov.isEmpty ? nil : ov
        }
    }

    func resetWidgetThemeOverrides(widgetId: String, client: CoreClient?) {
        updateWidget(widgetId, checkpoint: true, client: client) { w in
            w.themeOverrides = nil
        }
    }

    // MARK: - Validation & Apply

    func collidingWidgetIds(in grid: GridLayout) -> Set<String> {
        var occupied: [Int: String] = [:]
        var bad: Set<String> = []
        for w in grid.widgets {
            if w.col < 0 || w.row < 0 || w.col + w.colSpan > grid.cols || w.row + w.rowSpan > grid.rows {
                bad.insert(w.id)
                continue
            }
            for r in w.row..<(w.row + w.rowSpan) {
                for c in w.col..<(w.col + w.colSpan) {
                    let key = r * grid.cols + c
                    if let other = occupied[key] {
                        bad.insert(w.id)
                        bad.insert(other)
                    } else {
                        occupied[key] = w.id
                    }
                }
            }
        }
        return bad
    }

    func canPlace(col: Int, row: Int, colSpan: Int, rowSpan: Int, in grid: GridLayout, ignoring: String?) -> Bool {
        if col < 0 || row < 0 || col + colSpan > grid.cols || row + rowSpan > grid.rows { return false }
        for w in grid.widgets where w.id != ignoring {
            let overlapX = col < w.col + w.colSpan && col + colSpan > w.col
            let overlapY = row < w.row + w.rowSpan && row + rowSpan > w.row
            if overlapX && overlapY { return false }
        }
        return true
    }

    @discardableResult
    func validate() -> Bool {
        guard let d = draft else {
            validationErrors = ["No dashboard loaded"]
            return false
        }
        var errs: [String] = []
        if d.pages.isEmpty { errs.append("At least one page is required") }
        for p in d.pages {
            let lc = collidingWidgetIds(in: p.landscape)
            if !lc.isEmpty { errs.append("Page '\(p.title)' landscape overlap: \(lc.joined(separator: ", "))") }
            let pc = collidingWidgetIds(in: p.portrait)
            if !pc.isEmpty { errs.append("Page '\(p.title)' portrait overlap: \(pc.joined(separator: ", "))") }
        }
        validationErrors = errs
        return errs.isEmpty
    }

    func applyToDevice(client: CoreClient) async {
        guard var d = draft else { return }
        guard validate() else {
            applyStatus = .validationFailed(validationErrors.first ?? "Validation failed")
            return
        }
        guard client.coreReachable else {
            applyStatus = .offline
            return
        }
        d.revision = max(d.revision, client.snapshot?.dashboard?.revision ?? 0) + 1
        d.activePageId = d.pages.contains(where: { $0.id == selectedPageId }) ? selectedPageId : d.pages[0].id
        draft = d
        applyStatus = .applying
        let ok = await client.applyConfig(d)
        applyStatus = ok ? .applied(rev: d.revision) : .validationFailed(client.lastError ?? "Apply failed")
    }

    private func commit(_ newDraft: DashboardConfig, client: CoreClient?) {
        draft = newDraft
        let valid = validate()
        if !valid {
            applyStatus = .validationFailed(validationErrors.first ?? "Invalid layout")
            return
        }
        applyStatus = .unsaved
        if liveEditMode, let client {
            liveDebounceTask?.cancel()
            liveDebounceTask = Task { [weak self] in
                try? await Task.sleep(for: .milliseconds(350))
                guard !Task.isCancelled, let self else { return }
                await self.applyToDevice(client: client)
            }
        }
    }
}
