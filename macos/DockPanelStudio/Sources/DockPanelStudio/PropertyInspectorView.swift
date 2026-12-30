import SwiftUI

struct PropertyInspectorView: View {
    @ObservedObject var store: EditorStore
    @ObservedObject var client: CoreClient

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if let widget = store.primarySelectedWidget {
                    widgetInspector(widget)
                } else if let page = store.selectedPage {
                    pageInspector(page)
                } else {
                    ContentUnavailableView("No Selection", systemImage: "square.dashed", description: Text("Click a widget on the canvas to edit layout, settings, and theme overrides."))
                }
            }
            .padding(14)
        }
        .background(Color(nsColor: .controlBackgroundColor))
    }

    private func widgetInspector(_ w: WidgetConfig) -> some View {
        let gridCols = store.currentGrid?.cols ?? 12
        let gridRows = store.currentGrid?.rows ?? 6
        let globalId = store.draft?.activeThemeId ?? "expressive_dark"
        let pageOv = store.selectedPage?.themeOverrides
        let resolvedBase = StudioThemeTokens.resolve(themeId: globalId, pageOverrides: pageOv, widgetOverrides: nil)

        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(WidgetCatalog.entry(for: w.type)?.name ?? w.type)
                        .font(.headline)
                    Text(w.id)
                        .font(.caption.monospaced())
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Button(role: .destructive) {
                    store.deleteSelectedWidgets(client: client)
                } label: {
                    Image(systemName: "trash")
                }
                .buttonStyle(.borderless)
                .help("Delete selected widget")
            }

            Divider()

            GroupBox("Layout (\(store.orientation.label) \(gridCols)×\(gridRows))") {
                VStack(spacing: 8) {
                    TextField("Title", text: Binding(
                        get: { w.title ?? "" },
                        set: { v in store.updateWidget(w.id, client: client) { $0.title = v } }
                    ))
                    .textFieldStyle(.roundedBorder)

                    Stepper("Column X: \(w.col)", value: Binding(
                        get: { w.col },
                        set: { v in store.updateWidget(w.id, client: client) { $0.col = v } }
                    ), in: 0...max(0, gridCols - w.colSpan))

                    Stepper("Row Y: \(w.row)", value: Binding(
                        get: { w.row },
                        set: { v in store.updateWidget(w.id, client: client) { $0.row = v } }
                    ), in: 0...max(0, gridRows - w.rowSpan))

                    Stepper("Width (cols): \(w.colSpan)", value: Binding(
                        get: { w.colSpan },
                        set: { v in store.updateWidget(w.id, client: client) { $0.colSpan = v } }
                    ), in: 1...gridCols)

                    Stepper("Height (rows): \(w.rowSpan)", value: Binding(
                        get: { w.rowSpan },
                        set: { v in store.updateWidget(w.id, client: client) { $0.rowSpan = v } }
                    ), in: 1...gridRows)

                    HStack {
                        Button("Duplicate") { store.duplicateSelectedWidget(client: client) }
                        Button("Copy") { store.copySelectedWidgets() }
                    }
                }
                .padding(.top, 4)
            }

            if w.type == "placeholder_card" || w.type == "metric_sparkline" || w.type == "metric_gauge" {
                GroupBox("Data & Settings") {
                    VStack(alignment: .leading, spacing: 8) {
                        if w.type == "placeholder_card" {
                            TextField("Subtitle", text: Binding(
                                get: { w.settings?["subtitle"]?.stringValue ?? "" },
                                set: { v in store.updateWidget(w.id, client: client) { var s = $0.settings ?? [:]; s["subtitle"] = .string(v); $0.settings = s } }
                            ))
                            .textFieldStyle(.roundedBorder)
                            TextField("Badge", text: Binding(
                                get: { w.settings?["badge"]?.stringValue ?? "" },
                                set: { v in store.updateWidget(w.id, client: client) { var s = $0.settings ?? [:]; s["badge"] = .string(v); $0.settings = s } }
                            ))
                            .textFieldStyle(.roundedBorder)
                        }
                        if w.type == "metric_sparkline" || w.type == "metric_gauge" {
                            Picker("Metric Source", selection: Binding(
                                get: { w.settings?["metric"]?.stringValue ?? "cpu" },
                                set: { v in store.updateWidget(w.id, client: client) { var s = $0.settings ?? [:]; s["metric"] = .string(v); $0.settings = s } }
                            )) {
                                Text("CPU").tag("cpu")
                                Text("GPU").tag("gpu")
                                Text("Memory").tag("memory")
                                Text("Network").tag("network")
                                Text("Thermal").tag("thermal")
                            }
                        }
                    }
                    .padding(.top, 4)
                }
            }

            GroupBox("Theme Overrides (Widget → Page → Global)") {
                VStack(alignment: .leading, spacing: 10) {
                    overrideColorRow(
                        label: "Surface",
                        key: "surface",
                        inheritedHex: resolvedBase.surface,
                        overrideHex: w.themeOverrides?["surface"]?.stringValue
                    ) { hex in
                        store.setWidgetThemeOverride(widgetId: w.id, key: "surface", value: hex.map { .string($0) }, client: client)
                    }

                    overrideColorRow(
                        label: "Accent",
                        key: "accent",
                        inheritedHex: resolvedBase.accent,
                        overrideHex: w.themeOverrides?["accent"]?.stringValue
                    ) { hex in
                        store.setWidgetThemeOverride(widgetId: w.id, key: "accent", value: hex.map { .string($0) }, client: client)
                    }

                    let ovRadius = w.themeOverrides?["cardCornerRadiusDp"]?.doubleValue
                    HStack {
                        Text(ovRadius != nil ? "Corner Radius (Overridden)" : "Corner Radius (Inherited)")
                            .font(.caption)
                            .foregroundStyle(ovRadius != nil ? .primary : .secondary)
                        Spacer()
                        if ovRadius != nil {
                            Button("Reset") {
                                store.setWidgetThemeOverride(widgetId: w.id, key: "cardCornerRadiusDp", value: nil, client: client)
                            }
                            .font(.caption2)
                        }
                    }
                    Slider(
                        value: Binding(
                            get: { ovRadius ?? resolvedBase.cardCornerRadiusDp },
                            set: { v in store.setWidgetThemeOverride(widgetId: w.id, key: "cardCornerRadiusDp", value: .number(v.rounded()), client: client) }
                        ),
                        in: 0...28,
                        step: 1
                    )

                    if w.themeOverrides != nil && !(w.themeOverrides?.isEmpty ?? true) {
                        Button("Reset All Widget Overrides") {
                            store.resetWidgetThemeOverrides(widgetId: w.id, client: client)
                        }
                        .font(.caption)
                    }
                }
                .padding(.top, 4)
            }
        }
    }

    private func pageInspector(_ page: PageConfig) -> some View {
        let globalId = store.draft?.activeThemeId ?? "expressive_dark"
        let globalTheme = StudioThemeTokens.resolve(themeId: globalId, pageOverrides: nil, widgetOverrides: nil)

        return VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Page: \(page.title)")
                    .font(.headline)
                Text("ID: \(page.id) • \(store.orientation.label)")
                    .font(.caption.monospaced())
                    .foregroundStyle(.secondary)
            }
            Divider()

            GroupBox("Page Properties") {
                VStack(alignment: .leading, spacing: 8) {
                    TextField("Title", text: Binding(
                        get: { page.title },
                        set: { store.renameSelectedPage(title: $0) }
                    ))
                    .textFieldStyle(.roundedBorder)

                    Picker("Icon", selection: Binding(
                        get: { page.icon },
                        set: { store.setSelectedPageIcon($0) }
                    )) {
                        ForEach(["grid", "sliders", "music", "clock", "touch", "pulse"], id: \.self) { ic in
                            Text(ic.capitalized).tag(ic)
                        }
                    }

                    Toggle("Show in Bottom Navigation", isOn: Binding(
                        get: { page.primary },
                        set: { store.setSelectedPagePrimary($0) }
                    ))
                }
                .padding(.top, 4)
            }

            GroupBox("Orientation Helpers") {
                VStack(alignment: .leading, spacing: 8) {
                    Button("Copy Landscape → Portrait (Reflow)") {
                        store.copyLayout(from: .landscape, to: .portrait)
                    }
                    Button("Copy Portrait → Landscape (Reflow)") {
                        store.copyLayout(from: .portrait, to: .landscape)
                    }
                }
                .padding(.top, 4)
            }

            GroupBox("Page Theme Overrides") {
                VStack(alignment: .leading, spacing: 10) {
                    overrideColorRow(
                        label: "Background",
                        key: "background",
                        inheritedHex: globalTheme.background,
                        overrideHex: page.themeOverrides?["background"]?.stringValue
                    ) { hex in
                        store.setPageThemeOverride(key: "background", value: hex.map { .string($0) }, client: client)
                    }
                    overrideColorRow(
                        label: "Accent",
                        key: "accent",
                        inheritedHex: globalTheme.accent,
                        overrideHex: page.themeOverrides?["accent"]?.stringValue
                    ) { hex in
                        store.setPageThemeOverride(key: "accent", value: hex.map { .string($0) }, client: client)
                    }
                    if page.themeOverrides != nil && !(page.themeOverrides?.isEmpty ?? true) {
                        Button("Reset Page Overrides") {
                            store.resetPageThemeOverrides(client: client)
                        }
                        .font(.caption)
                    }
                }
                .padding(.top, 4)
            }

            GroupBox("Quick Actions") {
                HStack {
                    Button("Duplicate Page") { store.duplicateSelectedPage() }
                    Button("Delete", role: .destructive) { store.deletePage(id: page.id) }
                        .disabled((store.draft?.pages.count ?? 1) <= 1)
                }
                .padding(.top, 4)
            }
        }
    }

    private func overrideColorRow(label: String, key: String, inheritedHex: String, overrideHex: String?, onChange: @escaping (String?) -> Void) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 1) {
                Text(label).font(.caption.weight(.medium))
                Text(overrideHex != nil ? "Overridden" : "Inherited")
                    .font(.caption2)
                    .foregroundStyle(overrideHex != nil ? Color.accentColor : Color.secondary)
            }
            Spacer()
            ColorPicker("", selection: Binding(
                get: { Color(hex: overrideHex ?? inheritedHex) },
                set: { onChange($0.toHex()) }
            ))
            .labelsHidden()
            if overrideHex != nil {
                Button("Reset") { onChange(nil) }
                    .font(.caption2)
            }
        }
    }
}
