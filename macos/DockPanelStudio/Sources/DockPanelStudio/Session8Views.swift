import SwiftUI
import AppKit
import CoreGraphics
import ApplicationServices

// MARK: - Display Manager (Session 08C/08D)
struct DisplayStatsModel: Codable, Sendable {
    let listening: Bool
    let port: Int
    let clients: Int
    let mode: String
    let source: String
    let quality: String
    let framesSent: Int64
    let framesDropped: Int64
    let bytesSent: Int64
    let virtualDisplayBlocked: Bool
    let note: String
}

struct DisplayManagerView: View {
    @ObservedObject var client: CoreClient
    @StateObject private var engine = LiveDisplayEngine()
    @State private var stats: DisplayStatsModel?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("DockPanel Display — Live USB H.264").font(.title2.bold())
                        Text("ScreenCaptureKit + VideoToolbox → :8768/:8767 → Vivo 1609 OMX.MTK.VIDEO.DECODER.AVC")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Refresh") {
                        Task { await engine.refreshSources(); await refreshStats() }
                    }
                }

                // Live Permission Status
                GroupBox("macOS Permissions (Detected Inside DockPanel-Studio.app)") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Image(systemName: engine.screenRecOk ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                                .foregroundStyle(engine.screenRecOk ? .green : .orange)
                            Text("Screen & System Audio Recording: \(engine.screenRecOk ? "GRANTED" : "Not granted")")
                            Spacer()
                            if !engine.screenRecOk {
                                Button("Request & Open") { engine.requestScreenRecording() }
                                    .buttonStyle(.borderedProminent)
                                Button("Reveal App") { engine.revealAppInFinder() }
                            }
                        }
                        HStack {
                            Image(systemName: engine.axOk ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                                .foregroundStyle(engine.axOk ? .green : .orange)
                            Text("Accessibility (Touch & Shortcuts): \(engine.axOk ? "GRANTED" : "Not granted")")
                            Spacer()
                            if !engine.axOk {
                                Button("Request & Open") { engine.requestAccessibility() }
                                    .buttonStyle(.borderedProminent)
                                Button("Reveal App") { engine.revealAppInFinder() }
                            }
                        }
                    }.padding(6)
                }

                // Mode A: Virtual Extended Display (live in-app probe!)
                GroupBox("Mode A — Virtual Extended Display (1280×720)") {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(engine.virtualStatus).font(.subheadline.bold())
                                .foregroundStyle(engine.virtualDisplayActive ? .green : .secondary)
                            Text("Tests CGVirtualDisplay inside DockPanel-Studio.app so WindowServer sees the app bundle identity.")
                                .font(.caption).foregroundStyle(.secondary)
                        }
                        Spacer()
                        if engine.virtualDisplayID == nil {
                            Button("Create Virtual Display") { engine.createVirtualDisplay() }
                        } else {
                            Button("Remove Virtual Display") { engine.removeVirtualDisplay() }
                        }
                    }.padding(6)
                }

                // Live Streaming Control
                GroupBox("Live Stream to Vivo 1609 (:8767)") {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Picker("Source", selection: $engine.selectedSourceID) {
                                ForEach(engine.sources) { s in
                                    Text(s.title).tag(s.id)
                                }
                            }.frame(maxWidth: 380)
                            Picker("Quality", selection: $engine.quality) {
                                Text("Eco (480p24)").tag("eco")
                                Text("Balanced (720p30)").tag("balanced")
                                Text("High (720p60)").tag("high")
                            }.frame(maxWidth: 180)
                            Spacer()
                            if engine.streaming {
                                Button("Stop Streaming") { engine.stopStreaming() }
                                    .tint(.red).buttonStyle(.borderedProminent)
                            } else {
                                Button("Start Streaming") {
                                    Task { await engine.startStreaming(); await refreshStats() }
                                }.buttonStyle(.borderedProminent).disabled(!engine.screenRecOk)
                            }
                        }
                        Text(engine.statusText).font(.caption.monospaced()).foregroundStyle(engine.streaming ? .green : .secondary)
                        HStack(spacing: 18) {
                            Text(String(format: "Encode: %.1f FPS", engine.measuredFps)).font(.caption.monospaced())
                            Text(String(format: "Bitrate: %.0f kbps", engine.kbps)).font(.caption.monospaced())
                            Text("Frames: \(engine.encodedFrames)").font(.caption.monospaced())
                            if let st = stats {
                                Text("Relay clients: \(st.clients)").font(.caption.monospaced())
                                Text("Dropped: \(st.framesDropped)").font(.caption.monospaced())
                            }
                        }.foregroundStyle(.secondary)
                    }.padding(6)
                }
            }.padding(18)
        }
        .task {
            await engine.refreshSources()
            await refreshStats()
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_500_000_000)
                let wasScreen = engine.screenRecOk
                engine.refreshPermissions()
                if !wasScreen && engine.screenRecOk {
                    await engine.refreshSources()
                }
            }
        }
    }

    private func refreshStats() async {
        guard let url = URL(string: "http://127.0.0.1:8766/api/display") else { return }
        if let (d, _) = try? await URLSession.shared.data(from: url),
           let decoded = try? JSONDecoder().decode(DisplayStatsModel.self, from: d) {
            stats = decoded
        }
    }
}

