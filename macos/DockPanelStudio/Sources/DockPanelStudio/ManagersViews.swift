import SwiftUI
import AppKit
import UniformTypeIdentifiers

// MARK: - Profiles Manager (.dockpanel import/export)

struct ProfilesManagerView: View {
    @ObservedObject var client: CoreClient
    @ObservedObject var store: EditorStore
    @State private var newName = ""
    @State private var newDesc = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading) {
                        Text("Profiles").font(.title2.bold())
                        Text("Manage built-in & custom `.dockpanel` dashboard profiles")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Import .dockpanel…") { importProfile() }
                    Button("Refresh") { Task { await client.fetchProfiles() } }
                }

                LazyVGrid(columns: [GridItem(.adaptive(minimum: 260), spacing: 12)], spacing: 12) {
                    ForEach(client.profiles) { p in
                        let isActive = p.id == client.activeProfileId
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(p.name).font(.headline)
                                Spacer()
                                if isActive {
                                    Text("ACTIVE").font(.caption2.bold())
                                        .padding(.horizontal, 6).padding(.vertical, 2)
                                        .background(Color.green.opacity(0.2), in: Capsule())
                                        .foregroundStyle(.green)
                                } else if p.builtIn {
                                    Text("BUILT-IN").font(.caption2)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            Text(p.description).font(.caption).foregroundStyle(.secondary).lineLimit(2)
                            Text("Theme: \(p.config.activeThemeId) • \(p.config.pages.count) pages")
                                .font(.caption2.monospaced()).foregroundStyle(.secondary)
                            HStack {
                                Button("Activate") {
                                    Task {
                                        if let cfg = await client.activateProfile(id: p.id) {
                                            store.replaceDraft(with: cfg, markClean: true)
                                        }
                                    }
                                }
                                .buttonStyle(.borderedProminent)
                                .disabled(isActive)
                                Button("Export…") { exportProfile(p) }
                                if !p.builtIn {
                                    Button(role: .destructive) {
                                        Task { await client.deleteProfile(id: p.id) }
                                    } label: { Image(systemName: "trash") }
                                }
                            }
                        }
                        .padding(12)
                        .background(Color(nsColor: .controlBackgroundColor), in: RoundedRectangle(cornerRadius: 10))
                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(isActive ? Color.green.opacity(0.6) : Color.primary.opacity(0.08)))
                    }
                }

                GroupBox("Save Current Editor Draft as New Profile") {
                    HStack {
                        TextField("Profile name", text: $newName).textFieldStyle(.roundedBorder)
                        TextField("Description", text: $newDesc).textFieldStyle(.roundedBorder)
                        Button("Save Profile") {
                            guard let cfg = store.draft, !newName.isEmpty else { return }
                            let entry = ProfileEntry(id: "", name: newName, description: newDesc, builtIn: false, updatedAt: 0, config: cfg)
                            Task {
                                if await client.upsertProfile(entry) {
                                    newName = ""
                                    newDesc = ""
                                }
                            }
                        }
                        .disabled(newName.isEmpty || store.draft == nil)
                    }
                    .padding(.top, 4)
                }
            }
            .padding(18)
        }
        .onAppear { Task { await client.fetchProfiles() } }
    }

    private func exportProfile(_ p: ProfileEntry) {
        Task {
            guard let data = await client.exportProfilePackage(id: p.id) else { return }
            let panel = NSSavePanel()
            panel.nameFieldStringValue = "\(p.name.lowercased().replacingOccurrences(of: " ", with: "-")).dockpanel"
            if panel.runModal() == .OK, let url = panel.url {
                try? data.write(to: url, options: .atomic)
                client.statusBanner = "Exported \(url.lastPathComponent)"
            }
        }
    }

    private func importProfile() {
        let panel = NSOpenPanel()
        panel.allowsMultipleSelection = false
        panel.canChooseDirectories = false
        if panel.runModal() == .OK, let url = panel.url, let data = try? Data(contentsOf: url) {
            Task { _ = await client.importProfilePackage(data) }
        }
    }
}

// MARK: - Themes Gallery & Advanced Studio (7 First-Party Design Systems)

