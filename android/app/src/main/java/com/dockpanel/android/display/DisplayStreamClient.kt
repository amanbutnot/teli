package com.dockpanel.android.display

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.view.Surface
import java.io.DataInputStream
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

data class DecoderCapability(
    val codecName: String,
    val isHardware: Boolean,
    val maxWidth: Int,
    val maxHeight: Int,
    val adaptivePlayback: Boolean
)

/**
 * Hardware H.264 MediaCodec decoder & loopback TCP binary stream client (:8767)
 * tuned for Vivo 1609 (`OMX.MTK.VIDEO.DECODER.AVC`, API 23, max 1920x1088).
 */
class DisplayStreamClient(
    private val host: String = "127.0.0.1",
    private val port: Int = 8767,
    private val onStats: (fps: Double, frames: Long, dropped: Long, status: String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null
    private var decoder: MediaCodec? = null
    private var socket: Socket? = null

    fun start(surface: Surface, width: Int, height: Int) {
        if (!running.compareAndSet(false, true)) return
        worker = Thread({
            var frames = 0L
            var dropped = 0L
            var winStart = System.currentTimeMillis()
            var winFrames = 0
            try {
                val cap = probeH264Decoder()
                val codec = if (cap != null) MediaCodec.createByCodecName(cap.codecName) else MediaCodec.createDecoderByType("video/avc")
                val fmt = MediaFormat.createVideoFormat("video/avc", width.coerceAtLeast(160), height.coerceAtLeast(90))
                codec.configure(fmt, surface, null, 0)
                codec.start()
                decoder = codec
                onStats(0.0, 0, 0, "connecting :$port (${cap?.codecName ?: "video/avc"})")

                val sock = Socket(host, port).apply { tcpNoDelay = true; soTimeout = 5000 }
                socket = sock
                val dis = DataInputStream(sock.getInputStream())
                val hdr = ByteArray(16)
                val info = MediaCodec.BufferInfo()
                onStats(0.0, 0, 0, "streaming")

                while (running.get()) {
                    dis.readFully(hdr)
                    if (hdr[0] != 'D'.code.toByte() || hdr[1] != 'P'.code.toByte() || hdr[2] != 1.toByte()) {
                        dropped++
                        continue
                    }
                    val len = ((hdr[12].toInt() and 0xFF) shl 24) or
                        ((hdr[13].toInt() and 0xFF) shl 16) or
                        ((hdr[14].toInt() and 0xFF) shl 8) or
                        (hdr[15].toInt() and 0xFF)
                    if (len <= 0 || len > 4 * 1024 * 1024) {
                        dropped++
                        continue
                    }
                    val payload = ByteArray(len)
                    dis.readFully(payload)
                    val ptsUs = ((((hdr[8].toLong() and 0xFF) shl 24) or
                        ((hdr[9].toLong() and 0xFF) shl 16) or
                        ((hdr[10].toLong() and 0xFF) shl 8) or
                        (hdr[11].toLong() and 0xFF)) * 1000L)

                    val inIdx = codec.dequeueInputBuffer(8_000L)
                    if (inIdx >= 0) {
                        val ib = codec.getInputBuffer(inIdx)
                        ib?.clear()
                        ib?.put(payload)
                        val isCfg = (hdr[3].toInt() and 2) != 0
                        codec.queueInputBuffer(inIdx, 0, len, ptsUs, if (isCfg) MediaCodec.BUFFER_FLAG_CODEC_CONFIG else 0)
                    } else {
                        dropped++
                    }

                    var outIdx = codec.dequeueOutputBuffer(info, 0L)
                    while (outIdx >= 0) {
                        codec.releaseOutputBuffer(outIdx, true)
                        frames++
                        winFrames++
                        outIdx = codec.dequeueOutputBuffer(info, 0L)
                    }
                    val now = System.currentTimeMillis()
                    if (now - winStart >= 1000L) {
                        val fps = winFrames * 1000.0 / (now - winStart)
                        winFrames = 0
                        winStart = now
                        onStats(fps, frames, dropped, "streaming")
                    }
                }
            } catch (t: Throwable) {
                if (running.get()) onStats(0.0, frames, dropped, "disconnected: ${t.javaClass.simpleName}")
            } finally {
                stopInternal()
            }
        }, "DockPanelDisplayDecoder")
        worker?.start()
    }

    fun stop() {
        running.set(false)
        try { socket?.close() } catch (_: Throwable) {}
        worker?.interrupt()
        worker = null
    }

    private fun stopInternal() {
        try { socket?.close() } catch (_: Throwable) {}
        socket = null
        try { decoder?.stop() } catch (_: Throwable) {}
        try { decoder?.release() } catch (_: Throwable) {}
        decoder = null
    }

    companion object {
        fun probeH264Decoder(): DecoderCapability? {
            return try {
                val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                for (info in list) {
                    if (info.isEncoder) continue
                    for (t in info.supportedTypes) {
                        if (t.equals("video/avc", ignoreCase = true)) {
                            val caps = info.getCapabilitiesForType(t)
                            val vc = caps.videoCapabilities
                            val hw = !info.name.startsWith("OMX.google.", ignoreCase = true)
                            if (hw) {
                                return DecoderCapability(
                                    codecName = info.name,
                                    isHardware = true,
                                    maxWidth = vc?.supportedWidths?.upper ?: 1280,
                                    maxHeight = vc?.supportedHeights?.upper ?: 720,
                                    adaptivePlayback = caps.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_AdaptivePlayback)
                                )
                            }
                        }
                    }
                }
                null
            } catch (_: Throwable) {
                null
            }
        }
    }
}
