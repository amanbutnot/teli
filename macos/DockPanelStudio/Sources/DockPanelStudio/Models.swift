import Foundation

// MARK: - Lightweight dynamic JSON value for widget settings & theme overrides

enum JSONValue: Codable, Sendable, Equatable {
    case string(String)
    case number(Double)
    case bool(Bool)
    case array([JSONValue])
    case object([String: JSONValue])
    case null

    init(from decoder: Decoder) throws {
        let c = try decoder.singleValueContainer()
        if c.decodeNil() { self = .null }
        else if let b = try? c.decode(Bool.self) { self = .bool(b) }
        else if let n = try? c.decode(Double.self) { self = .number(n) }
        else if let s = try? c.decode(String.self) { self = .string(s) }
        else if let a = try? c.decode([JSONValue].self) { self = .array(a) }
        else if let o = try? c.decode([String: JSONValue].self) { self = .object(o) }
        else { self = .null }
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.singleValueContainer()
        switch self {
        case .string(let s): try c.encode(s)
        case .number(let n): try c.encode(n)
        case .bool(let b): try c.encode(b)
        case .array(let a): try c.encode(a)
        case .object(let o): try c.encode(o)
        case .null: try c.encodeNil()
        }
    }

    var stringValue: String? {
        if case .string(let s) = self { return s }
        return nil
    }
    var doubleValue: Double? {
        if case .number(let n) = self { return n }
        return nil
    }
    var boolValue: Bool? {
        if case .bool(let b) = self { return b }
        return nil
    }
}

// MARK: - Core Status & Telemetry Snapshots

struct CoreSnapshot: Codable, Sendable {
    let coreVersion: String
    let protocolVersion: Int
    let wsPort: Int
    let apiPort: Int
    let startedAt: Int64
    let uptimeSec: Int64
    let host: HostInfo
    let adb: ADBStatus
    let connected: Bool
    let connectedClients: Int
    let client: ClientSnapshot?
    let rtt: RTTStats
    let droppedTelemetry: Int64
    let dedupedActions: Int64
    let touchpad: TouchpadStatsModel?
    let dashboard: DashboardConfig?
    let lastConfigAck: ConfigAckPayload?
    let controlState: ControlStateModel?
    let events: [EventEntry]
}

struct DashboardConfig: Codable, Sendable, Equatable {
    var schemaVersion: Int
    var revision: Int
    var profileName: String
    var activeThemeId: String
    var activePageId: String
    var orientationMode: String
    var reducedMotion: Bool
    var hapticsEnabled: Bool
    var soundEnabled: Bool?
    var previewSampleData: Bool
    var nav: DashboardNavConfig
    var perf: DashboardPerfConfig
    var pages: [PageConfig]
}

struct DashboardNavConfig: Codable, Sendable, Equatable {
    var showLabels: Bool
    var showIndicators: Bool
    var compact: Bool
}

struct DashboardPerfConfig: Codable, Sendable, Equatable {
    var profile: String
    var targetAnimFps: Int
    var showDebugOverlay: Bool
}

struct PageConfig: Codable, Sendable, Equatable, Identifiable {
    var id: String
    var title: String
    var icon: String
    var primary: Bool
    var themeOverrides: [String: JSONValue]?
    var landscape: GridLayout
    var portrait: GridLayout
}

struct GridLayout: Codable, Sendable, Equatable {
    var cols: Int
    var rows: Int
    var widgets: [WidgetConfig]
}

struct WidgetConfig: Codable, Sendable, Equatable, Identifiable {
    var id: String
    var type: String
    var title: String?
    var col: Int
    var row: Int
    var colSpan: Int
    var rowSpan: Int
    var settings: [String: JSONValue]?
    var themeOverrides: [String: JSONValue]?
}

struct ConfigAckPayload: Codable, Sendable {
    let revision: Int
    let ok: Bool
    let error: String?
    let applied: Bool
    let rolledBack: Bool
    let applyMs: Int64
}

