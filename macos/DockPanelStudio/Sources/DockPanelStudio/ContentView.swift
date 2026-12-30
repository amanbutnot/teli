import SwiftUI

enum SidebarSection: String, CaseIterable, Identifiable {
    case overview = "Connection"
    case monitoring = "System Monitoring"
    case controls = "Actions & Permissions"
    case config = "Dashboard Config"
    case device = "Device Diagnostics"
    case logs = "Protocol Log"

    var id: String { rawValue }

    var symbol: String {
        switch self {
        case .overview: return "cable.connector"
        case .monitoring: return "cpu"
        case .controls: return "command"
        case .config: return "slider.horizontal.3"
        case .device: return "iphone.gen1"
        case .logs: return "list.bullet.rectangle"
        }
    }
}

struct ContentView: View {
    @ObservedObject var client: CoreClient
    @State private var selection: SidebarSection = .overview
    @State private var messageText: String = "Hello from Mac mini M4"

    var body: some View {
        NavigationSplitView {
            List(SidebarSection.allCases, selection: $selection) { section in
                Label(section.rawValue, systemImage: section.symbol)
                    .tag(section)
            }
            .navigationSplitViewColumnWidth(min: 190, ideal: 215, max: 260)
            .safeAreaInset(edge: .bottom) {
                VStack(alignment: .leading, spacing: 6) {
                    Divider()
                    HStack(spacing: 8) {
                        Circle()
                            .fill(statusDotColor)
                            .frame(width: 8, height: 8)
                        Text(statusSummaryText)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.horizontal, 12)
                    .padding(.bottom, 10)
                }
            }
        } detail: {
            Group {
                switch selection {
                case .overview:
                    overviewView
                case .monitoring:
                    monitoringView
                case .controls:
                    controlsView
                case .config:
                    configView
                case .device:
                    deviceDiagnosticsView
                case .logs:
                    logsView
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .padding(20)
        }
        .toolbar {
            ToolbarItemGroup(placement: .primaryAction) {
                Button {
                    Task { await client.setupADBReverse() }
                } label: {
                    Label("USB Forward", systemImage: "arrow.left.arrow.right")
                }
                .disabled(!client.coreReachable)

                Button {
                    Task { await client.launchAndroidApp() }
                } label: {
                    Label("Launch App", systemImage: "play.fill")
                }
                .disabled(!client.coreReachable)

                Button {
                    Task { await client.pingDevice() }
                } label: {
                    Label("Ping", systemImage: "waveform.path.ecg")
                }
                .disabled(!(client.snapshot?.connected ?? false))
            }
        }
        .task {
            client.start()
        }
    }

    private var statusDotColor: Color {
        if client.snapshot?.connected == true { return .green }
        if client.coreReachable { return .orange }
        return .red
    }

    private var statusSummaryText: String {
        if client.snapshot?.connected == true {
            return "Vivo USB Connected"
        }
        if client.coreReachable {
            return "Core Online • Waiting"
        }
        return "Core Offline"
    }

    private var overviewView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(alignment: .firstTextBaseline) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("DockPanel Studio")
                            .font(.title.bold())
                        Text("Session 1 — Hardware Validation & USB Link")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    if let snap = client.snapshot {
                        Text("Protocol v\(snap.protocolVersion) • Core v\(snap.coreVersion)")
                            .font(.caption.monospaced())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(.quaternary, in: Capsule())
                    }
                }

                if let err = client.lastError {
                    banner(err, color: .red, icon: "exclamationmark.triangle.fill")
                } else if let note = client.statusBanner {
                    banner(note, color: .green, icon: "checkmark.circle.fill")
                }

                if !client.coreReachable {
                    GroupBox("Background Service Offline") {
                        HStack {
                            Text("DockPanel Core is not currently running on 127.0.0.1:8766.")
                                .foregroundStyle(.secondary)
                            Spacer()
                            Button("Start DockPanel Core") {
                                client.startCoreProcessIfAvailable()
                            }
                            .buttonStyle(.borderedProminent)
                        }
                        .padding(8)
                    }
                }

                HStack(alignment: .top, spacing: 16) {
                    hostCard
                    linkCard
                }

                GroupBox("Bidirectional Test Message") {
                    HStack(spacing: 10) {
                        TextField("Message to display on Vivo", text: $messageText)
                            .textFieldStyle(.roundedBorder)
                        Button("Send to Vivo") {
                            let txt = messageText
                            Task { await client.sendNote(txt) }
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(!(client.snapshot?.connected ?? false))

                        Button("Ping Now") {
                            Task { await client.pingDevice() }
                        }
                        .disabled(!(client.snapshot?.connected ?? false))
                    }
                    .padding(8)
                }

                GroupBox("USB ADB Status (Serial-Scoped)") {
                    VStack(alignment: .leading, spacing: 8) {
                        if let adb = client.snapshot?.adb {
                            LabeledContent("Target Serial", value: adb.targetSerial.isEmpty ? "None" : adb.targetSerial)
                            LabeledContent("Target Model", value: adb.targetModel.isEmpty ? "—" : adb.targetModel)
                            LabeledContent("Device State", value: adb.state)
                            LabeledContent("Reverse Rule", value: adb.reverseActive ? "Active (\(adb.reverseRule))" : "Inactive")
                            if let lastErr = adb.lastError, !lastErr.isEmpty {
                                Text(lastErr)
                                    .font(.caption)
                                    .foregroundStyle(.orange)
                            }
                            HStack(spacing: 10) {
                                Button("Re-apply ADB Reverse") {
                                    Task { await client.setupADBReverse() }
                                }
                                Button("Launch DockPanel on Device") {
                                    Task { await client.launchAndroidApp() }
                                }
                                Spacer()
                                Button("Stop Core Service", role: .destructive) {
                                    Task { await client.shutdownCore() }
                                }
                            }
                            .padding(.top, 4)
                        } else {
                            Text("Waiting for DockPanel Core…")
                                .foregroundStyle(.secondary)
                        }
                    }
                    .padding(8)
                }
            }
        }
    }

    private var hostCard: some View {
        GroupBox("Mac Host (Apple Silicon)") {
            VStack(alignment: .leading, spacing: 6) {
                LabeledContent("Host Name", value: client.snapshot?.host.hostName ?? client.macProfile.hostName)
                LabeledContent("Model", value: client.snapshot?.host.hostModel ?? client.macProfile.modelIdentifier)
                LabeledContent("macOS", value: client.snapshot?.host.hostOS ?? client.macProfile.osVersion)
                let cpus = client.snapshot?.host.cpuCount ?? client.macProfile.activeProcessorCount
                let p = client.snapshot?.host.perfCores ?? client.macProfile.perfCores
                let e = client.snapshot?.host.effCores ?? client.macProfile.effCores
                LabeledContent("CPU Cores", value: "\(cpus) (\(p)P + \(e)E)")
                let memBytes = client.snapshot?.host.memTotalBytes ?? client.macProfile.totalMemoryBytes
                LabeledContent("Unified Memory", value: "\(memBytes / (1024 * 1024 * 1024)) GB")
            }
            .padding(8)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var linkCard: some View {
        GroupBox("USB WebSocket & RTT Latency") {
            VStack(alignment: .leading, spacing: 6) {
                let rtt = client.snapshot?.rtt
                LabeledContent("Connection", value: (client.snapshot?.connected ?? false) ? "Connected" : "Waiting")
                LabeledContent("Last RTT", value: (rtt?.samples ?? 0) > 0 ? String(format: "%.2f ms", rtt!.lastMs) : "—")
                LabeledContent("Min / Avg / Max", value: (rtt?.samples ?? 0) > 0 ? String(format: "%.2f / %.2f / %.2f ms", rtt!.minMs, rtt!.avgMs, rtt!.maxMs) : "—")
                LabeledContent("Samples", value: "\(rtt?.samples ?? 0)")
                LabeledContent("Deduped Actions", value: "\(client.snapshot?.dedupedActions ?? 0)")
                LabeledContent("Dropped Telemetry", value: "\(client.snapshot?.droppedTelemetry ?? 0)")
            }
            .padding(8)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var controlsView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Actions, Touchpad & Permissions")
                    .font(.title2.bold())
                Text("Registered Mac actions executed strictly by ID via native Core Audio, NSWorkspace, and CGEvent APIs.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)

                GroupBox("macOS Permissions") {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Accessibility permission is required for keyboard shortcuts, media keys, and Touchpad pointer/scroll control. Basic monitoring & Core Audio volume work without it.")
                            .font(.callout)
                            .foregroundStyle(.secondary)
                        HStack {
                            Button("Open Accessibility Settings") {
                                Task { await client.openAccessibilitySettings() }
                            }
                            .buttonStyle(.borderedProminent)
                            Spacer()
                            if let tp = client.snapshot?.touchpad {
                                Text("Touchpad events: \(tp.eventsReceived) • last: \(tp.lastProcUs)µs • perm errs: \(tp.permErrors)")
                                    .font(.caption.monospaced())
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    .padding(8)
                }

                GroupBox("Quick Test Controls") {
                    HStack(spacing: 10) {
                        Button("Volume 50%") {
                            Task { await client.runAction("audio.set_volume", params: ["value": "50"]) }
                        }
                        Button("Toggle Mute") {
                            Task { await client.runAction("audio.toggle_mute") }
                        }
                        Button("Launch Terminal") {
                            Task { await client.runAction("app.terminal") }
                        }
                        Button("Ping Mac") {
                            Task { await client.runAction("dockpanel.test.ping_mac") }
                        }
                    }
                    .padding(8)
                }

                if let rtt = client.snapshot?.rtt, rtt.samples > 0 {
                    GroupBox("USB RTT Latency Percentiles") {
                        VStack(alignment: .leading, spacing: 4) {
                            LabeledContent("Min / p50 / Avg", value: String(format: "%.2f / %.2f / %.2f ms", rtt.minMs, rtt.p50Ms ?? rtt.avgMs, rtt.avgMs))
                            LabeledContent("p95 / p99 / Max", value: String(format: "%.2f / %.2f / %.2f ms", rtt.p95Ms ?? rtt.maxMs, rtt.p99Ms ?? rtt.maxMs, rtt.maxMs))
                            LabeledContent("Samples", value: "\(rtt.samples)")
                        }
                        .padding(8)
                    }
                }
            }
        }
    }

    private var monitoringView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("System Monitoring & Capabilities")
                    .font(.title2.bold())
                Text("Unprivileged native Mach, IOKit, sysctl, libproc, getifaddrs, and IOHID collectors running inside DockPanel Core.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)

                if let m = client.metrics {
                    HStack(alignment: .top, spacing: 14) {
                        GroupBox("Live Summary") {
                            VStack(alignment: .leading, spacing: 5) {
                                LabeledContent("CPU", value: m.cpu.available ? String(format: "%.1f%% (%dP+%dE)", m.cpu.totalPct, m.cpu.perfCores, m.cpu.effCores) : "Initializing")
                                LabeledContent("Memory", value: String(format: "%.1f / %.1f GB (%@)", Double(m.memory.usedBytes)/1e9, Double(m.memory.totalBytes)/1e9, m.memory.pressureLabel))
                                LabeledContent("GPU", value: m.gpu.available ? "\(m.gpu.utilPct)% (R:\(m.gpu.rendererPct)% T:\(m.gpu.tilerPct)%)" : "Unavailable/Disabled")
                                LabeledContent("Thermal", value: m.thermal.sensorsAvailable ? String(format: "%@ %.1f°C (%@)", m.thermal.selectedSensor, m.thermal.selectedCelsius, m.thermal.pressureLabel) : m.thermal.pressureLabel)
                                LabeledContent("Network (\(m.network.interface))", value: String(format: "↓%.0f KB/s  ↑%.0f KB/s", m.network.downBps/1024, m.network.upBps/1024))
                                LabeledContent("SSD (APFS)", value: String(format: "%.0f / %.0f GB (%.0f%%)", Double(m.storage.usedBytes)/1073741824, Double(m.storage.totalBytes)/1073741824, m.storage.usedPct))
                            }
                            .padding(8)
                        }

                        GroupBox("Collector Controls") {
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    Text("Profile:")
                                    ForEach(["eco", "balanced", "high"], id: \.self) { prof in
                                        selectableButton(prof.capitalized, active: m.settings.profile == prof) {
                                            var s = m.settings; s.profile = prof
                                            Task { await client.updateMetricsSettings(s) }
                                        }
                                    }
                                }
                                HStack {
                                    Button(m.settings.gpuEnabled ? "GPU Collector: ON" : "GPU Collector: OFF") {
                                        var s = m.settings; s.gpuEnabled.toggle()
                                        Task { await client.updateMetricsSettings(s) }
                                    }
                                    Button(m.settings.tempSensorsEnabled ? "IOHID Temp Sensors: ON" : "IOHID Temp Sensors: OFF") {
                                        var s = m.settings; s.tempSensorsEnabled.toggle()
                                        Task { await client.updateMetricsSettings(s) }
                                    }
                                }
                            }
                            .padding(8)
                        }
                    }

                    GroupBox("Capability Registry (\(m.capabilities.count) Metrics)") {
                        VStack(alignment: .leading, spacing: 6) {
                            ForEach(m.capabilities) { cap in
                                HStack(alignment: .top, spacing: 8) {
                                    Text(cap.availability.uppercased())
                                        .font(.caption2.monospaced().bold())
                                        .padding(.horizontal, 6)
                                        .padding(.vertical, 2)
                                        .background(capColor(cap.availability).opacity(0.18), in: RoundedRectangle(cornerRadius: 4))
                                        .foregroundStyle(capColor(cap.availability))
                                        .frame(width: 118, alignment: .leading)
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text("\(cap.name)  [\(cap.id)]")
                                            .font(.caption.bold())
                                        Text("\(cap.source) • \(cap.reliability) • perm: \(cap.permission)")
                                            .font(.caption2.monospaced())
                                            .foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    if cap.intervalMs > 0 {
                                        Text("\(cap.intervalMs)ms")
                                            .font(.caption2.monospaced())
                                            .foregroundStyle(.secondary)
                                    }
                                }
                                Divider()
                            }
                        }
                        .padding(8)
                    }
                } else {
                    ContentUnavailableView("Waiting for Metrics", systemImage: "cpu", description: Text("Ensure DockPanel Core v0.3.0 is running."))
                }
            }
        }
    }

    private func capColor(_ avail: String) -> Color {
        switch avail {
        case "available": return .green
        case "permission_required", "disabled": return .orange
        default: return .red
        }
    }

    private var configView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Live Dashboard Configuration")
                    .font(.title2.bold())
                Text("Session 2 foundation controls — full drag-and-drop Studio editor arrives in Session 5.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)

                if let dash = client.snapshot?.dashboard {
                    GroupBox("Theme (Live Sync)") {
                        HStack(spacing: 12) {
                            selectableButton("Expressive Dark", active: dash.activeThemeId == "expressive_dark") {
                                Task { await client.setTheme("expressive_dark") }
                            }
                            selectableButton("Monochrome", active: dash.activeThemeId == "monochrome") {
                                Task { await client.setTheme("monochrome") }
                            }
                            Spacer()
                            Text("rev \(dash.revision)")
                                .font(.caption.monospaced())
                                .foregroundStyle(.secondary)
                        }
                        .padding(8)
                    }

                    GroupBox("Active Page") {
                        HStack(spacing: 8) {
                            ForEach(["system", "controls", "media", "focus", "touchpad", "diagnostics"], id: \.self) { pid in
                                selectableButton(pid.capitalized, active: dash.activePageId == pid) {
                                    Task { await client.setPage(pid) }
                                }
                            }
                        }
                        .padding(8)
                    }

                    GroupBox("Orientation Mode") {
                        HStack(spacing: 10) {
                            ForEach(["auto", "landscape", "portrait"], id: \.self) { mode in
                                selectableButton(mode.capitalized, active: dash.orientationMode == mode) {
                                    Task { await client.setOrientation(mode) }
                                }
                            }
                            Spacer()
                            Text("Separate saved layouts per orientation")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        .padding(8)
                    }

                    GroupBox("Behavior & Dev Options") {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack(spacing: 12) {
                                Button(dash.hapticsEnabled ? "Haptics: ON" : "Haptics: OFF") {
                                    Task { await client.setOption(["hapticsEnabled": !dash.hapticsEnabled], label: "haptics") }
                                }
                                Button(dash.reducedMotion ? "Calm Motion: ON" : "Calm Motion: OFF") {
                                    Task { await client.setOption(["reducedMotion": !dash.reducedMotion], label: "reducedMotion") }
                                }
                                Button(dash.previewSampleData ? "Dev Preview Data: ON" : "Dev Preview Data: OFF") {
                                    Task { await client.setOption(["previewSampleData": !dash.previewSampleData], label: "previewSampleData") }
                                }
                                Button(dash.nav.compact ? "Compact Nav: ON" : "Compact Nav: OFF") {
                                    Task { await client.setOption(["compactNav": !dash.nav.compact], label: "compactNav") }
                                }
                                Button(dash.perf.showDebugOverlay ? "Perf Overlay: ON" : "Perf Overlay: OFF") {
                                    Task { await client.setOption(["showDebugOverlay": !dash.perf.showDebugOverlay], label: "showDebugOverlay") }
                                }
                            }
                            HStack(spacing: 10) {
                                Button("Test Invalid Config (Rollback)") {
                                    Task { await client.sendInvalidConfigTest() }
                                }
                                .disabled(!(client.snapshot?.connected ?? false))

                                Button("Reset Default Config") {
                                    Task { await client.resetConfig() }
                                }
                            }
                        }
                        .padding(8)
                    }

                    if let ack = client.snapshot?.lastConfigAck {
                        GroupBox("Last Config Acknowledgment") {
                            VStack(alignment: .leading, spacing: 4) {
                                LabeledContent("Revision", value: "\(ack.revision)")
                                LabeledContent("Status", value: ack.ok ? "Applied (\(ack.applyMs) ms)" : "Rejected — Rolled Back")
                                if let err = ack.error, !err.isEmpty {
                                    Text(err).font(.caption.monospaced()).foregroundStyle(.orange)
                                }
                            }
                            .padding(8)
                        }
                    }
                } else {
                    ContentUnavailableView("Core Offline", systemImage: "slider.horizontal.3", description: Text("Start DockPanel Core to manage live configuration."))
                }
            }
        }
    }

    private var deviceDiagnosticsView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Device Diagnostics")
                    .font(.title2.bold())

                if let c = client.snapshot?.client {
                    GroupBox("Connected Client Capabilities") {
                        VStack(alignment: .leading, spacing: 6) {
                            LabeledContent("Model", value: "\(c.hello.manufacturer) \(c.hello.model)")
                            LabeledContent("Android / API", value: "Android \(c.hello.androidVersion) (API \(c.hello.sdkInt))")
                            LabeledContent("Primary ABI", value: c.hello.abi)
                            LabeledContent("Resolution", value: "\(c.hello.screenWidth)×\(c.hello.screenHeight) px @ \(c.hello.densityDpi) dpi")
                            LabeledContent("GPU Renderer", value: c.hello.glesRenderer)
                            LabeledContent("GLES Version", value: c.hello.glesVersion)
                            LabeledContent("App Version", value: c.hello.appVersion)
                            LabeledContent("Session ID", value: String(c.sessionId.prefix(16)))
                        }
                        .padding(8)
                    }

                    GroupBox("Live Device Telemetry") {
                        VStack(alignment: .leading, spacing: 6) {
                            let d = c.deviceStatus
                            LabeledContent("Battery", value: d.batteryPct >= 0 ? "\(d.batteryPct)% (\(d.charging ? "Charging" : "Discharging"))" : "Unavailable")
                            LabeledContent("Battery Temp", value: String(format: "%.1f °C", d.batteryTempC))
                            LabeledContent("Voltage", value: "\(d.batteryVoltageMv) mV")
                            LabeledContent("App Memory (PSS)", value: String(format: "%.2f MB", d.appMemMb))
                            LabeledContent("Orientation", value: d.orientation)
                            LabeledContent("Measured Redraw FPS", value: String(format: "%.1f fps", d.renderFps))
                            LabeledContent("Device Uptime", value: "\(d.uptimeSec / 3600)h \((d.uptimeSec % 3600) / 60)m")
                        }
                        .padding(8)
                    }
                } else {
                    ContentUnavailableView(
                        "No Device Connected",
                        systemImage: "cable.connector.slash",
                        description: Text("Connect the Vivo 1609 over USB and open DockPanel on the phone.")
                    )
                }

                if let visible = client.snapshot?.adb.devicesVisible, !visible.isEmpty {
                    GroupBox("Visible ADB Devices (Only Target USB Device Is Touched)") {
                        VStack(alignment: .leading, spacing: 6) {
                            ForEach(visible) { d in
                                HStack {
                                    Text(d.serial)
                                        .font(.caption.monospaced())
                                    Spacer()
                                    Text("\(d.model) • \(d.isUsb ? "USB" : "Wireless") • \(d.state)")
                                        .font(.caption)
                                        .foregroundStyle(d.serial == client.snapshot?.adb.targetSerial ? .green : .secondary)
                                }
                            }
                        }
                        .padding(8)
                    }
                }
            }
        }
    }

    private var logsView: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Live Protocol & ADB Event Log")
                .font(.title2.bold())

            List((client.snapshot?.events ?? []).reversed()) { ev in
                HStack(alignment: .top, spacing: 10) {
                    Text(ev.dir.uppercased())
                        .font(.caption2.monospaced().bold())
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(dirColor(ev.dir).opacity(0.18), in: RoundedRectangle(cornerRadius: 4))
                        .foregroundStyle(dirColor(ev.dir))
                        .frame(width: 44)
                    Text(ev.type)
                        .font(.caption.monospaced())
                        .foregroundStyle(.secondary)
                        .frame(width: 130, alignment: .leading)
                    Text(ev.summary)
                        .font(.caption.monospaced())
                        .textSelection(.enabled)
                }
            }
            .listStyle(.inset)
        }
    }

    private func dirColor(_ dir: String) -> Color {
        switch dir {
        case "in": return .blue
        case "out": return .green
        default: return .orange
        }
    }

    @ViewBuilder
    private func selectableButton(_ title: String, active: Bool, action: @escaping () -> Void) -> some View {
        if active {
            Button(title, action: action).buttonStyle(.borderedProminent)
        } else {
            Button(title, action: action).buttonStyle(.bordered)
        }
    }

    private func banner(_ text: String, color: Color, icon: String) -> some View {
        HStack(spacing: 8) {
            Image(systemName: icon)
                .foregroundStyle(color)
            Text(text)
                .font(.callout)
            Spacer()
        }
        .padding(10)
        .background(color.opacity(0.12), in: RoundedRectangle(cornerRadius: 8))
    }
}
