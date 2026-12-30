import Foundation
import AppKit
import NativeBridge

@MainActor
final class CoreClient: ObservableObject {
    @Published var snapshot: CoreSnapshot?
    @Published var metrics: MetricsFullSnapshot?
    @Published var profiles: [ProfileEntry] = []
    @Published var activeProfileId: String = ""
    @Published var assets: [AssetEntry] = []
    @Published var actionsList: [ActionDefModel] = []
    @Published var macrosList: [MacroDefModel] = []
    @Published var actionHistory: [ActionResultModel] = []
    @Published var controlState: ControlStateModel?
    @Published var deviceScreenshot: NSImage?
    @Published var screenshotTimestamp: Date?
    @Published var coreReachable: Bool = false
    @Published var lastError: String?
    @Published var statusBanner: String?
    @Published var macProfile: MacHostProfile = .current()
    @Published var authTokenLoaded: Bool = false

    let apiBaseURL = URL(string: "http://127.0.0.1:8766")!
    private var pollTask: Task<Void, Never>?
    private var attemptedAutoStart = false
    private var studioToken: String = ""

    private var tokenURL: URL {
        FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/Application Support/DockPanel/.studio-token")
    }

    func start() {
        reloadToken()
        guard pollTask == nil else { return }
        pollTask = Task { [weak self] in
            guard let self else { return }
            await self.refreshAllDetails()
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

    func reloadToken() {
        if let raw = try? String(contentsOf: tokenURL, encoding: .utf8) {
            let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            if !trimmed.isEmpty {
                studioToken = trimmed
                authTokenLoaded = true
                return
            }
        }
        authTokenLoaded = false
    }

    func refreshAllDetails() async {
        await refresh()
        await fetchProfiles()
        await fetchAssets()
        await fetchActions()
    }

    func refresh() async {
        if studioToken.isEmpty { reloadToken() }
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
            if let cs = decoded.controlState {
                controlState = cs
            }
            coreReachable = true
            lastError = nil
            if let mData = try? await URLSession.shared.data(from: apiBaseURL.appendingPathComponent("api/metrics")).0,
               let mDecoded = try? JSONDecoder().decode(MetricsFullSnapshot.self, from: mData) {
                metrics = mDecoded
            }
            if profiles.isEmpty {
                await fetchProfiles()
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

    // MARK: - Config Sync

    @discardableResult
    func applyConfig(_ config: DashboardConfig) async -> Bool {
        guard let data = try? JSONEncoder().encode(config) else {
            lastError = "Failed to encode dashboard config"
            return false
        }
        let ok = await postAction(path: "api/config", body: data, successMessage: "Applied rev \(config.revision) to device")
        return ok
    }

    func resetConfig() async {
        _ = await postAction(path: "api/config/reset", body: nil, successMessage: "Reset config to default")
    }

    func sendInvalidConfigTest() async {
        _ = await postAction(path: "api/config/send-invalid", body: nil, successMessage: "Sent invalid config to test rollback")
    }

    // MARK: - Profiles

    func fetchProfiles() async {
        guard let data = try? await URLSession.shared.data(from: apiBaseURL.appendingPathComponent("api/profiles")).0,
              let decoded = try? JSONDecoder().decode(ProfilesResponse.self, from: data) else { return }
        activeProfileId = decoded.activeId
        profiles = decoded.profiles
    }

    func upsertProfile(_ profile: ProfileEntry) async -> Bool {
        guard let data = try? JSONEncoder().encode(profile) else { return false }
        let ok = await postAction(path: "api/profiles", body: data, successMessage: "Saved profile \(profile.name)")
        if ok { await fetchProfiles() }
        return ok
    }

    func activateProfile(id: String) async -> DashboardConfig? {
        let body = try? JSONSerialization.data(withJSONObject: ["id": id])
        let ok = await postAction(path: "api/profiles/activate", body: body, successMessage: "Activated profile")
        if ok {
            await fetchProfiles()
            return snapshot?.dashboard
        }
        return nil
    }

    func deleteProfile(id: String) async {
        let body = try? JSONSerialization.data(withJSONObject: ["id": id])
        if await postAction(path: "api/profiles/delete", body: body, successMessage: "Deleted profile") {
            await fetchProfiles()
        }
    }

    func exportProfilePackage(id: String) async -> Data? {
        let body = try? JSONSerialization.data(withJSONObject: ["id": id])
        var req = makeAuthorizedRequest(path: "api/profiles/export", method: "POST", body: body)
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, http.statusCode == 200 else {
            lastError = "Failed to export profile"
            return nil
        }
        return data
    }

    func importProfilePackage(_ data: Data) async -> Bool {
        let ok = await postAction(path: "api/profiles/import", body: data, successMessage: "Imported profile")
        if ok { await fetchProfiles() }
        return ok
    }

    // MARK: - Assets

    func fetchAssets() async {
        guard let data = try? await URLSession.shared.data(from: apiBaseURL.appendingPathComponent("api/assets")).0,
              let decoded = try? JSONDecoder().decode(AssetsResponse.self, from: data) else { return }
        assets = decoded.assets
    }

    func importAsset(url: URL) async {
        guard let raw = try? Data(contentsOf: url) else {
            lastError = "Could not read file"
            return
        }
        let b64 = raw.base64EncodedString()
        let obj: [String: Any] = ["name": url.lastPathComponent, "dataBase64": b64]
        guard let body = try? JSONSerialization.data(withJSONObject: obj) else { return }
        if await postAction(path: "api/assets/import", body: body, successMessage: "Imported asset \(url.lastPathComponent)") {
            await fetchAssets()
        }
    }

    // MARK: - Actions & Macros

    func fetchActions() async {
        guard let data = try? await URLSession.shared.data(from: apiBaseURL.appendingPathComponent("api/actions")).0,
              let decoded = try? JSONDecoder().decode(ActionsListResponse.self, from: data) else { return }
        actionsList = decoded.actions
        macrosList = decoded.macros
        actionHistory = decoded.history
        controlState = decoded.state
    }

    func runAction(_ actionId: String, params: [String: String]? = nil) async {
        var obj: [String: Any] = ["actionId": actionId]
        if let params { obj["params"] = params }
        let data = try? JSONSerialization.data(withJSONObject: obj)
        _ = await postAction(path: "api/actions/run", body: data, successMessage: "Executed \(actionId)")
        await fetchActions()
    }

    func upsertAction(_ action: ActionDefModel) async {
        guard let data = try? JSONEncoder().encode(action) else { return }
        if await postAction(path: "api/actions", body: data, successMessage: "Saved action \(action.name)") {
            await fetchActions()
        }
    }

    func upsertMacro(_ macro: MacroDefModel) async {
        guard let data = try? JSONEncoder().encode(macro) else { return }
        if await postAction(path: "api/macros", body: data, successMessage: "Saved macro \(macro.name)") {
            await fetchActions()
        }
    }

    // MARK: - Device & ADB

    func captureDeviceScreenshot() async {
        reloadToken()
        let req = makeAuthorizedRequest(path: "api/device/screenshot", method: "GET", body: nil)
        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            guard let http = resp as? HTTPURLResponse, http.statusCode == 200,
                  let img = NSImage(data: data) else {
                lastError = "Screenshot failed: \(String(data: data, encoding: .utf8) ?? "device unavailable")"
                return
            }
            deviceScreenshot = img
            screenshotTimestamp = Date()
            statusBanner = "Captured device screenshot (\(data.count / 1024) KB)"
            lastError = nil
        } catch {
            lastError = "Screenshot error: \(error.localizedDescription)"
        }
    }

    func pingDevice() async {
        _ = await postAction(path: "api/ping", body: nil, successMessage: "Ping sent to device")
    }

    func sendNote(_ note: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["note": note])
        _ = await postAction(path: "api/message", body: payload, successMessage: "Message sent to device")
    }

    func setupADBReverse() async {
        _ = await postAction(path: "api/adb/setup", body: nil, successMessage: "Refreshed USB ADB reverse forwarding")
    }

    func launchAndroidApp() async {
        _ = await postAction(path: "api/adb/launch", body: nil, successMessage: "Launched DockPanel on Vivo")
    }

    func restartAndroidApp() async {
        _ = await postAction(path: "api/adb/restart-app", body: nil, successMessage: "Restarted DockPanel on Vivo")
    }

    func setTheme(_ themeId: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["themeId": themeId])
        _ = await postAction(path: "api/theme", body: payload, successMessage: "Synced theme: \(themeId)")
    }

    func setPage(_ pageId: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["pageId": pageId])
        _ = await postAction(path: "api/page", body: payload, successMessage: "Switched page: \(pageId)")
    }

