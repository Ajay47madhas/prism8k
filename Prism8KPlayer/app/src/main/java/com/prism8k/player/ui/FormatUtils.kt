package com.prism8k.player.ui

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.util.Locale
import kotlin.math.abs

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatSeekDelta(deltaMs: Long): String {
    val sign = if (deltaMs >= 0) "+" else "-"
    return "$sign${formatDuration(abs(deltaMs))}"
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(Locale.US, "%.2f GB", gb)
    } else {
        val mb = bytes / (1024.0 * 1024.0)
        String.format(Locale.US, "%.1f MB", mb)
    }
}

fun resolutionBadge(width: Int, height: Int): String {
    val maxDim = maxOf(width, height)
    return when {
        maxDim >= 7200 -> "8K"
        maxDim >= 3600 -> "4K"
        maxDim >= 2400 -> "1440p"
        maxDim >= 1800 -> "1080p"
        maxDim >= 1200 -> "720p"
        maxDim > 0 -> "${height}p"
        else -> ""
    }
}

@OptIn(UnstableApi::class)
fun detectHdrLabel(format: Format?): String {
    if (format == null) return "SDR"
    val mime = format.sampleMimeType.orEmpty().lowercase()
    val codecs = format.codecs.orEmpty().lowercase()
    if (mime == MimeTypes.VIDEO_DOLBY_VISION ||
        codecs.startsWith("dvhe") ||
        codecs.startsWith("dvh1") ||
        codecs.startsWith("dav1")
    ) {
        return "Dolby Vision"
    }

    val colorInfo: ColorInfo = format.colorInfo ?: return "SDR"
    return when (colorInfo.colorTransfer) {
        C.COLOR_TRANSFER_ST2084 -> {
            if (colorInfo.hdrStaticInfo != null) "HDR10 / PQ" else "HDR10"
        }
        C.COLOR_TRANSFER_HLG -> "HLG HDR"
        else -> "SDR"
    }
}

fun shortCodecLabel(mime: String?): String {
    return when (mime?.lowercase()) {
        "video/dolby-vision" -> "Dolby Vision"
        "video/hevc" -> "HEVC (H.265)"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/avc" -> "H.264"
        "audio/eac3-joc" -> "Dolby Atmos"
        "audio/eac3" -> "Dolby Digital+"
        "audio/ac3" -> "Dolby Digital"
        "audio/vnd.dts", "audio/vnd.dts.hd" -> "DTS"
        "audio/mp4a-latm" -> "AAC"
        "audio/opus" -> "Opus"
        "audio/flac" -> "FLAC"
        else -> mime?.substringAfter("/")?.uppercase() ?: "Unknown"
    }
}
