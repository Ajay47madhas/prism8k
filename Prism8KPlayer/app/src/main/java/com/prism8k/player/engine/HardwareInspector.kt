package com.prism8k.player.engine

import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import com.prism8k.player.model.CodecCapabilityInfo
import com.prism8k.player.model.DeviceHardwareReport

object HardwareInspector {

    private val targetVideoMimes = setOf(
        "video/dolby-vision",
        "video/hevc",
        "video/av01",
        "video/x-vnd.on2.vp9",
        "video/avc"
    )

    fun inspect(context: Context, display: Display?): DeviceHardwareReport {
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim()
        } else {
            Build.HARDWARE
        }

        val hdrModes = buildList {
            val supported = display?.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
            for (type in supported) {
                when (type) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> add("Dolby Vision")
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> add("HDR10")
                    Display.HdrCapabilities.HDR_TYPE_HLG -> add("HLG")
                    else -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            type == Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS
                        ) {
                            add("HDR10+")
                        }
                    }
                }
            }
        }.distinct()

        val codecList = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
        val codecs = mutableListOf<CodecCapabilityInfo>()

        for (info in codecList) {
            if (info.isEncoder) continue
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                    !info.name.startsWith("c2.android.", ignoreCase = true)
            }

            for (mime in info.supportedTypes) {
                val lowerMime = mime.lowercase()
                if (lowerMime !in targetVideoMimes) continue
                val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull() ?: continue
                val videoCaps = caps.videoCapabilities ?: continue
                val maxW = videoCaps.supportedWidths.upper
                val maxH = videoCaps.supportedHeights.upper
                codecs.add(
                    CodecCapabilityInfo(
                        name = info.name,
                        mimeType = lowerMime,
                        isHardware = isHw,
                        maxWidth = maxW,
                        maxHeight = maxH,
                        supports8K = (maxW >= 7680 && maxH >= 4320) || (maxW >= 4320 && maxH >= 7680)
                    )
                )
            }
        }

        val sorted = codecs.sortedWith(
            compareByDescending<CodecCapabilityInfo> { it.isHardware }
                .thenByDescending { it.supports8K }
                .thenBy { it.mimeType }
                .thenBy { it.name }
        )

        return DeviceHardwareReport(
            socModel = socModel.ifBlank { Build.MODEL },
            displayHdrModes = hdrModes,
            codecs = sorted
        )
    }
}
