import SwiftUI
import AppKit

@main
struct DockPanelStudioApp: App {
    @StateObject private var client = CoreClient()
    @StateObject private var store = EditorStore()
    @Environment(\.openWindow) private var openWindow

    init() {
        NSApplication.shared.setActivationPolicy(.regular)
    }

    var body: some Scene {
        Window("DockPanel Studio", id: "main") {
            ContentView(client: client, store: store)
                .frame(minWidth: 1020, minHeight: 640)
        }
        .defaultSize(width: 1260, height: 780)
        .commands {
            CommandGroup(replacing: .undoRedo) {
                Button("Undo") { store.undo() }
                    .keyboardShortcut("z", modifiers: .command)
                    .disabled(!store.canUndo)
                Button("Redo") { store.redo() }
                    .keyboardShortcut("z", modifiers: [.command, .shift])
                    .disabled(!store.canRedo)
            }
            CommandGroup(after: .saveItem) {
                Button("Apply to Device") {
                    Task { await store.applyToDevice(client: client) }
                }
                .keyboardShortcut("s", modifiers: .command)
                .disabled(!client.coreReachable)
            }
        }

        MenuBarExtra("DockPanel", systemImage: menuBarIcon) {
            Text(client.snapshot?.connected == true ? "Vivo 1609: Connected" : "Vivo 1609: Disconnected")
            if let rtt = client.snapshot?.rtt, rtt.samples > 0 {
                Text(String(format: "RTT: %.2f ms (p50 %.2f ms)", rtt.lastMs, rtt.p50Ms ?? rtt.avgMs))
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
        client.snapshot?.connected == true ? "rectangle.connected.to.line.below" : "rectangle.dashed"
    }
}
