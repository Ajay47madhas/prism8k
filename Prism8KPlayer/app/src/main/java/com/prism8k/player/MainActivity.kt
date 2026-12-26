package com.prism8k.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.prism8k.player.data.LocalVideoRepository
import com.prism8k.player.engine.HardwareInspector
import com.prism8k.player.model.DecoderMode
import com.prism8k.player.model.LocalVideoItem
import com.prism8k.player.ui.LibraryScreen
import com.prism8k.player.ui.PlayerScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var activeUri by mutableStateOf<Uri?>(null)
    private var activeTitle by mutableStateOf("")
    private var isInPip by mutableStateOf(false)
    private var hasPermission by mutableStateOf(false)
    private var localVideos by mutableStateOf<List<LocalVideoItem>>(emptyList())
    private var decoderMode by mutableStateOf(DecoderMode.HW_PLUS)

    private val videoPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) refreshLocalLibrary()
    }

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            activeUri = uri
            activeTitle = uri.lastPathSegment?.substringAfterLast("/") ?: "Selected Video"
            setImmersiveMode(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enable true 10-bit HDR / Dolby Vision window color mode
        window.colorMode = ActivityInfo.COLOR_MODE_HDR
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        hasPermission = ContextCompat.checkSelfPermission(
            this,
            videoPermission
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            refreshLocalLibrary()
        }

        handleIncomingIntent(intent)

        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        val hardwareReport = HardwareInspector.inspect(this, currentDisplay)

        setContent {
            val colors = remember {
                darkColorScheme(
                    primary = Color(0xFF4CC9F0),
                    secondary = Color(0xFF7C3AED),
                    background = Color(0xFF0A0C10),
                    surface = Color(0xFF141926)
                )
            }

            MaterialTheme(colorScheme = colors) {
                val uri = activeUri
                LaunchedEffect(uri) {
                    setImmersiveMode(uri != null)
                }

                if (uri != null) {
                    PlayerScreen(
                        mediaUri = uri,
                        mediaTitle = activeTitle,
                        initialDecoderMode = decoderMode,
                        isInPipMode = isInPip,
                        onBack = {
                            activeUri = null
                            setImmersiveMode(false)
                        },
                        onEnterPip = { width, height ->
                            enterVideoPip(width, height)
                        },
                        onDecoderModeChanged = { decoderMode = it }
                    )
                } else {
                    LibraryScreen(
                        videos = localVideos,
                        hasStoragePermission = hasPermission,
                        hardwareReport = hardwareReport,
                        onRequestPermission = { permissionLauncher.launch(videoPermission) },
                        onRefreshVideos = { refreshLocalLibrary() },
                        onOpenFilePicker = { filePickerLauncher.launch(arrayOf("video/*", "application/octet-stream")) },
                        onPlayVideo = { targetUri, title ->
                            activeUri = targetUri
                            activeTitle = title
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            activeUri = intent.data
            activeTitle = intent.data?.lastPathSegment?.substringAfterLast("/") ?: "Video"
        }
    }

    private fun refreshLocalLibrary() {
        CoroutineScope(Dispatchers.Main).launch {
            localVideos = LocalVideoRepository(this@MainActivity).loadVideos()
        }
    }

    private fun enterVideoPip(width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val ratio = (safeW.toFloat() / safeH.toFloat()).coerceIn(0.42f, 2.38f)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((ratio * 100).toInt(), 100))
            .build()
        enterPictureInPictureMode(params)
    }

    private fun setImmersiveMode(immersive: Boolean) {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