// MARK: - Profiles & Assets

struct ProfilesResponse: Codable, Sendable {
    let activeId: String
    let profiles: [ProfileEntry]
}

struct ProfileEntry: Codable, Sendable, Identifiable, Equatable {
    var id: String
    var name: String
    var description: String
    var builtIn: Bool
    var updatedAt: Int64
    var config: DashboardConfig
}

struct ProfileExportPackage: Codable, Sendable {
    let format: String
    let schemaVersion: Int
    let exportedAt: Int64
    let name: String
    let description: String
    let config: DashboardConfig
}

struct AssetsResponse: Codable, Sendable {
    let assets: [AssetEntry]
}

struct AssetEntry: Codable, Sendable, Identifiable {
    var id: String { hash }
    let hash: String
    let name: String
    let mimeType: String
    let sizeBytes: Int64
    let addedAt: Int64
}

// MARK: - Actions, Macros & Control State

struct ActionsListResponse: Codable, Sendable {
    let actions: [ActionDefModel]
    let macros: [MacroDefModel]
    let history: [ActionResultModel]
    let state: ControlStateModel
}

struct ActionDefModel: Codable, Sendable, Identifiable, Equatable {
    var id: String
    var name: String
    var category: String
    var type: String
    var icon: String
    var target: String?
    var args: [String]?
    var keyCode: UInt16?
    var modifiers: UInt32?
    var timeoutMs: Int
    var confirm: Bool
    var enabled: Bool
    var installed: Bool?
    var permissionReq: String?
}

struct MacroStepModel: Codable, Sendable, Equatable {
    var type: String
    var target: String?
    var delayMs: Int?
    var stopOnError: Bool?
}

struct MacroDefModel: Codable, Sendable, Identifiable, Equatable {
    var id: String
    var name: String
    var icon: String
    var enabled: Bool
    var steps: [MacroStepModel]
}

struct ActionResultModel: Codable, Sendable, Identifiable {
    var id: String { "\(requestId)-\(ts)" }
    let requestId: String
    let actionId: String
    let ok: Bool
    let status: String
    let message: String
    let durationMs: Int64
    let deduped: Bool
    let ts: Int64
}

struct AudioStateModel: Codable, Sendable {
    let available: Bool
    let volumePct: Int
    let muted: Bool
    let deviceName: String?
}

struct AppStatusModel: Codable, Sendable, Identifiable {
    var id: String { name }
    let name: String
    let path: String?
    let installed: Bool
    let running: Bool
}

struct ControlStateModel: Codable, Sendable {
    let audio: AudioStateModel
    let accessibilityOk: Bool
    let apps: [AppStatusModel]
    let ts: Int64
}

// MARK: - Hardware Metrics

struct MetricsFullSnapshot: Codable, Sendable {
    let seq: Int64
    let ts: Int64
    let uptimeSec: Int64
    let cpu: CPUMetricsSummary
    let memory: MemoryMetricsSummary
    let gpu: GPUMetricsSummary
    let thermal: ThermalMetricsSummary
    let storage: StorageMetricsSummary
    let network: NetworkMetricsSummary
    let settings: CollectorSettingsModel
    let capabilities: [MetricCapabilityModel]
}

struct CPUMetricsSummary: Codable, Sendable {
    let available: Bool
    let totalPct: Double
    let userPct: Double
    let systemPct: Double
    let coreCount: Int
    let perfCores: Int
    let effCores: Int
    let load1: Double
    let perCorePct: [Double]?
    let history: [Double]?
}

struct MemoryMetricsSummary: Codable, Sendable {
    let available: Bool
    let totalBytes: UInt64
    let usedBytes: UInt64
    let usedPct: Double
    let wiredBytes: UInt64
    let activeBytes: UInt64
    let compressedBytes: UInt64
    let swapUsedBytes: UInt64
    let pressureLabel: String
}

