package com.prism8k.player.engine

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import com.prism8k.player.model.DecoderMode

/**
 * Custom MediaCodecSelector tuned for Qualcomm Snapdragon 8s Gen 4 (and other
 * Snapdragon 8-series SoCs).
 *
 * In HW_PLUS mode, Qualcomm Codec 2.0 (c2.qti.*) and Dolby Vision hardware
 * decoders are ranked ahead of generic software codecs (c2.android.*, OMX.google.*)
 * so 8K HEVC/AV1/VP9 and 10-bit Dolby Vision / HDR10+ streams stay strictly on
 * the hardware video engine.
 */
@OptIn(UnstableApi::class)
class SnapdragonCodecSelector(
    private val decoderMode: DecoderMode
) : MediaCodecSelector {

    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean
    ): MutableList<MediaCodecInfo> {
        val allDecoders = MediaCodecUtil.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder
        ).toMutableList()

        if (allDecoders.size <= 1) return allDecoders

        return when (decoderMode) {
            DecoderMode.HW_PLUS -> allDecoders.sortedBy { codecPriorityScore(it) }.toMutableList()
            DecoderMode.HW_STANDARD -> allDecoders
            DecoderMode.SW_FALLBACK -> allDecoders.sortedByDescending { codecPriorityScore(it) }.toMutableList()
        }
    }

    private fun codecPriorityScore(info: MediaCodecInfo): Int {
        val name = info.name.lowercase()
        return when {
            // Dolby Vision hardware decoder on OEM-licensed Snapdragon devices
            name.contains("dolby") && !name.contains("sw") -> 0
            // Qualcomm Codec 2.0 hardware decoders (Snapdragon 8s Gen 4 native pipeline)
            name.startsWith("c2.qti.") && !name.contains(".sw.") -> 1
            // Legacy Qualcomm OMX hardware decoders
            name.startsWith("omx.qcom.") -> 2
            // Any other vendor hardware-accelerated decoder
            info.hardwareAccelerated -> 3
            // Android software decoders (dav1d, libvpx, HEVC SW)
            name.startsWith("c2.android.") -> 10
            name.startsWith("omx.google.") -> 11
            else -> 8
        }
    }
}
