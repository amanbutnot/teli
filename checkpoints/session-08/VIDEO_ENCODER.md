# Session 08 — Video Encoder & Android Decoder Notes

## VideoToolbox (`DockPanelDisplayCapture.swift`)
- Codec: `kCMVideoCodecType_H264`
- Profile: `kVTProfileLevel_H264_Baseline_3_1` (universal API 23 hardware compatibility)
- Real-time: `kVTCompressionPropertyKey_RealTime = true`
- Reordering: `kVTCompressionPropertyKey_AllowFrameReordering = false` (zero B-frame latency)
- Keyframe cadence: `fps × 2`

## Android MediaCodec (`DisplayStreamClient.kt`)
Verified live on **Vivo 1609** (`/system/etc/media_codecs_mediatek_video.xml`):
- Hardware decoder: **`OMX.MTK.VIDEO.DECODER.AVC`** (`video/avc`)
- Resolution range: `64×64` → **`1920×1088`**
- Features: `adaptive-playback`, `can-swap-width-height`
- Physical display refresh: **`61.02 Hz`** (`1280×720` landscape)
- Dequeue timeout: `8 ms` input, non-blocking `0 ms` output with immediate `releaseOutputBuffer(outIdx, true)` for lowest latency.