// MARK: - Utilities & Media (Session 08B)
struct UtilitiesModel: Codable, Sendable {
    let focus: FocusModel
    let notes: [NoteModel]
    let reminders: [ReminderModel]
    let weather: WeatherModel
}

struct FocusModel: Codable, Sendable {
    let mode: String
    let running: Bool
    let remainingSec: Int
    let sessionsToday: Int
}

struct NoteModel: Codable, Sendable, Identifiable {
    let id: String
    let title: String
    let body: String
    let pinned: Bool
}

struct ReminderModel: Codable, Sendable, Identifiable {
    let id: String
    let title: String
    let done: Bool
}

struct WeatherModel: Codable, Sendable {
    let available: Bool
    let city: String
    let tempC: Double
    let condition: String
    let error: String?
}

struct MediaModel: Codable, Sendable {
    let available: Bool
    let provider: String
    let permissionRequired: Bool
    let playing: Bool
    let title: String
    let artist: String
    let album: String
    let error: String?
}

struct UtilitiesStudioView: View {
    @ObservedObject var client: CoreClient
    @State private var util: UtilitiesModel?
    @State private var media: MediaModel?
    @State private var newNoteTitle = ""
    @State private var newRemTitle = ""
    @State private var cityName = "Bengaluru"
    @State private var latStr = "12.9716"
    @State private var lonStr = "77.5946"

    private func tokenHeader(_ req: inout URLRequest) {
        if let tok = try? String(contentsOfFile: NSHomeDirectory() + "/Library/Application Support/DockPanel/.studio-token", encoding: .utf8) {
            req.setValue(tok.trimmingCharacters(in: .whitespacesAndNewlines), forHTTPHeaderField: "X-DockPanel-Token")
        }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    Text("Utilities & Media").font(.title2.bold())
                    Spacer()
                    Button("Refresh") { Task { await load() } }
                }

                GroupBox("Media Provider (Spotify / Apple Music)") {
                    VStack(alignment: .leading, spacing: 8) {
                        if let m = media, m.available {
                            Text("\(m.provider.uppercased()) — \(m.playing ? "Playing" : "Paused")").font(.caption.bold())
                            Text(m.title.isEmpty ? "No track" : "\(m.title) — \(m.artist)").font(.headline)
                        } else if media?.permissionRequired == true {
                            Text("Automation permission required for Spotify/Music metadata.").foregroundStyle(.orange)
                        } else {
                            Text("No running Spotify or Music player detected.").foregroundStyle(.secondary)
                        }
                        HStack {
                            Button("Prev") { Task { await mediaCmd("prev") } }
                            Button("Play / Pause") { Task { await mediaCmd("play_pause") } }.buttonStyle(.borderedProminent)
                            Button("Next") { Task { await mediaCmd("next") } }
                        }
                    }.padding(6)
                }

