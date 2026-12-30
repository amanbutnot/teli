import SwiftUI

enum SidebarSection: String, CaseIterable, Identifiable {
    case overview = "Connection"
    case device = "Device Diagnostics"
    case logs = "Protocol Log"

    var id: String { rawValue }

    var symbol: String {
        switch self {
        case .overview: return "cable.connector"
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