struct ThemesManagerView: View {
    @ObservedObject var store: EditorStore
    @ObservedObject var client: CoreClient

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Theme Studio — 7 Design Systems").font(.title2.bold())
                        Text("Distinct geometry, typography, charts, navigation & real OpenGL ES 2.0 Liquid Glass")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Text("Inheritance: Global → Page → Widget")
                        .font(.caption2.monospaced()).foregroundStyle(.secondary)
                }

                LazyVGrid(columns: [GridItem(.adaptive(minimum: 290), spacing: 14)], spacing: 14) {
                    ForEach(StudioThemeTokens.primarySeven) { t in
                        themeCard(t)
                    }
                }

                LiquidGlassMaterialLabCard(store: store, client: client)

                GroupBox("Device Rendering & Global Preferences") {
                    if let d = store.draft {
                        VStack(alignment: .leading, spacing: 10) {
                            Toggle("Compact Bottom Navigation", isOn: Binding(
                                get: { d.nav.compact },
                                set: { v in Task { await client.setOption(["compactNav": v], label: "Compact Nav") } }
                            ))
                            Toggle("Reduced Motion", isOn: Binding(
                                get: { d.reducedMotion },
                                set: { v in Task { await client.setOption(["reducedMotion": v], label: "Reduced Motion") } }
                            ))
                            Toggle("Haptic Feedback", isOn: Binding(
                                get: { d.hapticsEnabled },
                                set: { v in Task { await client.setOption(["hapticsEnabled": v], label: "Haptics") } }
                            ))
                        }
                        .padding(.top, 4)
                    }
                }
            }
            .padding(18)
        }
    }

    private func themeCard(_ t: StudioThemeTokens) -> some View {
        let currentId = store.draft?.activeThemeId ?? client.snapshot?.dashboard?.activeThemeId ?? "material3_expressive"
        let baseActive = StudioThemeTokens.byId(currentId).baseId == t.baseId
        let variants = StudioThemeTokens.variants(for: t.baseId)

        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(t.name).font(.headline)
                Spacer()
                Text(t.complexity)
                    .font(.caption2.bold())
                    .padding(.horizontal, 6).padding(.vertical, 2)
                    .background(t.glassEnabled ? Color.cyan.opacity(0.2) : Color.primary.opacity(0.08), in: Capsule())
                    .foregroundStyle(t.glassEnabled ? .cyan : .secondary)
            }
            Text(t.description).font(.caption).foregroundStyle(.secondary).lineLimit(2)

            // Distinct miniature preview swatch
            RoundedRectangle(cornerRadius: t.cardCornerRadiusDp * 0.65)
                .fill(Color(hex: t.background))
                .frame(height: 82)
                .overlay(
                    HStack(spacing: 8) {
                        RoundedRectangle(cornerRadius: t.cardCornerRadiusDp * 0.45)
                            .fill(Color(hex: t.surface))
                            .overlay(RoundedRectangle(cornerRadius: t.cardCornerRadiusDp * 0.45).stroke(Color(hex: t.border), lineWidth: t.showCardBorders ? max(1, t.borderWidthDp * 0.8) : 0))
                            .overlay(Text("34%").font(.system(.title3, design: t.isMonospace ? .monospaced : .default).bold()).foregroundStyle(Color(hex: t.textPrimary)))
                        RoundedRectangle(cornerRadius: t.cardCornerRadiusDp * 0.45)
                            .fill(Color(hex: t.surfaceElevated))
                            .overlay(RoundedRectangle(cornerRadius: t.cardCornerRadiusDp * 0.45).stroke(Color(hex: t.border), lineWidth: t.showCardBorders ? max(1, t.borderWidthDp * 0.8) : 0))
                            .overlay(Circle().fill(Color(hex: t.accent)).frame(width: 22, height: 22))
                    }
                    .padding(10)
                )
                .overlay(RoundedRectangle(cornerRadius: t.cardCornerRadiusDp * 0.65).stroke(baseActive ? Color.green : Color.primary.opacity(0.1), lineWidth: baseActive ? 2 : 1))

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(variants, id: \.id) { v in
                        let vActive = currentId == v.id
                        if vActive {
                            Button(v.label) {
                                store.setGlobalTheme(v.id, client: client)
                                Task { await client.setTheme(v.id) }
                            }
                            .buttonStyle(.borderedProminent)
                            .controlSize(.small)
                        } else {
                            Button(v.label) {
                                store.setGlobalTheme(v.id, client: client)
                                Task { await client.setTheme(v.id) }
                            }
                            .buttonStyle(.bordered)
                            .controlSize(.small)
                        }
                    }
                }
            }
        }
        .padding(13)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(nsColor: .controlBackgroundColor), in: RoundedRectangle(cornerRadius: 12))
    }
}