struct GPUMetricsSummary: Codable, Sendable {
    let available: Bool
    let enabled: Bool
    let model: String
    let utilPct: Int
    let rendererPct: Int
    let tilerPct: Int
    let inUseMemBytes: UInt64
    let source: String
}

struct ThermalMetricsSummary: Codable, Sendable {
    let pressureAvailable: Bool
    let pressureLabel: String
    let sensorsAvailable: Bool
    let sensorsEnabled: Bool
    let selectedSensor: String
    let selectedCelsius: Double
    let fanRpmAvailable: Bool
}

struct StorageMetricsSummary: Codable, Sendable {
    let capAvailable: Bool
    let ioAvailable: Bool
    let totalBytes: UInt64
    let usedBytes: UInt64
    let availBytes: UInt64
    let usedPct: Double
    let readBps: Double
    let writeBps: Double
}

struct NetworkMetricsSummary: Codable, Sendable {
    let available: Bool
    let interface: String
    let downBps: Double
    let upBps: Double
    let totalRx: UInt64
    let totalTx: UInt64
    let downHistory: [Double]?
    let upHistory: [Double]?
}

struct CollectorSettingsModel: Codable, Sendable {
    var profile: String
    var gpuEnabled: Bool
    var tempSensorsEnabled: Bool
    var selectedSensor: String
    var selectedNetIface: String
    var netUnit: String
}

struct MetricCapabilityModel: Codable, Sendable, Identifiable {
    let id: String
    let name: String
    let unit: String
    let source: String
    let intervalMs: Int
    let availability: String
    let permission: String
    let reliability: String
    let notes: String?
}

struct HostInfo: Codable, Sendable {
    let hostName: String
    let hostModel: String
    let hostOS: String
    let arch: String
    let cpuCount: Int
    let perfCores: Int
    let effCores: Int
    let memTotalBytes: UInt64
    let bootTimeUnix: Int64
}

struct ADBDevice: Codable, Sendable, Identifiable {
    var id: String { serial }
    let serial: String
    let state: String
    let model: String
    let product: String
    let device: String
    let transport: String
    let isUsb: Bool
}

struct ADBStatus: Codable, Sendable {
    let adbPath: String
    let targetSerial: String
    let targetModel: String
    let state: String
    let reverseActive: Bool
    let reverseRule: String
    let lastError: String?
    let lastCheckTs: Int64
    let devicesVisible: [ADBDevice]?
}

struct ClientSnapshot: Codable, Sendable {
    let sessionId: String
    let remoteAddr: String
    let connectedAt: Int64
    let lastSeenTs: Int64
    let hello: HelloPayload
    let deviceStatus: DeviceStatusPayload
}

struct HelloPayload: Codable, Sendable {
    let model: String
    let manufacturer: String
    let androidVersion: String
    let sdkInt: Int
    let appVersion: String
    let abi: String
    let screenWidth: Int
    let screenHeight: Int
    let densityDpi: Int
    let glesVersion: String
    let glesRenderer: String
    let capabilities: [String]?
}

struct DeviceStatusPayload: Codable, Sendable {
    let batteryPct: Int
    let charging: Bool
    let batteryTempC: Double
    let batteryVoltageMv: Int
    let uptimeSec: Int64
    let appMemMb: Double
    let orientation: String
    let renderFps: Double
    let screenOn: Bool
    let lastRttMs: Double
}

struct RTTStats: Codable, Sendable {
    let samples: Int
    let lastMs: Double
    let minMs: Double
    let p50Ms: Double?
    let p95Ms: Double?
    let p99Ms: Double?
    let avgMs: Double
    let maxMs: Double
}

struct TouchpadStatsModel: Codable, Sendable {
    let eventsReceived: Int64
    let lastProcUs: Int64
    let permErrors: Int64
}

struct EventEntry: Codable, Sendable, Identifiable {
    var id: String { "\(ts)-\(dir)-\(type)-\(summary)" }
    let ts: Int64
    let dir: String
    let type: String
    let summary: String
}
