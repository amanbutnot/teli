import SwiftUI

enum StudioSection: String, CaseIterable, Identifiable {
    case editor = "Dashboard Editor"
    case profiles = "Profiles"
    case themes = "Themes"
    case ambient = "Ambient Display"
    case utilities = "Utilities & Media"
    case display = "Display"
    case assets = "Assets"
    case actions = "Actions & Macros"
    case device = "Device Manager"
    case metrics = "System Monitoring"
    case log = "Protocol Log"

    var id: String { rawValue }
    var icon: String {
        switch self {
        case .editor: return "rectangle.3.offgrid"
        case .profiles: return "square.stack.3d.up"
        case .themes: return "paintpalette"
        case .ambient: return "sparkles.rectangle.stack"
        case .utilities: return "checklist"
        case .display: return "display"
        case .assets: return "photo.on.rectangle"
        case .actions: return "bolt.fill"
        case .device: return "iphone.gen3"
        case .metrics: return "cpu"
        case .log: return "list.bullet.rectangle"
        }
    }
}

struct ContentView: View {
    @ObservedObject var client: CoreClient
    @ObservedObject var store: EditorStore
    @State private var selection: StudioSection = .editor

    var body: some View {
        NavigationSplitView {
            List(StudioSection.allCases, selection: $selection) { sec in
                Label(sec.rawValue, systemImage: sec.icon).tag(sec)
            }
            .listStyle(.sidebar)
            .navigationSplitViewColumnWidth(min: 185, ideal: 205, max: 240)
            .safeAreaInset(edge: .bottom) {
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(client.snapshot?.connected == true ? Color.green : (client.coreReachable ? Color.orange : Color.red))
                            .frame(width: 8, height: 8)
                        Text(client.snapshot?.connected == true ? "Vivo 1609" : (client.coreReachable ? "Core Ready" : "Offline"))
                            .font(.caption.weight(.semibold))
                    }
                    Text("Studio v0.8.0 • Core v\(client.snapshot?.coreVersion ?? "—")")
                        .font(.caption2.monospaced())
                        .foregroundStyle(.secondary)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color(nsColor: .controlBackgroundColor))
            }
        } detail: {
            VStack(spacing: 0) {
                if let err = client.lastError {
                    HStack {
                        Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(.red)
                        Text(err).font(.caption).lineLimit(1)
                        Spacer()
                        Button("Dismiss") { client.lastError = nil }.buttonStyle(.borderless).font(.caption)
                    }
                    .padding(.horizontal, 12).padding(.vertical, 5)
                    .background(Color.red.opacity(0.12))
                } else if let banner = client.statusBanner {
                    HStack {
                        Image(systemName: "checkmark.circle.fill").foregroundStyle(.green)
                        Text(banner).font(.caption).lineLimit(1)
                        Spacer()
                        Button("Dismiss") { client.statusBanner = nil }.buttonStyle(.borderless).font(.caption)
                    }
                    .padding(.horizontal, 12).padding(.vertical, 4)
                    .background(Color.green.opacity(0.08))
                }

                switch selection {
                case .editor:
                    DashboardEditorView(store: store, client: client)
                case .profiles:
                    ProfilesManagerView(client: client, store: store)
                case .themes:
                    ThemesManagerView(store: store, client: client)
                case .ambient:
                    AmbientStudioView(client: client)
                case .utilities:
                    UtilitiesStudioView(client: client)
                case .display:
                    DisplayManagerView(client: client)
                case .assets:
                    AssetsManagerView(client: client)
                case .actions:
                    ActionsManagerView(client: client)
                case .device:
                    DeviceManagerView(client: client, store: store)
                case .metrics:
                    SystemMonitoringView(client: client)
                case .log:
                    ProtocolLogView(client: client)
                }
            }
        }
        .onAppear { client.start() }
    }
}