// MARK: - Liquid Glass Material Laboratory (Live GLES2 Parameter Tuner)

struct LiquidGlassMaterialLabCard: View {
    @ObservedObject var store: EditorStore
    @ObservedObject var client: CoreClient

    @State private var refraction: Double = 0.028
    @State private var blur: Double = 1.9
    @State private var thickness: Double = 0.28
    @State private var highlight: Double = 0.56
    @State private var opacity: Double = 0.14
    @State private var dispersion: Double = 0.0

    var body: some View {
        GroupBox("Liquid Glass Material Laboratory (Live Vivo Tuning)") {
            VStack(alignment: .leading, spacing: 10) {
                Text("Tune real OpenGL ES 2.0 SDF bevel lensing, Fresnel specular glint, blur & optional dispersion. Dispersion defaults to 0.0 (no rainbow borders).")
                    .font(.caption).foregroundStyle(.secondary)
                HStack(spacing: 16) {
                    VStack(spacing: 6) {
                        labSlider("Refraction", $refraction, 0.0...0.08)
                        labSlider("Bevel Thickness", $thickness, 0.1...0.8)
                        labSlider("Blur Radius", $blur, 0.4...3.5)
                    }
                    VStack(spacing: 6) {
                        labSlider("Fresnel Highlight", $highlight, 0.0...1.1)
                        labSlider("Surface Tint", $opacity, 0.04...0.40)
                        labSlider("Dispersion (Opt.)", $dispersion, 0.0...0.025)
                    }
                }
                HStack {
                    Button("Tahoe Default") {
                        refraction = 0.028; blur = 1.9; thickness = 0.28; highlight = 0.56; opacity = 0.14; dispersion = 0.0
                        pushOverrides()
                    }
                    Button("Clear Lens") {
                        refraction = 0.036; blur = 0.9; thickness = 0.34; highlight = 0.66; opacity = 0.08; dispersion = 0.0
                        pushOverrides()
                    }
                    Button("Diagnostic Grid") {
                        Task { await client.setTheme("liquid_glass_optical_test") }
                    }
                    Spacer()
                    Button("Push Optical Params to Vivo") {
                        pushOverrides()
                    }
                    .buttonStyle(.borderedProminent)
                }
            }
            .padding(.top, 4)
        }
    }

    private func labSlider(_ label: String, _ val: Binding<Double>, _ range: ClosedRange<Double>) -> some View {
        HStack {
            Text(label).font(.caption).frame(width: 112, alignment: .leading)
            Slider(value: val, in: range)
            Text(String(format: "%.3f", val.wrappedValue)).font(.caption2.monospaced()).frame(width: 44, alignment: .trailing)
        }
    }

    private func pushOverrides() {
        guard var cfg = store.draft ?? client.snapshot?.dashboard else { return }
        cfg.activeThemeId = "liquid_glass"
        if let idx = cfg.pages.firstIndex(where: { $0.id == "system" }) {
            var ov = cfg.pages[idx].themeOverrides ?? [:]
            ov["glassRefraction"] = .number(refraction)
            ov["glassBlur"] = .number(blur)
            ov["glassThickness"] = .number(thickness)
            ov["glassHighlight"] = .number(highlight)
            ov["glassOpacity"] = .number(opacity)
            ov["glassDispersion"] = .number(dispersion)
            cfg.pages[idx].themeOverrides = ov
        }
        cfg.revision += 1
        store.replaceDraft(with: cfg, markClean: false)
        Task { _ = await client.applyConfig(cfg) }
    }
}

