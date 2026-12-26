package com.prism8k.player.model

import android.net.Uri

data class LocalVideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val folderName: String
)

enum class DecoderMode(val label: String, val subtitle: String) {
    HW_PLUS("HW+ (Qualcomm C2)", "Prioritize Snapdragon hardware decoders for 8K & Dolby Vision"),
    HW_STANDARD("HW Standard", "Default Android MediaCodec selection"),
    SW_FALLBACK("SW Fallback", "Prefer software decoding when hardware fails on exotic files")
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    FIXED_WIDTH("Fixed Width"),
    FIXED_HEIGHT("Fixed Height")
}

data class ActivePlaybackStats(
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val videoMime: String = "",
    val hdrFormat: String = "SDR",
    val decoderName: String = "",
    val audioCodec: String = "",
    val bitrateBps: Int = 0
)

data class CodecCapabilityInfo(
    val name: String,
    val mimeType: String,
    val isHardware: Boolean,
    val maxWidth: Int,
    val maxHeight: Int,
    val supports8K: Boolean
)

data class DeviceHardwareReport(
    val socModel: String,
    val displayHdrModes: List<String>,
    val codecs: List<CodecCapabilityInfo>
)
