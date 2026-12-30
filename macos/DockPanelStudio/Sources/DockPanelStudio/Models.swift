import Foundation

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
    let dashboard: DashboardConfigSummary?
    let lastConfigAck: ConfigAckPayload?
    let events: [EventEntry]
}

struct DashboardConfigSummary: Codable, Sendable {
    let schemaVersion: Int
    let revision: Int
    let profileName: String
    let activeThemeId: String
    let activePageId: String
    let orientationMode: String
    let reducedMotion: Bool
    let hapticsEnabled: Bool
    let previewSampleData: Bool
    let nav: DashboardNavSummary
    let perf: DashboardPerfSummary
}

struct DashboardNavSummary: Codable, Sendable {
    let showLabels: Bool
    let showIndicators: Bool
    let compact: Bool
}

struct DashboardPerfSummary: Codable, Sendable {
    let profile: String
    let targetAnimFps: Int
    let showDebugOverlay: Bool
}

struct ConfigAckPayload: Codable, Sendable {
    let revision: Int
    let ok: Bool
    let error: String?
    let applied: Bool
    let rolledBack: Bool
    let applyMs: Int64
}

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
