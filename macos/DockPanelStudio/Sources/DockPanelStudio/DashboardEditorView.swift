import SwiftUI

struct DashboardEditorView: View {
    @ObservedObject var store: EditorStore
    @ObservedObject var client: CoreClient

    @State private var widgetSearch = ""
    @State private var selectedCategory = "All"

    var body: some View {
        VStack(spacing: 0) {
            editorToolbar
            Divider()
            HSplitView {
                leftSidebar
                    .frame(minWidth: 220, idealWidth: 248, maxWidth: 300)

                VStack(spacing: 0) {
                    PreviewCanvasView(store: store, client: client)
                    Divider()
                    bottomStatusBar
                }
                .frame(minWidth: 480)

                PropertyInspectorView(store: store, client: client)
                    .frame(minWidth: 240, idealWidth: 276, maxWidth: 330)
            }
        }
        .onAppear {
            store.loadIfNeeded(from: client.snapshot?.dashboard)
        }
        .onChange(of: client.snapshot?.dashboard?.revision) { _, _ in
            if store.draft == nil {
                store.loadIfNeeded(from: client.snapshot?.dashboard)
            }
        }
    }

    private var editorToolbar: some View {
        HStack(spacing: 10) {
            // Undo / Redo
            HStack(spacing: 4) {
                Button { store.undo() } label: { Image(systemName: "arrow.uturn.backward") }
                    .disabled(!store.canUndo)
                    .help("Undo (⌘Z)")
                Button { store.redo() } label: { Image(systemName: "arrow.uturn.forward") }
                    .disabled(!store.canRedo)
                    .help("Redo (⌘⇧Z)")
            }

            Divider().frame(height: 18)

            // Orientation picker
            Picker("", selection: $store.orientation) {
                ForEach(EditorOrientation.allCases) { o in
                    Text(o.label).tag(o)
                }
            }
            .pickerStyle(.segmented)
            .frame(width: 170)

            // Preview mode
            Picker("Preview", selection: $store.previewMode) {
                ForEach(PreviewDataMode.allCases) { m in
                    Text(m.rawValue).tag(m)
                }
            }
            .frame(width: 135)

            Toggle("Grid", isOn: $store.showGrid)
                .toggleStyle(.checkbox)
            Toggle("Snap", isOn: $store.snapToGrid)
                .toggleStyle(.checkbox)

            // Zoom slider
            HStack(spacing: 4) {
                Image(systemName: "minus.magnifyingglass").font(.caption)
                Slider(value: $store.zoom, in: 0.75...1.6)
                    .frame(width: 75)
                Image(systemName: "plus.magnifyingglass").font(.caption)
            }

            Spacer()

            Toggle("Live Edit", isOn: $store.liveEditMode)
                .toggleStyle(.switch)
                .controlSize(.small)

            Button {
                Task { await store.applyToDevice(client: client) }
            } label: {
                Label("Apply to Device", systemImage: "arrow.up.to.line.circle.fill")
            }
            .buttonStyle(.borderedProminent)
            .disabled(!client.coreReachable || !store.validationErrors.isEmpty)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .background(Color(nsColor: .windowBackgroundColor))
    }

    private var leftSidebar: some View {
        VStack(spacing: 0) {
            // Pages section
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text("PAGES").font(.caption.weight(.bold)).foregroundStyle(.secondary)
                    Spacer()
                    Button { store.addPage() } label: { Image(systemName: "plus") }
                        .buttonStyle(.borderless)
                        .help("Create new page")
                }
                ScrollView {
                    VStack(spacing: 3) {
                        ForEach(store.draft?.pages ?? []) { p in
                            HStack(spacing: 6) {
                                Image(systemName: p.primary ? "dock.rectangle" : "rectangle.stack")
                                    .font(.caption)
                                    .foregroundStyle(p.id == store.selectedPageId ? Color.accentColor : .secondary)
                                Text(p.title)
                                    .font(.callout)
                                    .lineLimit(1)
                                Spacer()
                                if p.id == store.selectedPageId {
                                    Button { store.movePage(id: p.id, delta: -1) } label: { Image(systemName: "chevron.up").font(.caption2) }.buttonStyle(.borderless)
                                    Button { store.movePage(id: p.id, delta: 1) } label: { Image(systemName: "chevron.down").font(.caption2) }.buttonStyle(.borderless)
                                }
                            }
                            .padding(.horizontal, 8)
                            .padding(.vertical, 5)
                            .background(p.id == store.selectedPageId ? Color.accentColor.opacity(0.16) : Color.clear, in: RoundedRectangle(cornerRadius: 6))
                            .contentShape(Rectangle())
                            .onTapGesture {
                                store.selectedPageId = p.id
                                store.selectedWidgetIds.removeAll()
                            }
                        }
                    }
                }
                .frame(maxHeight: 200)
            }
            .padding(10)

            Divider()

            // Widget Library section
            VStack(alignment: .leading, spacing: 6) {
                Text("WIDGET LIBRARY").font(.caption.weight(.bold)).foregroundStyle(.secondary)
                TextField("Search widgets…", text: $widgetSearch)
                    .textFieldStyle(.roundedBorder)
                Picker("", selection: $selectedCategory) {
                    ForEach(WidgetCatalog.categories, id: \.self) { c in
                        Text(c).tag(c)
                    }
                }
                .pickerStyle(.menu)

                ScrollView {
                    LazyVStack(spacing: 5) {
                        ForEach(filteredCatalog) { entry in
                            HStack(alignment: .top, spacing: 8) {
                                Image(systemName: entry.icon)
                                    .frame(width: 20)
                                    .foregroundStyle(entry.available ? Color.accentColor : Color.secondary)
                                VStack(alignment: .leading, spacing: 2) {
                                    HStack {
                                        Text(entry.name)
                                            .font(.caption.weight(.semibold))
                                        Spacer()
                                        if !entry.available, let note = entry.releaseNote {
                                            Text(note)
                                                .font(.caption2)
                                                .foregroundStyle(.orange)
                                        } else {
                                            Text("\(entry.defaultColSpan)×\(entry.defaultRowSpan)")
                                                .font(.caption2.monospaced())
                                                .foregroundStyle(.secondary)
                                        }
                                    }
                                    Text(entry.summary)
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                        .lineLimit(2)
                                }
                            }
                            .padding(7)
                            .background(Color(nsColor: .textBackgroundColor).opacity(0.6), in: RoundedRectangle(cornerRadius: 7))
                            .overlay(
                                RoundedRectangle(cornerRadius: 7)
                                    .stroke(Color.primary.opacity(0.08), lineWidth: 1)
                            )
                            .opacity(entry.available ? 1.0 : 0.6)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                if entry.available {
                                    store.addWidget(from: entry, client: client)
                                }
                            }
                            .help(entry.available ? "Click to add \(entry.name) to current page" : "Upcoming in \(entry.releaseNote ?? "future session")")
                        }
                    }
                }
            }
            .padding(10)
        }
        .background(Color(nsColor: .controlBackgroundColor))
    }

    private var filteredCatalog: [WidgetCatalogEntry] {
        WidgetCatalog.all.filter { e in
            let catOk = selectedCategory == "All" || e.category == selectedCategory
            let q = widgetSearch.trimmingCharacters(in: .whitespaces).lowercased()
            let searchOk = q.isEmpty || e.name.lowercased().contains(q) || e.summary.lowercased().contains(q) || e.type.lowercased().contains(q)
            return catOk && searchOk
        }
    }

    private var bottomStatusBar: some View {
        HStack(spacing: 12) {
            Circle()
                .fill(client.snapshot?.connected == true ? Color.green : Color.red)
                .frame(width: 8, height: 8)
            Text(client.snapshot?.connected == true ? "Vivo 1609 Connected" : "Device Offline")
                .font(.caption)
            Text("\(Int(store.orientation.logicalSize.width))×\(Int(store.orientation.logicalSize.height)) dp")
                .font(.caption.monospaced())
                .foregroundStyle(.secondary)

            Spacer()

            if !store.validationErrors.isEmpty {
                Label(store.validationErrors[0], systemImage: "exclamationmark.triangle.fill")
                    .font(.caption)
                    .foregroundStyle(.red)
                    .lineLimit(1)
            } else {
                Text(applyStatusLabel)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(applyStatusColor)
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .background(Color(nsColor: .windowBackgroundColor))
    }

    private var applyStatusLabel: String {
        switch store.applyStatus {
        case .clean: return "In Sync"
        case .unsaved: return "Unsaved Draft"
        case .applying: return "Applying…"
        case .applied(let rev): return "Applied rev \(rev)"
        case .offline: return "Device Offline"
        case .validationFailed(let err): return err
        }
    }

    private var applyStatusColor: Color {
        switch store.applyStatus {
        case .clean, .applied: return .green
        case .unsaved, .applying: return .orange
        case .offline, .validationFailed: return .red
        }
    }
}
