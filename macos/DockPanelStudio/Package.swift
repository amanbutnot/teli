// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "DockPanelStudio",
    platforms: [.macOS(.v15)],
    dependencies: [
        .package(path: "../NativeBridge")
    ],
    targets: [
        .executableTarget(
            name: "DockPanelStudio",
            dependencies: ["NativeBridge"]
        )
    ]
)
