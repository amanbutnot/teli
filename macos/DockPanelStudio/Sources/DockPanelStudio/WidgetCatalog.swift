import Foundation

struct WidgetCatalogEntry: Identifiable, Sendable {
    var id: String { type }
    let type: String
    let name: String
    let category: String
    let icon: String
    let summary: String
    let defaultColSpan: Int
    let defaultRowSpan: Int
    let minColSpan: Int
    let minRowSpan: Int
    let defaultTitle: String
    let defaultSettings: [String: JSONValue]?
    let available: Bool
    let releaseNote: String?
}

enum WidgetCatalog {
    static let all: [WidgetCatalogEntry] = [
        // System Monitoring
        .init(type: "cpu_hero", name: "CPU Hero", category: "System", icon: "cpu", summary: "Large CPU %, sparkline & 10-core bars", defaultColSpan: 6, defaultRowSpan: 3, minColSpan: 4, minRowSpan: 2, defaultTitle: "CPU", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "mem_hero", name: "Memory Hero", category: "System", icon: "memorychip", summary: "Horizontal stacked RAM bar & pressure", defaultColSpan: 6, defaultRowSpan: 3, minColSpan: 4, minRowSpan: 2, defaultTitle: "UNIFIED MEMORY", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "gpu_tile", name: "GPU Tile", category: "System", icon: "rectangle.3.group", summary: "Apple M4 GPU utilization & memory", defaultColSpan: 4, defaultRowSpan: 3, minColSpan: 3, minRowSpan: 2, defaultTitle: "GPU", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "metric_sparkline", name: "Network Sparkline", category: "System", icon: "network", summary: "Dual Down/Up throughput & chart", defaultColSpan: 4, defaultRowSpan: 3, minColSpan: 3, minRowSpan: 2, defaultTitle: "NETWORK", defaultSettings: ["metric": .string("network"), "unit": .string("MB/s")], available: true, releaseNote: nil),
        .init(type: "thermal_tile", name: "Thermal Tile", category: "System", icon: "thermometer", summary: "SoC sensor temperature & pressure", defaultColSpan: 4, defaultRowSpan: 3, minColSpan: 3, minRowSpan: 2, defaultTitle: "THERMAL", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "metric_gauge", name: "Metric Gauge", category: "System", icon: "gauge", summary: "Compact circular gauge for CPU/GPU/RAM", defaultColSpan: 3, defaultRowSpan: 3, minColSpan: 2, minRowSpan: 2, defaultTitle: "CPU", defaultSettings: ["metric": .string("cpu")], available: true, releaseNote: nil),
        .init(type: "cpu_detail", name: "CPU Detail View", category: "System", icon: "chart.bar.xaxis", summary: "Full-page per-core P/E monitor", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "CPU & PER-CORE (M4)", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "mem_detail", name: "Memory Detail View", category: "System", icon: "memorychip.fill", summary: "Full-page breakdown & swap monitor", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "UNIFIED MEMORY", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "net_detail", name: "Network Detail View", category: "System", icon: "arrow.up.arrow.down", summary: "Interface throughput & totals", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "NETWORK THROUGHPUT", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "storage_detail", name: "Storage Detail View", category: "System", icon: "internaldrive", summary: "APFS SSD capacity & I/O rates", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "SSD STORAGE (APFS)", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "gpu_detail", name: "GPU & Thermal View", category: "System", icon: "flame", summary: "GPU renderer/tiler & thermal sensors", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "GPU & THERMALS", defaultSettings: nil, available: true, releaseNote: nil),

        // Controls
        .init(type: "control_deck", name: "Control Deck", category: "Controls", icon: "square.grid.3x3", summary: "Deck / Apps / Macros + volume knob", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "CONTROLS", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "touchpad_surface", name: "Touchpad Surface", category: "Controls", icon: "hand.draw", summary: "Full-area relative Mac trackpad", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "MAC TOUCHPAD", defaultSettings: nil, available: true, releaseNote: nil),

        // Information
        .init(type: "system_clock", name: "System Clock", category: "Information", icon: "clock", summary: "Large desk clock & date", defaultColSpan: 6, defaultRowSpan: 3, minColSpan: 4, minRowSpan: 2, defaultTitle: "TIME", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "mac_status", name: "Mac Host Status", category: "Information", icon: "desktopcomputer", summary: "Mac name, OS & uptime card", defaultColSpan: 6, defaultRowSpan: 3, minColSpan: 4, minRowSpan: 2, defaultTitle: "MAC HOST", defaultSettings: nil, available: true, releaseNote: nil),
        .init(type: "placeholder_card", name: "Info / Note Card", category: "Information", icon: "rectangle.and.text.magnifyingglass", summary: "Customizable title, subtitle & badge", defaultColSpan: 4, defaultRowSpan: 3, minColSpan: 2, minRowSpan: 2, defaultTitle: "CARD", defaultSettings: ["subtitle": .string("Custom note"), "badge": .string("INFO")], available: true, releaseNote: nil),
        .init(type: "diagnostics_panel", name: "Device Diagnostics", category: "Information", icon: "waveform.path.ecg", summary: "RTT, memory, protocol & device info", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "DIAGNOSTICS", defaultSettings: nil, available: true, releaseNote: nil),

        // Upcoming
        .init(type: "media_deck", name: "Media Center", category: "Upcoming", icon: "music.note", summary: "Full album art & visualizer", defaultColSpan: 12, defaultRowSpan: 6, minColSpan: 6, minRowSpan: 4, defaultTitle: "NOW PLAYING", defaultSettings: nil, available: false, releaseNote: "Session 8"),
        .init(type: "pomodoro", name: "Pomodoro Timer", category: "Upcoming", icon: "timer", summary: "Focus timer & session tracking", defaultColSpan: 6, defaultRowSpan: 3, minColSpan: 3, minRowSpan: 2, defaultTitle: "POMODORO", defaultSettings: nil, available: false, releaseNote: "Session 8"),
        .init(type: "weather", name: "Weather", category: "Upcoming", icon: "cloud.sun", summary: "Mac-fetched local forecast", defaultColSpan: 4, defaultRowSpan: 3, minColSpan: 3, minRowSpan: 2, defaultTitle: "WEATHER", defaultSettings: nil, available: false, releaseNote: "Session 8"),
    ]

    static let categories = ["All", "System", "Controls", "Information", "Upcoming"]

    static func entry(for type: String) -> WidgetCatalogEntry? {
        all.first { $0.type == type }
    }
}