// MARK: - Assets Manager

struct AssetsManagerView: View {
    @ObservedObject var client: CoreClient

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    VStack(alignment: .leading) {
                        Text("Asset Library").font(.title2.bold())
                        Text("PNG, JPEG & WebP validated by magic bytes, 4 MB cap, SHA-256 deduplicated")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Import Image…") { pickAndImport() }.buttonStyle(.borderedProminent)
                    Button("Refresh") { Task { await client.fetchAssets() } }
                }

                if client.assets.isEmpty {
                    ContentUnavailableView("No Assets Imported", systemImage: "photo.on.rectangle", description: Text("Import icons or backgrounds for use in DockPanel."))
                        .frame(minHeight: 240)
                } else {
                    ForEach(client.assets) { a in
                        HStack {
                            Image(systemName: "photo").foregroundStyle(Color.accentColor)
                            VStack(alignment: .leading) {
                                Text(a.name).font(.headline)
                                Text("\(a.mimeType) • \(a.sizeBytes) B • SHA-256 \(a.hash.prefix(12))…")
                                    .font(.caption.monospaced()).foregroundStyle(.secondary)
                            }
                            Spacer()
                        }
                        .padding(10)
                        .background(Color(nsColor: .controlBackgroundColor), in: RoundedRectangle(cornerRadius: 8))
                    }
                }
            }
            .padding(18)
        }
        .onAppear { Task { await client.fetchAssets() } }
    }

    private func pickAndImport() {
        let panel = NSOpenPanel()
        panel.allowedContentTypes = [.png, .jpeg, .webP]
        panel.allowsMultipleSelection = false
        if panel.runModal() == .OK, let url = panel.url {
            Task { await client.importAsset(url: url) }
        }
    }
}

// MARK: - Actions, Macros & Permissions

struct ActionsManagerView: View {
    @ObservedObject var client: CoreClient
    @State private var search = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading) {
                        Text("Actions & Macros").font(.title2.bold())
                        Text("Registered Mac actions executed strictly by ID (no arbitrary shell execution)")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    let axOk = client.controlState?.accessibilityOk ?? false
                    Label(axOk ? "Accessibility Granted" : "Accessibility Required", systemImage: axOk ? "checkmark.shield.fill" : "exclamationmark.shield.fill")
                        .foregroundStyle(axOk ? .green : .orange)
                    if !axOk {
                        Button("Open Settings") { Task { await client.openAccessibilitySettings() } }
                    }
                    Button("Refresh") { Task { await client.fetchActions() } }
                }

                TextField("Search actions…", text: $search).textFieldStyle(.roundedBorder)

                GroupBox("Registered Actions (\(filteredActions.count))") {
                    VStack(spacing: 6) {
                        ForEach(filteredActions) { a in
                            HStack {
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(a.name).font(.callout.weight(.semibold))
                                    Text("\(a.id) • \(a.category) • \(a.type)")
                                        .font(.caption2.monospaced()).foregroundStyle(.secondary)
                                }
                                Spacer()
                                if a.installed == false {
                                    Text("Not Installed").font(.caption2).foregroundStyle(.secondary)
                                }
                                Button("Run") { Task { await client.runAction(a.id) } }
                                    .disabled(a.installed == false || !a.enabled)
                            }
                            .padding(.vertical, 3)
                            Divider()
                        }
                    }
                }

                GroupBox("Macros (\(client.macrosList.count))") {
                    ForEach(client.macrosList) { m in
                        HStack {
                            VStack(alignment: .leading) {
                                Text(m.name).font(.callout.weight(.semibold))
                                Text("\(m.id) • \(m.steps.count) steps").font(.caption2.monospaced()).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button("Run Macro") { Task { await client.runAction(m.id) } }
                        }
                        .padding(.vertical, 3)
                    }
                }

                if !client.actionHistory.isEmpty {
                    GroupBox("Recent Execution History") {
                        ForEach(client.actionHistory.suffix(12).reversed()) { r in
                            HStack {
                                Circle().fill(r.ok ? Color.green : Color.orange).frame(width: 7, height: 7)
                                Text(r.actionId).font(.caption.monospaced())
                                Text(r.message).font(.caption).foregroundStyle(.secondary)
                                Spacer()
                                Text("\(r.durationMs) ms").font(.caption2.monospaced()).foregroundStyle(.secondary)
                            }
                        }
                    }
                }
            }
            .padding(18)
        }
        .onAppear { Task { await client.fetchActions() } }
    }

    private var filteredActions: [ActionDefModel] {
        let q = search.trimmingCharacters(in: .whitespaces).lowercased()
        if q.isEmpty { return client.actionsList }
        return client.actionsList.filter { $0.name.lowercased().contains(q) || $0.id.lowercased().contains(q) || $0.category.lowercased().contains(q) }
    }
}

