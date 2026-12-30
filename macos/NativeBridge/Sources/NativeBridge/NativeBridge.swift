import Foundation
import Darwin

public struct MacHostProfile: Sendable, Codable {
    public let hostName: String
    public let modelIdentifier: String
    public let osVersion: String
    public let totalMemoryBytes: UInt64
    public let activeProcessorCount: Int
    public let perfCores: Int
    public let effCores: Int

    public static func current() -> MacHostProfile {
        MacHostProfile(
            hostName: ProcessInfo.processInfo.hostName,
            modelIdentifier: sysctlString("hw.model") ?? "Mac",
            osVersion: ProcessInfo.processInfo.operatingSystemVersionString,
            totalMemoryBytes: ProcessInfo.processInfo.physicalMemory,
            activeProcessorCount: ProcessInfo.processInfo.activeProcessorCount,
            perfCores: sysctlInt("hw.perflevel0.physicalcpu") ?? 0,
            effCores: sysctlInt("hw.perflevel1.physicalcpu") ?? 0
        )
    }

    private static func sysctlString(_ name: String) -> String? {
        var size: Int = 0
        guard sysctlbyname(name, nil, &size, nil, 0) == 0, size > 0 else { return nil }
        var buffer = [CChar](repeating: 0, count: size)
        guard sysctlbyname(name, &buffer, &size, nil, 0) == 0 else { return nil }
        let bytes = buffer.prefix { $0 != 0 }.map { UInt8(bitPattern: $0) }
        return String(decoding: bytes, as: UTF8.self)
    }

    private static func sysctlInt(_ name: String) -> Int? {
        var value: Int32 = 0
        var size = MemoryLayout<Int32>.size
        guard sysctlbyname(name, &value, &size, nil, 0) == 0 else { return nil }
        return Int(value)
    }
}
