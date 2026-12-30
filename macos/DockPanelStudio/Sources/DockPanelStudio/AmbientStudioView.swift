import SwiftUI

struct AmbientCatalogResponse: Codable, Sendable {
    let catalog: [ScreensaverSpecModel]
    let config: AmbientConfigModel
    let state: AmbientStateModel
}

struct ScreensaverSpecModel: Codable, Sendable, Identifiable {
    let id: String
    let name: String
    let category: String
    let renderer: String
    let group: String?
    let description: String
    let variants: [String]
    let interactive: Bool
}

struct AmbientConfigModel: Codable, Sendable {
    var activeId: String
    var activeVariant: String
    var qualityProfile: String
    var idleEnabled: Bool
    var idleTimeoutSec: Int
    var activationMode: String
    var overlayMode: String
    var playlistMode: String
    var playlistIds: [String]
    var playlistIntervalSec: Int
    var nightDimEnabled: Bool
    var nightBrightness: Double
    var customGreeting: String
    var genArtSeed: Int
    var exitOnTap: Bool
    var thermalWarnC: Double
    var thermalLimitC: Double
    var favorites: [String]
}

struct AmbientStateModel: Codable, Sendable {
    let active: Bool
    let state: String
    let currentId: String
    let currentVariant: String
    let measuredFps: Double
    let frameTimeMs: Double
    let macIdleSec: Double
    let batteryTempC: Double
    let thermalGuard: Bool
}

struct AmbientStudioView: View {
    @ObservedObject var client: CoreClient
    @State private var catalog: [ScreensaverSpecModel] = []
    @State private var cfg: AmbientConfigModel?
    @State private var state: AmbientStateModel?
    @State private var filterCat = "All"

