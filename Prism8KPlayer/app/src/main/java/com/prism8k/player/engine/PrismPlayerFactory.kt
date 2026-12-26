package com.prism8k.player.engine

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.prism8k.player.model.DecoderMode

/**
 * Builds an ExoPlayer instance configured for high-bitrate 8K HDR / Dolby Vision
 * playback on Snapdragon 8s Gen 4 devices.
 */
@OptIn(UnstableApi::class)
object PrismPlayerFactory {

    fun create(context: Context, decoderMode: DecoderMode): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(context).apply {
            setMediaCodecSelector(SnapdragonCodecSelector(decoderMode))
            setEnableDecoderFallback(true)
            setExtensionRendererMode(
                when (decoderMode) {
                    DecoderMode.SW_FALLBACK -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
        }

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                // Allow up to 8K UHD (7680x4320) without artificial cap
                .setMaxVideoSize(7680, 4320)
                .setMaxVideoFrameRate(120)
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .build()
        }

        // Larger buffer target for high-bitrate 8K HDR files & Wi-Fi 7 streams
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
            .build()
    }
}
