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
    @State private var stats: DisplayStatsModel?
    @State private var selectedQuality = "balanced"
    @State private var selectedMode = "mirror"
    @State private var screenRecOk = CGPreflightScreenCaptureAccess()
    @State private var axOk = AXIsProcessTrusted()

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("DockPanel Display").font(.title2.bold())
                        Text("ScreenCaptureKit + VideoToolbox H.264 (:8767) → Vivo 1609 OMX.MTK.VIDEO.DECODER.AVC")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Refresh") { Task { await refresh() } }
                }

                // Permission Wizard Banner
                GroupBox("macOS Permissions") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Image(systemName: screenRecOk ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                                .foregroundStyle(screenRecOk ? .green : .orange)
                            Text("Screen & System Audio Recording: \(screenRecOk ? "Granted" : "Required for Mirror / Window capture")")
                            Spacer()
                            if !screenRecOk {
                                Button("Open Settings") {
                                    if let u = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture") {
                                        NSWorkspace.shared.open(u)
                                    }
                                }
                            }
                        }
                        HStack {
                            Image(systemName: axOk ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                                .foregroundStyle(axOk ? .green : .orange)
                            Text("Accessibility: \(axOk ? "Granted" : "Required for Touch Input & Shortcuts")")
                            Spacer()
                            if !axOk {
                                Button("Open Settings") {
                                    if let u = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility") {
                                        NSWorkspace.shared.open(u)
                                    }
                                }
                            }
                        }
                    }.padding(6)
                }

                // Virtual Display honest feasibility status
                GroupBox("Mode A — Extended Virtual Display (Status)") {
                    VStack(alignment: .leading, spacing: 6) {
                        Label("Blocked / OS-restricted on unsigned macOS 26.5.2 CLI", systemImage: "info.circle.fill")
                            .foregroundStyle(.orange).font(.subheadline.bold())
                        Text("Live probe confirmed CGVirtualDisplay classes exist and applySettings=1 allocates a displayID (1280×720), and CGConfigureDisplayOrigin succeeds at (3840,0), but WindowServer keeps isOnline=0 / isActive=0 (2 physical monitors unchanged). Screen Mirror & Dedicated Window modes proceed via public ScreenCaptureKit.")
                            .font(.caption).foregroundStyle(.secondary)
                    }.padding(6)
                }

                // Stream Control
                GroupBox("Binary H.264 Stream (:8767)") {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Picker("Mode", selection: $selectedMode) {
                                Text("Screen Mirror").tag("mirror")
                                Text("Dedicated Window").tag("window")
                            }.pickerStyle(.segmented).frame(maxWidth: 320)
                            Picker("Quality", selection: $selectedQuality) {
                                Text("Eco (480p)").tag("eco")
                                Text("Balanced (720p30)").tag("balanced")
                                Text("High (720p60*)").tag("high")
                            }.frame(maxWidth: 220)
                            Button("Apply") { Task { await setState(mode: selectedMode, quality: selectedQuality) } }
                                .buttonStyle(.borderedProminent)
                        }
                        if let st = stats {
                            HStack(spacing: 18) {
                                Text("Port: \(st.listening ? "LISTENING :\(st.port)" : "OFFLINE")").font(.caption.monospaced())
                                Text("Clients: \(st.clients)").font(.caption.monospaced())
                                Text("Sent: \(st.framesSent)").font(.caption.monospaced())
                                Text("Dropped: \(st.framesDropped)").font(.caption.monospaced())
                                Text(String(format: "%.1f KB", Double(st.bytesSent) / 1024.0)).font(.caption.monospaced())
                            }.foregroundStyle(.secondary)
                        }
                    }.padding(6)
                }
            }.padding(18)
        }
        .task { await refresh() }
    }

    private func refresh() async {
        screenRecOk = CGPreflightScreenCaptureAccess()
        axOk = AXIsProcessTrusted()
        guard let url = URL(string: "http://127.0.0.1:8766/api/display") else { return }
        if let (d, _) = try? await URLSession.shared.data(from: url),
           let decoded = try? JSONDecoder().decode(DisplayStatsModel.self, from: d) {
            stats = decoded
            selectedMode = decoded.mode == "idle" ? "mirror" : decoded.mode
            selectedQuality = decoded.quality
        }
    }

    private func setState(mode: String, quality: String) async {
        guard let url = URL(string: "http://127.0.0.1:8766/api/display/state") else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let tok = try? String(contentsOfFile: NSHomeDirectory() + "/Library/Application Support/DockPanel/.studio-token", encoding: .utf8) {
            req.setValue(tok.trimmingCharacters(in: .whitespacesAndNewlines), forHTTPHeaderField: "X-DockPanel-Token")
        }
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["mode": mode, "quality": quality, "source": "main"])
        _ = try? await URLSession.shared.data(for: req)
        await refresh()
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