// MARK: - Device Manager & On-Demand Screenshot Comparison

struct DeviceManagerView: View {
    @ObservedObject var client: CoreClient
    @ObservedObject var store: EditorStore

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading) {
                        Text("Device Manager").font(.title2.bold())
                        Text("Serial-scoped USB transport, RTT diagnostics & on-demand screenshot verification")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Repair ADB") { Task { await client.setupADBReverse() } }
                    Button("Restart App") { Task { await client.restartAndroidApp() } }
                    Button("Ping") { Task { await client.pingDevice() } }
                        .disabled(client.snapshot?.connected != true)
                }

                HStack(alignment: .top, spacing: 14) {
                    GroupBox("Connected Android") {
                        VStack(alignment: .leading, spacing: 6) {
                            kvRow("Model", client.snapshot?.client?.hello.model ?? "Disconnected")
                            kvRow("Serial", client.snapshot?.adb.targetSerial ?? "—")
                            kvRow("Reverse", client.snapshot?.adb.reverseActive == true ? "Active (\(client.snapshot?.adb.reverseRule ?? ""))" : "Inactive")
                            kvRow("Android", "API \(client.snapshot?.client?.hello.sdkInt ?? 0) • v\(client.snapshot?.client?.hello.appVersion ?? "—")")
                            kvRow("Display", "\(client.snapshot?.client?.hello.screenWidth ?? 0)×\(client.snapshot?.client?.hello.screenHeight ?? 0) @ \(client.snapshot?.client?.hello.densityDpi ?? 0) dpi")
                            kvRow("GPU", client.snapshot?.client?.hello.glesRenderer ?? "—")
                            if let ds = client.snapshot?.client?.deviceStatus {
                                kvRow("Battery", "\(ds.batteryPct)% • \(String(format: "%.1f°C", ds.batteryTempC))")
                                kvRow("Orientation", ds.orientation)
                            }
                        }
                        .padding(.top, 4)
                    }

                    GroupBox("USB RTT & Core Health") {
                        VStack(alignment: .leading, spacing: 6) {
                            kvRow("Core Version", "v\(client.snapshot?.coreVersion ?? "—")")
                            kvRow("Auth Token", client.authTokenLoaded ? "Loaded (.studio-token)" : "Missing")
                            kvRow("RTT Samples", "\(client.snapshot?.rtt.samples ?? 0)")
                            kvRow("RTT Min / p50", String(format: "%.2f / %.2f ms", client.snapshot?.rtt.minMs ?? 0, client.snapshot?.rtt.p50Ms ?? 0))
                            kvRow("RTT p95 / Avg", String(format: "%.2f / %.2f ms", client.snapshot?.rtt.p95Ms ?? 0, client.snapshot?.rtt.avgMs ?? 0))
                            kvRow("Dropped Tel.", "\(client.snapshot?.droppedTelemetry ?? 0)")
                            HStack {
                                Button("Force Landscape") { Task { await client.setOrientation("landscape") } }
                                Button("Force Portrait") { Task { await client.setOrientation("portrait") } }
                                Button("Auto") { Task { await client.setOrientation("auto") } }
                            }
                            .padding(.top, 4)
                        }
                        .padding(.top, 4)
                    }
                }

                GroupBox("Live Device Screenshot vs Preview (On-Demand Only)") {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Button {
                                Task { await client.captureDeviceScreenshot() }
                            } label: {
                                Label("Capture Device Screenshot", systemImage: "camera.viewfinder")
                            }
                            .buttonStyle(.borderedProminent)
                            if let ts = client.screenshotTimestamp {
                                Text("Captured at \(ts.formatted(date: .omitted, time: .standard))")
                                    .font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button("Send Invalid Config Test") {
                                Task { await client.sendInvalidConfigTest() }
                            }
                        }

                        if let img = client.deviceScreenshot {
                            Image(nsImage: img)
                                .resizable()
                                .aspectRatio(contentMode: .fit)
                                .frame(maxHeight: 360)
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.primary.opacity(0.15)))
                        } else {
                            Text("Click Capture Device Screenshot to inspect the live Vivo 1609 display (no polling).")
                                .font(.caption).foregroundStyle(.secondary)
                                .padding(.vertical, 20)
                        }
                    }
                    .padding(.top, 4)
                }
            }
            .padding(18)
        }
    }

    private func kvRow(_ k: String, _ v: String) -> some View {
        HStack {
            Text(k).font(.caption).foregroundStyle(.secondary)
            Spacer()
            Text(v).font(.caption.monospaced())
        }
    }
}