    private let categories = ["All", "Lightweight", "Moderate", "GPU"]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Ambient Display — 30 Screensavers").font(.title2.bold())
                        Text("16 Universal + 14 Theme-Signature screensavers (Canvas + OpenGL ES 2.0) with thermal guard & Mac idle readout")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    if let st = state {
                        Label(st.active ? "ACTIVE: \(st.currentId)" : "DASHBOARD", systemImage: st.active ? "sparkles" : "rectangle.on.rectangle")
                            .font(.caption.bold())
                            .foregroundStyle(st.active ? .cyan : .secondary)
                    }
                }

                // Playback bar
                HStack(spacing: 10) {
                    Button { Task { await stepSaver("prev") } } label: { Label("Prev", systemImage: "backward.fill") }
                    Button { Task { await startSaver(cfg?.activeId ?? "liquid_metal", variant: cfg?.activeVariant ?? "") } } label: {
                        Label("Start Screensaver", systemImage: "play.fill")
                    }
                    .buttonStyle(.borderedProminent)
                    Button { Task { await stopSaver() } } label: { Label("Return to Dashboard", systemImage: "stop.fill") }
                    Button { Task { await stepSaver("next") } } label: { Label("Next", systemImage: "forward.fill") }
                    Spacer()
                    if let st = state {
                        Text(String(format: "%.1f FPS • %.1f°C • Mac idle %.0fs", st.measuredFps, st.batteryTempC, st.macIdleSec))
                            .font(.caption.monospaced()).foregroundStyle(.secondary)
                    }
                }
                .padding(10)
                .background(Color(nsColor: .controlBackgroundColor), in: RoundedRectangle(cornerRadius: 10))

                // Filter
                Picker("Category", selection: $filterCat) {
                    ForEach(categories, id: \.self) { Text($0).tag($0) }
                }
                .pickerStyle(.segmented)
                .frame(width: 340)

                // Gallery of 16 screensavers
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 260), spacing: 12)], spacing: 12) {
                    ForEach(filtered) { s in
                        let isCur = state?.currentId == s.id && state?.active == true
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(s.name).font(.headline)
                                Spacer()
                                Text(s.renderer.uppercased())
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 6).padding(.vertical, 2)
                                    .background(s.renderer == "gles2" ? Color.purple.opacity(0.22) : Color.primary.opacity(0.08), in: Capsule())
                                    .foregroundStyle(s.renderer == "gles2" ? .purple : .secondary)
                            }
                            Text(s.description).font(.caption).foregroundStyle(.secondary).lineLimit(2)
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 5) {
                                    ForEach(s.variants, id: \.self) { v in
                                        Button(v.replacingOccurrences(of: "_", with: " ").capitalized) {
                                            Task { await startSaver(s.id, variant: v) }
                                        }
                                        .controlSize(.mini)
                                        .buttonStyle(.bordered)
                                    }
                                }
                            }
                            HStack {
                                Button(isCur ? "Playing" : "Preview on Vivo") {
                                    Task { await startSaver(s.id, variant: s.variants.first ?? "") }
                                }
                                .buttonStyle(.borderedProminent)
                                .controlSize(.small)
                                if s.interactive {
                                    Text("Interactive").font(.caption2).foregroundStyle(.orange)
                                }
                            }
                        }
                        .padding(12)
                        .background(Color(nsColor: .controlBackgroundColor), in: RoundedRectangle(cornerRadius: 10))
                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(isCur ? Color.cyan : Color.primary.opacity(0.08), lineWidth: isCur ? 2 : 1))
                    }
                }

                // Ambient settings
                if let binding = Binding($cfg) {
                    GroupBox("Ambient Settings, Overlay & Thermal Policy") {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack(spacing: 18) {
                                Toggle("Auto Idle Activation", isOn: binding.idleEnabled)
                                Stepper("Timeout: \(binding.wrappedValue.idleTimeoutSec)s", value: binding.idleTimeoutSec, in: 10...7200, step: 30)
                                Picker("Quality", selection: binding.qualityProfile) {
                                    Text("Eco").tag("eco")
                                    Text("Balanced").tag("balanced")
                                    Text("High").tag("high")
                                    Text("Auto").tag("auto")
                                }
                                .frame(width: 150)
                                Picker("Overlay", selection: binding.overlayMode) {
                                    Text("None").tag("none")
                                    Text("Clock").tag("clock")
                                    Text("Clock + CPU").tag("clock_cpu")
                                    Text("Clock + Temp").tag("clock_temp")
                                }
                                .frame(width: 170)
                            }
                            HStack(spacing: 18) {
                                TextField("Hello greeting", text: binding.customGreeting).textFieldStyle(.roundedBorder).frame(width: 160)
                                Stepper("GenArt Seed: \(binding.wrappedValue.genArtSeed)", value: binding.genArtSeed, in: 1...999)
                                Toggle("Night Dim", isOn: binding.nightDimEnabled)
                                Spacer()
                                Button("Save & Sync Ambient Config") { Task { await saveConfig() } }
                                    .buttonStyle(.borderedProminent)
                            }
                        }
                        .padding(.top, 4)
                    }
                }
            }
            .padding(18)
        }
        .task { await load() }
    }

    private var filtered: [ScreensaverSpecModel] {
        if filterCat == "All" { return catalog }
        return catalog.filter { $0.category == filterCat }
    }

    private func load() async {
        guard let data = try? await URLSession.shared.data(from: client.apiBaseURL.appendingPathComponent("api/screensavers")).0,
              let decoded = try? JSONDecoder().decode(AmbientCatalogResponse.self, from: data) else { return }
        catalog = decoded.catalog
        cfg = decoded.config
        state = decoded.state
    }

    private func post(_ path: String, _ obj: [String: Any]) async {
        guard let body = try? JSONSerialization.data(withJSONObject: obj) else { return }
        var req = URLRequest(url: client.apiBaseURL.appendingPathComponent(path))
        req.httpMethod = "POST"
        req.httpBody = body
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let tok = try? String(contentsOf: FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Library/Application Support/DockPanel/.studio-token"), encoding: .utf8) {
            req.setValue(tok.trimmingCharacters(in: .whitespacesAndNewlines), forHTTPHeaderField: "X-DockPanel-Token")
        }
        _ = try? await URLSession.shared.data(for: req)
        try? await Task.sleep(for: .milliseconds(250))
        await load()
    }

    private func startSaver(_ id: String, variant: String) async {
        await post("api/screensavers/start", ["id": id, "variant": variant, "overlay": cfg?.overlayMode ?? "none"])
    }
    private func stopSaver() async { await post("api/screensavers/stop", [:]) }
    private func stepSaver(_ dir: String) async { await post("api/screensavers/step", ["dir": dir]) }
    private func saveConfig() async {
        guard let cfg, let data = try? JSONEncoder().encode(cfg) else { return }
        var req = URLRequest(url: client.apiBaseURL.appendingPathComponent("api/screensavers/config"))
        req.httpMethod = "POST"; req.httpBody = data
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let tok = try? String(contentsOf: FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Library/Application Support/DockPanel/.studio-token"), encoding: .utf8) {
            req.setValue(tok.trimmingCharacters(in: .whitespacesAndNewlines), forHTTPHeaderField: "X-DockPanel-Token")
        }
        _ = try? await URLSession.shared.data(for: req)
        client.statusBanner = "Synced Ambient Display configuration"
        await load()
    }
}