                GroupBox("Focus Pomodoro") {
                    HStack {
                        let rem = util?.focus.remainingSec ?? 1500
                        Text(String(format: "%02d:%02d", rem / 60, rem % 60)).font(.title.monospacedDigit().bold())
                        Text("Today: \(util?.focus.sessionsToday ?? 0)").foregroundStyle(.secondary)
                        Spacer()
                        Button(util?.focus.running == true ? "Pause" : "Start") {
                            Task { await postJSON("/api/utilities/focus", ["cmd": util?.focus.running == true ? "pause" : "start"]) }
                        }.buttonStyle(.borderedProminent)
                        Button("Reset") { Task { await postJSON("/api/utilities/focus", ["cmd": "reset"]) } }
                        Button("Skip") { Task { await postJSON("/api/utilities/focus", ["cmd": "skip"]) } }
                    }.padding(6)
                }

                GroupBox("Quick Notes") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            TextField("New note title…", text: $newNoteTitle)
                            Button("Add") {
                                guard !newNoteTitle.isEmpty else { return }
                                let t = newNoteTitle; newNoteTitle = ""
                                Task { await postJSON("/api/utilities/notes", ["title": t, "body": ""]) }
                            }
                        }
                        ForEach(util?.notes ?? []) { n in
                            HStack {
                                Text(n.title)
                                Spacer()
                                Button("Delete") { Task { await postJSON("/api/utilities/notes/delete", ["id": n.id]) } }
                            }
                        }
                    }.padding(6)
                }

                GroupBox("Reminders") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            TextField("New reminder…", text: $newRemTitle)
                            Button("Add") {
                                guard !newRemTitle.isEmpty else { return }
                                let t = newRemTitle; newRemTitle = ""
                                Task { await postJSON("/api/utilities/reminders", ["title": t, "done": false]) }
                            }
                        }
                        ForEach(util?.reminders ?? []) { r in
                            HStack {
                                Image(systemName: r.done ? "checkmark.circle.fill" : "circle")
                                Text(r.title)
                                Spacer()
                                Button("Delete") { Task { await postJSON("/api/utilities/reminders/delete", ["id": r.id]) } }
                            }
                        }
                    }.padding(6)
                }

                GroupBox("Weather (Open-Meteo, local cached)") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            TextField("City", text: $cityName).frame(maxWidth: 160)
                            TextField("Lat", text: $latStr).frame(maxWidth: 90)
                            TextField("Lon", text: $lonStr).frame(maxWidth: 90)
                            Button("Fetch") {
                                Task {
                                    await postJSON("/api/utilities/weather", [
                                        "city": cityName,
                                        "lat": Double(latStr) ?? 0,
                                        "lon": Double(lonStr) ?? 0
                                    ])
                                }
                            }
                        }
                        if let w = util?.weather, w.available {
                            Text(String(format: "%@: %.1f°C • %@", w.city, w.tempC, w.condition)).font(.headline)
                        } else {
                            Text(util?.weather.error ?? "Location not configured").font(.caption).foregroundStyle(.secondary)
                        }
                    }.padding(6)
                }
            }.padding(18)
        }
        .task { await load() }
    }

    private func load() async {
        if let u = URL(string: "http://127.0.0.1:8766/api/utilities"),
           let (d, _) = try? await URLSession.shared.data(from: u),
           let dec = try? JSONDecoder().decode(UtilitiesModel.self, from: d) {
            util = dec
        }
        if let u = URL(string: "http://127.0.0.1:8766/api/media"),
           let (d, _) = try? await URLSession.shared.data(from: u),
           let dec = try? JSONDecoder().decode(MediaModel.self, from: d) {
            media = dec
        }
    }

    private func postJSON(_ path: String, _ obj: [String: Any]) async {
        guard let url = URL(string: "http://127.0.0.1:8766" + path) else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        tokenHeader(&req)
        req.httpBody = try? JSONSerialization.data(withJSONObject: obj)
        _ = try? await URLSession.shared.data(for: req)
        await load()
    }

    private func mediaCmd(_ cmd: String) async {
        await postJSON("/api/media/cmd", ["cmd": cmd])
    }
}
