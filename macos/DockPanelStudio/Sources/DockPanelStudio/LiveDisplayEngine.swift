import Foundation
import AppKit
import CoreGraphics
import CoreMedia
import VideoToolbox
import ScreenCaptureKit
import Network
import ApplicationServices
import ObjectiveC

@MainActor
final class LiveDisplayEngine: NSObject, ObservableObject {
    struct SourceItem: Identifiable, Hashable {
        let id: String
        let kind: String // display | window
        let displayID: CGDirectDisplayID?
        let windowID: CGWindowID?
        let title: String
        let width: Int
        let height: Int
    }

    @Published var screenRecOk = false
    @Published var axOk = false
    @Published var virtualDisplayID: CGDirectDisplayID?
    @Published var virtualDisplayActive = false
    @Published var virtualStatus = "Not created"
    @Published var sources: [SourceItem] = []
    @Published var selectedSourceID: String = ""
    @Published var quality = "balanced" // eco | balanced | high
    @Published var streaming = false
    @Published var statusText = "Idle"
    @Published var encodedFrames: Int64 = 0
    @Published var measuredFps: Double = 0
    @Published var kbps: Double = 0

    private var virtualDisplayObj: AnyObject?
    private var scStream: SCStream?
    nonisolated(unsafe) private var vtSession: VTCompressionSession?
    private var streamOutput: StreamOutputBridge?
    private var tcpConn: NWConnection?
    private var sendSeq: UInt32 = 0
    private var startTimeNs: UInt64 = DispatchTime.now().uptimeNanoseconds
    private var windowFrames = 0
    private var windowBytes: Int64 = 0
    private var windowStart = Date()

    override init() {
        super.init()
        refreshPermissions()
    }

    func refreshPermissions() {
        screenRecOk = CGPreflightScreenCaptureAccess()
        axOk = AXIsProcessTrusted()
    }

