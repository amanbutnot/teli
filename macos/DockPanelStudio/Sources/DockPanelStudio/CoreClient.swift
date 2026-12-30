import Foundation
import NativeBridge

@MainActor
final class CoreClient: ObservableObject {
    @Published var snapshot: CoreSnapshot?
    @Published var metrics: MetricsFullSnapshot?
    @Published var coreReachable: Bool = false
    @Published var lastError: String?
    @Published var statusBanner: String?
    @Published var macProfile: MacHostProfile = .current()

    let apiBaseURL = URL(string: "http://127.0.0.1:8766")!
    private var pollTask: Task<Void, Never>?
    private var attemptedAutoStart = false

    func start() {
        guard pollTask == nil else { return }
        pollTask = Task { [weak self] in
            guard let self else { return }
            while !Task.isCancelled {
                await self.refresh()
                try? await Task.sleep(for: .seconds(1))
            }
        }
    }

    func stopPolling() {
        pollTask?.cancel()
        pollTask = nil
    }

    func refresh() async {
        do {
            var req = URLRequest(url: apiBaseURL.appendingPathComponent("api/status"))
            req.timeoutInterval = 1.5
            let (data, resp) = try await URLSession.shared.data(for: req)
            guard let http = resp as? HTTPURLResponse, http.statusCode == 200 else {
                coreReachable = false
                return
            }
            let decoded = try JSONDecoder().decode(CoreSnapshot.self, from: data)
            snapshot = decoded
            coreReachable = true
            lastError = nil
            if let mData = try? await URLSession.shared.data(from: apiBaseURL.appendingPathComponent("api/metrics")).0,
               let mDecoded = try? JSONDecoder().decode(MetricsFullSnapshot.self, from: mData) {
                metrics = mDecoded
            }
        } catch {
            coreReachable = false
            snapshot = nil
            if !attemptedAutoStart {
                attemptedAutoStart = true
                startCoreProcessIfAvailable()
            } else {
                lastError = "DockPanel Core not reachable on 127.0.0.1:8766"
            }
        }
    }

    func startCoreProcessIfAvailable() {
        let candidates = coreBinaryCandidates()
        guard let binary = candidates.first(where: { FileManager.default.isExecutableFile(atPath: $0.path) }) else {
            lastError = "dockpanel-core binary not found. Run ./scripts/build-core.sh."
            return
        }
        let process = Process()
        process.executableURL = binary
        process.standardOutput = FileHandle.nullDevice
        process.standardError = FileHandle.nullDevice
        do {
            try process.run()
            statusBanner = "Started DockPanel Core"
            lastError = nil
        } catch {
            lastError = "Failed to launch DockPanel Core: \(error.localizedDescription)"
        }
    }

    func pingDevice() async {
        await postAction(path: "api/ping", body: nil, successMessage: "Ping sent to device")
    }

    func sendNote(_ note: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["note": note])
        await postAction(path: "api/message", body: payload, successMessage: "Message sent to device")
    }

    func setupADBReverse() async {
        await postAction(path: "api/adb/setup", body: nil, successMessage: "Refreshed USB ADB reverse forwarding")
    }

    func launchAndroidApp() async {
        await postAction(path: "api/adb/launch", body: nil, successMessage: "Launched DockPanel on Vivo")
    }

    func setTheme(_ themeId: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["themeId": themeId])
        await postAction(path: "api/theme", body: payload, successMessage: "Synced theme: \(themeId)")
    }

    func setPage(_ pageId: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["pageId": pageId])
        await postAction(path: "api/page", body: payload, successMessage: "Switched page: \(pageId)")
    }

    func setOrientation(_ mode: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["mode": mode])
        await postAction(path: "api/orientation", body: payload, successMessage: "Orientation mode: \(mode)")
    }

    func setOption(_ dict: [String: Bool], label: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: dict)
        await postAction(path: "api/options", body: payload, successMessage: "Updated \(label)")
    }

    func resetConfig() async {
        await postAction(path: "api/config/reset", body: nil, successMessage: "Reset config to default")
    }

    func sendInvalidConfigTest() async {
        await postAction(path: "api/config/send-invalid", body: nil, successMessage: "Sent invalid config to test rollback")
    }

    func updateMetricsSettings(_ settings: CollectorSettingsModel) async {
        let data = try? JSONEncoder().encode(settings)
        await postAction(path: "api/metrics/settings", body: data, successMessage: "Updated collector settings")
    }

    func runAction(_ actionId: String, params: [String: String]? = nil) async {
        var obj: [String: Any] = ["actionId": actionId]
        if let params { obj["params"] = params }
        let data = try? JSONSerialization.data(withJSONObject: obj)
        await postAction(path: "api/actions/run", body: data, successMessage: "Executed \(actionId)")
    }

    func openAccessibilitySettings() async {
        await postAction(path: "api/permissions/open-accessibility", body: nil, successMessage: "Opened System Settings → Accessibility")
    }

    func shutdownCore() async {
        await postAction(path: "api/shutdown", body: nil, successMessage: "Requested DockPanel Core shutdown")
        attemptedAutoStart = true
        try? await Task.sleep(for: .milliseconds(300))
        await refresh()
    }

    private func postAction(path: String, body: Data?, successMessage: String) async {
        do {
            var req = URLRequest(url: apiBaseURL.appendingPathComponent(path))
            req.httpMethod = "POST"
            req.timeoutInterval = 6
            if let body {
                req.httpBody = body
                req.setValue("application/json", forHTTPHeaderField: "Content-Type")
            }
            let (data, resp) = try await URLSession.shared.data(for: req)
            if let http = resp as? HTTPURLResponse, http.statusCode >= 200 && http.statusCode < 300 {
                statusBanner = successMessage
                lastError = nil
            } else {
                let txt = String(data: data, encoding: .utf8) ?? "Request failed"
                lastError = txt
            }
            await refresh()
        } catch {
            lastError = error.localizedDescription
        }
    }

    private func coreBinaryCandidates() -> [URL] {
        var urls: [URL] = []
        if let resURL = Bundle.main.resourceURL {
            urls.append(resURL.appendingPathComponent("dockpanel-core"))
        }
        let execDir = URL(fileURLWithPath: CommandLine.arguments[0]).deletingLastPathComponent()
        urls.append(execDir.appendingPathComponent("dockpanel-core"))
        let cwd = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
        urls.append(cwd.appendingPathComponent("core/bin/dockpanel-core"))
        return urls
    }
}
