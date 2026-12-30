// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "NativeBridge",
    platforms: [.macOS(.v15)],
    products: [
        .library(name: "NativeBridge", targets: ["NativeBridge"])
    ],
    targets: [
        .target(name: "NativeBridge")
    ]
)