    func requestScreenRecording() {
        // Officially registers DockPanel-Studio.app inside macOS Screen & System Audio Recording list
        _ = CGRequestScreenCaptureAccess()
        if let u = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture") {
            NSWorkspace.shared.open(u)
        }
        statusText = "Toggle 'DockPanel Studio' ON in Screen & System Audio Recording, then wait 1s or click Refresh"
        refreshPermissions()
    }

    func requestAccessibility() {
        // Officially prompts macOS & registers DockPanel-Studio.app inside Privacy & Security -> Accessibility
        let opts = [kAXTrustedCheckOptionPrompt.takeUnretainedValue() as String: true] as CFDictionary
        _ = AXIsProcessTrustedWithOptions(opts)
        if let u = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility") {
            NSWorkspace.shared.open(u)
        }
        statusText = "Toggle 'DockPanel Studio' ON in Accessibility, then wait 1s or click Refresh"
        refreshPermissions()
    }

    func revealAppInFinder() {
        NSWorkspace.shared.activateFileViewerSelecting([Bundle.main.bundleURL])
    }

    func createVirtualDisplay(width: Int = 1280, height: Int = 720, refreshHz: Double = 60.0) {
        guard let descCls = NSClassFromString("CGVirtualDisplayDescriptor") as? NSObject.Type,
              let modeCls = NSClassFromString("CGVirtualDisplayMode") as? NSObject.Type,
              let setCls  = NSClassFromString("CGVirtualDisplaySettings") as? NSObject.Type,
              let dispCls = NSClassFromString("CGVirtualDisplay") as? NSObject.Type else {
            virtualStatus = "CGVirtualDisplay unavailable on this macOS"
            return
        }
        var before: UInt32 = 0
        CGGetOnlineDisplayList(0, nil, &before)

        let desc = descCls.init()
        desc.setValue("DockPanel Display", forKey: "name")
        desc.setValue(UInt32(width), forKey: "maxPixelsWide")
        desc.setValue(UInt32(height), forKey: "maxPixelsHigh")
        desc.setValue(NSValue(size: NSSize(width: 110, height: 62)), forKey: "sizeInMillimeters")
        desc.setValue(UInt32(0xD0C1), forKey: "vendorID")
        desc.setValue(UInt32(0x0801), forKey: "productID")
        desc.setValue(UInt32(0x1609), forKey: "serialNum")
        desc.setValue(DispatchQueue.main, forKey: "queue")

        let alloc = (dispCls as AnyObject).perform(NSSelectorFromString("alloc"))?.takeUnretainedValue()
        guard let disp = alloc?.perform(NSSelectorFromString("initWithDescriptor:"), with: desc)?.takeUnretainedValue() else {
            virtualStatus = "initWithDescriptor failed"
            return
        }

        let mAlloc = (modeCls as AnyObject).perform(NSSelectorFromString("alloc"))?.takeUnretainedValue()
        typealias InitModeFn = @convention(c) (AnyObject, Selector, UInt, UInt, Double) -> AnyObject?
        let initModeSel = NSSelectorFromString("initWithWidth:height:refreshRate:")
        let mode: AnyObject?
        if let mObj = mAlloc, let imp = class_getMethodImplementation(modeCls, initModeSel) {
            let fn = unsafeBitCast(imp, to: InitModeFn.self)
            mode = fn(mObj, initModeSel, UInt(width), UInt(height), refreshHz)
        } else {
            mode = nil
        }

        let settings = setCls.init()
        settings.setValue(UInt32(0), forKey: "hiDPI")
        if let mode { settings.setValue([mode], forKey: "modes") }
        _ = disp.perform(NSSelectorFromString("applySettings:"), with: settings)

        let idNum = disp.value(forKey: "displayID") as? UInt32 ?? 0
        virtualDisplayObj = disp
        virtualDisplayID = idNum

        // Position immediately to the right of existing monitors
        var ids = [CGDirectDisplayID](repeating: 0, count: 16)
        var onlineCount: UInt32 = 0
        CGGetOnlineDisplayList(16, &ids, &onlineCount)
        var maxX: CGFloat = 0
        for i in 0..<Int(onlineCount) {
            let b = CGDisplayBounds(ids[i])
            if b.maxX > maxX { maxX = b.maxX }
        }
        var cfg: CGDisplayConfigRef?
        if CGBeginDisplayConfiguration(&cfg) == .success, let c = cfg {
            CGConfigureDisplayOrigin(c, idNum, Int32(maxX), 0)
            CGCompleteDisplayConfiguration(c, .forSession)
        }

        // Check truthfully after WindowServer settles
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 1_200_000_000)
            var after: UInt32 = 0
            CGGetOnlineDisplayList(0, nil, &after)
            let active = CGDisplayIsActive(idNum) != 0
            let online = CGDisplayIsOnline(idNum) != 0
            self.virtualDisplayActive = active || online
            if active || online {
                self.virtualStatus = "LIVE Display #\(idNum) (\(width)×\(height)) • online \(before)→\(after)"
            } else {
                self.virtualStatus = "Allocated id=\(idNum) but WindowServer keeps isOnline=0 (online \(before)→\(after))"
            }
            await self.refreshSources()
        }
    }

    func removeVirtualDisplay() {
        virtualDisplayObj = nil
        virtualDisplayID = nil
        virtualDisplayActive = false
        virtualStatus = "Removed"
        Task { await refreshSources() }
    }

    func refreshSources() async {
        refreshPermissions()
        guard screenRecOk else {
            sources = []
            statusText = "Grant Screen Recording permission first"
            return
        }
        do {
            let content = try await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: true)
            var items: [SourceItem] = []
            for (idx, d) in content.displays.enumerated() {
                let tag = (d.displayID == virtualDisplayID) ? "Virtual Extended" : "Display \(idx + 1)"
                items.append(SourceItem(id: "d:\(d.displayID)", kind: "display", displayID: d.displayID, windowID: nil, title: "\(tag) (\(d.width)×\(d.height))", width: d.width, height: d.height))
            }
            for w in content.windows.prefix(25) {
                if w.frame.width < 120 || w.frame.height < 80 { continue }
                let app = w.owningApplication?.applicationName ?? "Window"
                let ttl = (w.title ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let label = ttl.isEmpty ? app : "\(app) — \(ttl)"
                items.append(SourceItem(id: "w:\(w.windowID)", kind: "window", displayID: nil, windowID: w.windowID, title: label, width: Int(w.frame.width), height: Int(w.frame.height)))
            }
            sources = items
            if selectedSourceID.isEmpty || !items.contains(where: { $0.id == selectedSourceID }) {
                selectedSourceID = items.first?.id ?? ""
            }
        } catch {
            statusText = "SCShareableContent err: \(error.localizedDescription)"
        }
    }

    func startStreaming() async {
        refreshPermissions()
        guard screenRecOk else {
            statusText = "Screen Recording permission required"
            return
        }
        if sources.isEmpty { await refreshSources() }
        guard let src = sources.first(where: { $0.id == selectedSourceID }) ?? sources.first else {
            statusText = "No capture source available"
            return
        }

        let (outW, outH, fps, bps): (Int, Int, Int, Int) = {
            switch quality {
            case "eco": return (854, 480, 24, 1_800_000)
            case "high": return (1280, 720, 60, 8_000_000)
            default: return (1280, 720, 30, 4_500_000)
            }
        }()

        // 1. Open TCP ingest to Go Core (:8768)
        let params = NWParameters.tcp
        let tcpOpts = NWProtocolTCP.Options()
        tcpOpts.noDelay = true
        params.defaultProtocolStack.transportProtocol = tcpOpts
        let conn = NWConnection(host: "127.0.0.1", port: 8768, using: params)
        conn.start(queue: DispatchQueue.global(qos: .userInteractive))
        self.tcpConn = conn

        // 2. Setup VideoToolbox H.264 Baseline 3.1 encoder
        var session: VTCompressionSession?
        let refcon = Unmanaged.passUnretained(self).toOpaque()
        let vtErr = VTCompressionSessionCreate(
            allocator: nil,
            width: Int32(outW),
            height: Int32(outH),
            codecType: kCMVideoCodecType_H264,
            encoderSpecification: nil,
            imageBufferAttributes: nil,
            compressedDataAllocator: nil,
            outputCallback: { outputCallbackRefCon, _, status, infoFlags, sampleBuffer in
                guard status == noErr, let ref = outputCallbackRefCon, let sb = sampleBuffer else { return }
                let eng = Unmanaged<LiveDisplayEngine>.fromOpaque(ref).takeUnretainedValue()
                eng.handleEncodedSample(sb, infoFlags: infoFlags)
            },
            refcon: refcon,
            compressionSessionOut: &session
        )
        guard vtErr == noErr, let vt = session else {
            statusText = "VTCompressionSessionCreate failed (\(vtErr))"
            stopStreaming()
            return
        }
        VTSessionSetProperty(vt, key: kVTCompressionPropertyKey_RealTime, value: kCFBooleanTrue)
        VTSessionSetProperty(vt, key: kVTCompressionPropertyKey_AllowFrameReordering, value: kCFBooleanFalse)
        VTSessionSetProperty(vt, key: kVTCompressionPropertyKey_ProfileLevel, value: kVTProfileLevel_H264_Baseline_3_1)
        VTSessionSetProperty(vt, key: kVTCompressionPropertyKey_AverageBitRate, value: NSNumber(value: bps))
        VTSessionSetProperty(vt, key: kVTCompressionPropertyKey_ExpectedFrameRate, value: NSNumber(value: fps))
        VTSessionSetProperty(vt, key: kVTCompressionPropertyKey_MaxKeyFrameInterval, value: NSNumber(value: fps * 2))
        VTCompressionSessionPrepareToEncodeFrames(vt)
        self.vtSession = vt

        // 3. Setup ScreenCaptureKit stream
        do {
            let content = try await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: true)
            let filter: SCContentFilter
            if let did = src.displayID, let disp = content.displays.first(where: { $0.displayID == did }) {
                filter = SCContentFilter(display: disp, excludingWindows: [])
            } else if let wid = src.windowID, let win = content.windows.first(where: { $0.windowID == wid }) {
                filter = SCContentFilter(desktopIndependentWindow: win)
            } else {
                statusText = "Selected source no longer available"
                stopStreaming()
                return
            }

            let cfg = SCStreamConfiguration()
            cfg.width = outW
            cfg.height = outH
            cfg.minimumFrameInterval = CMTime(value: 1, timescale: CMTimeScale(fps))
            cfg.queueDepth = 3
            cfg.showsCursor = true
            cfg.pixelFormat = kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange

            let stream = SCStream(filter: filter, configuration: cfg, delegate: nil)
            let bridge = StreamOutputBridge { [weak self] pixelBuffer, pts in
                self?.encodePixelBuffer(pixelBuffer, pts: pts)
            }
            self.streamOutput = bridge
            try stream.addStreamOutput(bridge, type: .screen, sampleHandlerQueue: DispatchQueue.global(qos: .userInteractive))
            try await stream.startCapture()
            self.scStream = stream

            streaming = true
            encodedFrames = 0
            windowFrames = 0
            windowBytes = 0
            windowStart = Date()
            startTimeNs = DispatchTime.now().uptimeNanoseconds
            statusText = "Streaming \(src.title) → :8767 (\(outW)×\(outH)@\(fps))"

            // Tell Vivo to open fullscreen hardware-decoded Display surface!
            await notifyCoreOpen(action: "open", width: outW, height: outH)
            await notifyCoreState(mode: src.kind == "window" ? "window" : "mirror", source: src.title, quality: quality)
        } catch {
            statusText = "Start capture failed: \(error.localizedDescription)"
            stopStreaming()
        }
    }

    func stopStreaming() {
        let s = scStream
        scStream = nil
        if let s { Task { try? await s.stopCapture() } }
        if let vt = vtSession {
            VTCompressionSessionInvalidate(vt)
            vtSession = nil
        }
        tcpConn?.cancel()
        tcpConn = nil
        streamOutput = nil
        streaming = false
        measuredFps = 0
        kbps = 0
        statusText = "Stopped"
        Task {
            await notifyCoreOpen(action: "close", width: 1280, height: 720)
            await notifyCoreState(mode: "idle", source: "", quality: quality)
        }
    }

    nonisolated private func encodePixelBuffer(_ pb: CVPixelBuffer, pts: CMTime) {
        guard let vt = vtSession else { return }
        VTCompressionSessionEncodeFrame(vt, imageBuffer: pb, presentationTimeStamp: pts, duration: .invalid, frameProperties: nil, sourceFrameRefcon: nil, infoFlagsOut: nil)
    }

    nonisolated private func handleEncodedSample(_ sb: CMSampleBuffer, infoFlags: VTEncodeInfoFlags) {
        guard let conn = CMSampleBufferGetDataBuffer(sb) else { return }
        var isKey = true
        if let arr = CMSampleBufferGetSampleAttachmentsArray(sb, createIfNecessary: false) as? [[CFString: Any]],
           let first = arr.first,
           let notSync = first[kCMSampleAttachmentKey_NotSync] as? Bool {
            isKey = !notSync
        }

        // Convert AVCC NALUs -> Annex-B
        let startCode: [UInt8] = [0x00, 0x00, 0x00, 0x01]
        var spsPps = Data()
        if isKey, let fd = CMSampleBufferGetFormatDescription(sb) {
            var count = 0
            CMVideoFormatDescriptionGetH264ParameterSetAtIndex(fd, parameterSetIndex: 0, parameterSetPointerOut: nil, parameterSetSizeOut: nil, parameterSetCountOut: &count, nalUnitHeaderLengthOut: nil)
            for i in 0..<count {
                var ptr: UnsafePointer<UInt8>?
                var sz = 0
                if CMVideoFormatDescriptionGetH264ParameterSetAtIndex(fd, parameterSetIndex: i, parameterSetPointerOut: &ptr, parameterSetSizeOut: &sz, parameterSetCountOut: nil, nalUnitHeaderLengthOut: nil) == noErr,
                   let p = ptr, sz > 0 {
                    spsPps.append(contentsOf: startCode)
                    spsPps.append(p, count: sz)
                }
            }
        }

        var totalLen = 0
        var dataPtr: UnsafeMutablePointer<Int8>?
        guard CMBlockBufferGetDataPointer(conn, atOffset: 0, lengthAtOffsetOut: nil, totalLengthOut: &totalLen, dataPointerOut: &dataPtr) == noErr,
              let base = dataPtr, totalLen > 4 else { return }

        var frameData = Data()
        var offset = 0
        while offset + 4 <= totalLen {
            var naluLenBE: UInt32 = 0
            memcpy(&naluLenBE, base + offset, 4)
            let naluLen = Int(UInt32(bigEndian: naluLenBE))
            offset += 4
            if naluLen <= 0 || offset + naluLen > totalLen { break }
            frameData.append(contentsOf: startCode)
            frameData.append(UnsafeBufferPointer(start: UnsafeRawPointer(base + offset).assumingMemoryBound(to: UInt8.self), count: naluLen))
            offset += naluLen
        }

        let cfgSnap = spsPps
        let frmSnap = frameData
        Task { @MainActor in
            if !cfgSnap.isEmpty { self.sendPacket(flags: 0x02 | 0x01, payload: cfgSnap) }
            if !frmSnap.isEmpty { self.sendPacket(flags: isKey ? 0x01 : 0x00, payload: frmSnap) }
        }
    }

    private func sendPacket(flags: UInt8, payload: Data) {
        guard let c = tcpConn else { return }
        sendSeq &+= 1
        let ptsMs = UInt32(((DispatchTime.now().uptimeNanoseconds - startTimeNs) / 1_000_000) & 0xFFFF_FFFF)
        var packet = Data(capacity: 16 + payload.count)
        packet.append(0x44); packet.append(0x50); packet.append(1); packet.append(flags)
        var seqBE = sendSeq.bigEndian; var ptsBE = ptsMs.bigEndian; var lenBE = UInt32(payload.count).bigEndian
        withUnsafeBytes(of: &seqBE) { packet.append(contentsOf: $0) }
        withUnsafeBytes(of: &ptsBE) { packet.append(contentsOf: $0) }
        withUnsafeBytes(of: &lenBE) { packet.append(contentsOf: $0) }
        packet.append(payload)
        c.send(content: packet, completion: .contentProcessed { _ in })

        encodedFrames += 1
        windowFrames += 1
        windowBytes += Int64(packet.count)
        let dt = Date().timeIntervalSince(windowStart)
        if dt >= 1.0 {
            measuredFps = Double(windowFrames) / dt
            kbps = (Double(windowBytes) * 8.0 / 1000.0) / dt
            windowFrames = 0
            windowBytes = 0
            windowStart = Date()
        }
    }

    private func notifyCoreOpen(action: String, width: Int, height: Int) async {
        await postCore("/api/display/open", ["action": action, "width": width, "height": height])
    }
    private func notifyCoreState(mode: String, source: String, quality: String) async {
        await postCore("/api/display/state", ["mode": mode, "source": source, "quality": quality])
    }
    private func postCore(_ path: String, _ obj: [String: Any]) async {
        guard let url = URL(string: "http://127.0.0.1:8766" + path) else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let tok = try? String(contentsOfFile: NSHomeDirectory() + "/Library/Application Support/DockPanel/.studio-token", encoding: .utf8) {
            req.setValue(tok.trimmingCharacters(in: .whitespacesAndNewlines), forHTTPHeaderField: "X-DockPanel-Token")
        }
        req.httpBody = try? JSONSerialization.data(withJSONObject: obj)
        _ = try? await URLSession.shared.data(for: req)
    }
}

private final class StreamOutputBridge: NSObject, SCStreamOutput {
    private let handler: (CVPixelBuffer, CMTime) -> Void
    init(_ handler: @escaping (CVPixelBuffer, CMTime) -> Void) { self.handler = handler }
    func stream(_ stream: SCStream, didOutputSampleBuffer sampleBuffer: CMSampleBuffer, of type: SCStreamOutputType) {
        guard type == .screen, let pb = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        handler(pb, CMSampleBufferGetPresentationTimeStamp(sampleBuffer))
    }
}