    func setOrientation(_ mode: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: ["mode": mode])
        _ = await postAction(path: "api/orientation", body: payload, successMessage: "Orientation mode: \(mode)")
    }

    func setOption(_ dict: [String: Bool], label: String) async {
        let payload = try? JSONSerialization.data(withJSONObject: dict)
        _ = await postAction(path: "api/options", body: payload, successMessage: "Updated \(label)")
    }

    func updateMetricsSettings(_ settings: CollectorSettingsModel) async {
        let data = try? JSONEncoder().encode(settings)
        _ = await postAction(path: "api/metrics/settings", body: data, successMessage: "Updated collector settings")
    }

    func openAccessibilitySettings() async {
        _ = await postAction(path: "api/permissions/open-accessibility", body: nil, successMessage: "Opened System Settings → Accessibility")
    }

    func shutdownCore() async {
        _ = await postAction(path: "api/shutdown", body: nil, successMessage: "Requested DockPanel Core shutdown")
        attemptedAutoStart = true
        try? await Task.sleep(for: .milliseconds(300))
        await refresh()
    }

    // MARK: - Helpers

    private func makeAuthorizedRequest(path: String, method: String, body: Data?) -> URLRequest {
        var req = URLRequest(url: apiBaseURL.appendingPathComponent(path))
        req.httpMethod = method
        req.timeoutInterval = 8
        if studioToken.isEmpty { reloadToken() }
        if !studioToken.isEmpty {
            req.setValue(studioToken, forHTTPHeaderField: "X-DockPanel-Token")
        }
        if let body {
            req.httpBody = body
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        return req
    }

    @discardableResult
    private func postAction(path: String, body: Data?, successMessage: String) async -> Bool {
        do {
            var req = makeAuthorizedRequest(path: path, method: "POST", body: body)
            var (data, resp) = try await URLSession.shared.data(for: req)
            // If Core restarted and rotated its token, retry once after reloading.
            if let http = resp as? HTTPURLResponse, http.statusCode == 401 {
                reloadToken()
                req = makeAuthorizedRequest(path: path, method: "POST", body: body)
                (data, resp) = try await URLSession.shared.data(for: req)
            }
            if let http = resp as? HTTPURLResponse, http.statusCode >= 200 && http.statusCode < 300 {
                statusBanner = successMessage
                lastError = nil
                await refresh()
                return true
            } else {
                let txt = String(data: data, encoding: .utf8) ?? "Request failed"
                lastError = txt
                return false
            }
        } catch {
            lastError = error.localizedDescription
            return false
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
