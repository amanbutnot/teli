import SwiftUI
import AppKit

@main
struct DockPanelStudioApp: App {
    @StateObject private var client = CoreClient()
    @Environment(\.openWindow) private var openWindow

    init() {
        NSApplication.shared.setActivationPolicy(.regular)
    }

    var body: some Scene {
        Window("DockPanel Studio", id: "main") {
            ContentView(client: client)
                .frame(minWidth: 780, minHeight: 520)
        }
        .defaultSize(width: 920, height: 600)

        MenuBarExtra("DockPanel", systemImage: menuBarIcon) {
            Text(client.snapshot?.connected == true ? "Vivo 1609: Connected" : "Vivo 1609: Disconnected")
            if let rtt = client.snapshot?.rtt, rtt.samples > 0 {
                Text(String(format: "RTT: %.2f ms (avg %.2f ms)", rtt.lastMs, rtt.avgMs))
            }
            if let bat = client.snapshot?.client?.deviceStatus, bat.batteryPct >= 0 {
                Text("Battery: \(bat.batteryPct)% • \(String(format: "%.1f°C", bat.batteryTempC))")
            }
            Divider()
            Button("Open DockPanel Studio") {
                openWindow(id: "main")
                NSApp.activate(ignoringOtherApps: true)
            }
            Button("Ping Device") {
                Task { await client.pingDevice() }
            }
            .disabled(!(client.snapshot?.connected ?? false))
            Button("Refresh USB Forwarding") {
                Task { await client.setupADBReverse() }
            }
            Button("Launch Android App") {
                Task { await client.launchAndroidApp() }
            }
            Divider()
            Button("Quit Studio (Keep Core Running)") {
                NSApp.terminate(nil)
            }
            Button("Quit Core & Studio") {
                Task {
                    await client.shutdownCore()
                    NSApp.terminate(nil)
                }
            }
        }
    }

    private var menuBarIcon: String {
        if client.snapshot?.connected == true {
            return "rectangle.connected.to.line.below"
        }
        return "rectangle.dashed"
    }
}
