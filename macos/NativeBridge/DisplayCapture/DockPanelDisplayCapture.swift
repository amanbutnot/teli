import Foundation
import CoreGraphics
import VideoToolbox
import ScreenCaptureKit

/// Native macOS Display Capture & Hardware H.264 Encoding module (macOS 26.5.2, ARM64).
/// Uses public ScreenCaptureKit + VideoToolbox with zero CPU pixel copies where supported.
/// Pairs with Go Core's loopback binary stream server on 127.0.0.1:8767.
public final class DockPanelDisplayCapture: NSObject {
    public struct SourceInfo: Codable, Sendable {
        public let id: String
        public let kind: String // display | window
        public let title: String
        public let width: Int
        public let height: Int
    }

    public static func hasScreenRecordingAccess() -> Bool {
        CGPreflightScreenCaptureAccess()
    }

    @available(macOS 12.3, *)
    public static func enumerateSources() async throws -> [SourceInfo] {
        guard hasScreenRecordingAccess() else { return [] }
        let content = try await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: true)
        var out: [SourceInfo] = []
        for d in content.displays {
            out.append(SourceInfo(id: "display:\(d.displayID)", kind: "display", title: "Display \(d.displayID)", width: d.width, height: d.height))
        }
        for w in content.windows.prefix(24) {
            let app = w.owningApplication?.applicationName ?? "App"
            let title = (w.title ?? "").isEmpty ? app : "\(app) — \(w.title!)"
            out.append(SourceInfo(id: "window:\(w.windowID)", kind: "window", title: title, width: Int(w.frame.width), height: Int(w.frame.height)))
        }
        return out
    }

    /// Creates a real-time, zero-B-frame VideoToolbox H.264 encoder tuned for Vivo 1609's
    /// hardware decoder (`OMX.MTK.VIDEO.DECODER.AVC`, Baseline/Main, max 1920x1088).
    public static func makeLowLatencyH264Session(width: Int32, height: Int32, fps: Int, bitrateBps: Int, onEncoded: @escaping VTCompressionOutputCallback) -> VTCompressionSession? {
        var session: VTCompressionSession?
        let status = VTCompressionSessionCreate(
            allocator: nil,
            width: width,
            height: height,
            codecType: kCMVideoCodecType_H264,
            encoderSpecification: nil,
            imageBufferAttributes: nil,
            compressedDataAllocator: nil,
            outputCallback: onEncoded,
            refcon: nil,
            compressionSessionOut: &session
        )
        guard status == noErr, let s = session else { return nil }
        VTSessionSetProperty(s, key: kVTCompressionPropertyKey_RealTime, value: kCFBooleanTrue)
        VTSessionSetProperty(s, key: kVTCompressionPropertyKey_AllowFrameReordering, value: kCFBooleanFalse)
        VTSessionSetProperty(s, key: kVTCompressionPropertyKey_ProfileLevel, value: kVTProfileLevel_H264_Baseline_3_1)
        VTSessionSetProperty(s, key: kVTCompressionPropertyKey_AverageBitRate, value: NSNumber(value: bitrateBps))
        VTSessionSetProperty(s, key: kVTCompressionPropertyKey_ExpectedFrameRate, value: NSNumber(value: fps))
        VTSessionSetProperty(s, key: kVTCompressionPropertyKey_MaxKeyFrameInterval, value: NSNumber(value: fps * 2))
        VTCompressionSessionPrepareToEncodeFrames(s)
        return s
    }
}