// MARK: - System Monitoring & Capability Registry

struct SystemMonitoringView: View {
    @ObservedObject var client: CoreClient

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("System Monitoring & Capabilities").font(.title2.bold())
                if let m = client.metrics {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 180), spacing: 10)], spacing: 10) {
                        statCard("CPU", m.cpu.available ? String(format: "%.1f%%", m.cpu.totalPct) : "N/A", "\(m.cpu.perfCores)P + \(m.cpu.effCores)E")
                        statCard("Memory", m.memory.available ? String(format: "%.1f%%", m.memory.usedPct) : "N/A", m.memory.pressureLabel)
                        statCard("GPU", m.gpu.available ? "\(m.gpu.utilPct)%" : "N/A", m.gpu.source)
                        statCard("Thermal", m.thermal.sensorsAvailable ? String(format: "%.1f°C", m.thermal.selectedCelsius) : "N/A", m.thermal.selectedSensor)
                        statCard("Network ↓", m.network.available ? String(format: "%.1f KB/s", m.network.downBps / 1024) : "N/A", m.network.interface)
                        statCard("Storage", m.storage.capAvailable ? String(format: "%.0f%%", m.storage.usedPct) : "N/A", "APFS Data")
                    }

                    GroupBox("Capability Registry (\(m.capabilities.count))") {
                        ForEach(m.capabilities) { c in
                            HStack {
                                Text(c.name).font(.caption.weight(.medium))
                                Spacer()
                                Text(c.source).font(.caption2.monospaced()).foregroundStyle(.secondary)
                                Text(c.availability.uppercased())
                                    .font(.caption2.bold())
                                    .foregroundStyle(c.availability == "available" ? .green : .orange)
                                    .frame(width: 110, alignment: .trailing)
                            }
                            .padding(.vertical, 2)
                        }
                    }
                } else {
                    Text("Waiting for DockPanel Core telemetry…").foregroundStyle(.secondary)
                }
            }
            .padding(18)
        }
    }

    private func statCard(_ title: String, _ val: String, _ sub: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title.uppercased()).font(.caption2.bold()).foregroundStyle(.secondary)
            Text(val).font(.title2.bold().monospacedDigit())
            Text(sub).font(.caption2.monospaced()).foregroundStyle(.secondary)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(nsColor: .controlBackgroundColor), in: RoundedRectangle(cornerRadius: 10))
    }
}

// MARK: - Protocol Log

struct ProtocolLogView: View {
    @ObservedObject var client: CoreClient

    var body: some View {
        List((client.snapshot?.events ?? []).reversed()) { ev in
            HStack(spacing: 10) {
                Text(ev.dir.uppercased())
                    .font(.caption2.bold().monospaced())
                    .foregroundStyle(ev.dir == "in" ? .green : (ev.dir == "out" ? .blue : .orange))
                    .frame(width: 36, alignment: .leading)
                Text(ev.type).font(.caption.monospaced().weight(.semibold)).frame(width: 130, alignment: .leading)
                Text(ev.summary).font(.caption).lineLimit(1)
            }
        }
    }
}
