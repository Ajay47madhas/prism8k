# Prism8K Player (Android — Snapdragon 8s Gen 4 Optimized)

A VLC-style Android video player built with **Kotlin**, **Jetpack Compose**, and **AndroidX Media3 (ExoPlayer 1.11.2)** designed for **8K @ 60fps**, **HDR10 / HDR10+ / HLG**, and **Dolby Vision** playback on **Snapdragon 8s Gen 4** devices.

## Key Capabilities

- **True 10-bit HDR & Dolby Vision Pipeline**:
  - Forces `ActivityInfo.COLOR_MODE_HDR` on the player window.
  - Uses `SurfaceView` (required by Android to preserve 10-bit HDR/Dolby Vision metadata without SDR tone-mapping).
  - Prioritizes Qualcomm Codec 2.0 (`c2.qti.*`) and Dolby Vision hardware decoders via `SnapdragonCodecSelector`.
  - Tuned 8K high-bitrate buffer (`DefaultLoadControl`) and seamless display refresh-rate matching (`VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS`).
- **VLC-Style Controls**:
  - Left-side swipe for brightness, right-side swipe for volume, horizontal drag to scrub, double-tap left/right for ±10s.
  - Audio track & subtitle selector + external `.srt`, `.vtt`, and `.ass` subtitle loader.
  - Playback speed (`0.25x` to `4.0x`), aspect ratio cycling (`Fit`, `Fill`, `Zoom`, `Fixed Width`, `Fixed Height`), screen lock, and Picture-in-Picture (PiP).
  - Live HUD badges displaying resolution (`8K`, `4K`), dynamic range (`Dolby Vision`, `HDR10`, `HLG`, `SDR`), codec (`HEVC`, `AV1`, `VP9`), framerate, and active MediaCodec name.
  - Built-in **8K / HDR Check** tab to inspect your phone's real `MediaCodecList` and display HDR capabilities.
  - Network stream support for HTTP/HTTPS, HLS (`.m3u8`), DASH (`.mpd`), and RTSP URLs.

## How to Build the APK Without Android Studio (Free Cloud Build)

1. Extract `Prism8KPlayer-Android.zip`.
2. Create a free repository on [GitHub](https://github.com/new) (can be private).
3. Upload everything inside the `Prism8KPlayer` folder (including the `.github` folder) to the root of that repository.
4. Open the **Actions** tab in your repo, select **Build Prism8K APK**, and wait ~2 minutes for the build to finish.
5. Download **Prism8KPlayer-APK** from the Artifacts section, unzip it on your phone, and tap `app-debug.apk` to install.

## How to Build & Install on Your Phone

1. Extract `Prism8KPlayer-Android.zip`.
2. Open the `Prism8KPlayer` folder in **Android Studio** (Ladybug or newer, JDK 17).
3. Let Gradle sync automatically (downloads Media3 1.11.2 and Compose dependencies).
4. Enable **USB Debugging** on your Snapdragon 8s Gen 4 phone and connect via USB.
5. Click **Run** (or build a release APK via **Build → Generate App Bundles or APKs → Build APKs**).

## Note on Dolby Vision & Optional FFmpeg Audio

- **Dolby Vision**: Snapdragon 8s Gen 4 includes hardware Dolby Vision decode, and this app routes Dolby Vision streams directly to the hardware decoder. Actual Dolby Vision rendering also depends on whether your phone manufacturer licensed Dolby Vision and shipped the Dolby Vision MediaCodec + HDR panel profile in firmware.
- **DTS / TrueHD / Exotic Audio**: Android's built-in decoders cover AAC, Opus, FLAC, AC-3, and E-AC-3 (Dolby Digital+ / Atmos where OEM-supported). If you need software decoding for DTS-HD MA or Dolby TrueHD in MKV files, you can add the optional `media3-decoder-ffmpeg` AAR built from the official `androidx/media` repository; `PrismPlayerFactory` already enables `EXTENSION_RENDERER_MODE_ON` / `PREFER` so it will pick it up automatically.
