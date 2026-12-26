package com.prism8k.player.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prism8k.player.model.DeviceHardwareReport
import com.prism8k.player.model.LocalVideoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    videos: List<LocalVideoItem>,
    hasStoragePermission: Boolean,
    hardwareReport: DeviceHardwareReport,
    onRequestPermission: () -> Unit,
    onRefreshVideos: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onPlayVideo: (Uri, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showStreamDialog by remember { mutableStateOf(false) }
    var streamUrl by remember { mutableStateOf("") }

    Scaffold(
        containerColor = Color(0xFF0A0C10),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Prism8K Player", fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            text = "8K HDR • Dolby Vision • ${hardwareReport.socModel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4CC9F0)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF10141D)),
                actions = {
                    IconButton(onClick = onOpenFilePicker) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Open File", tint = Color.White)
                    }
                    IconButton(onClick = { showStreamDialog = true }) {
                        Icon(Icons.Default.Link, contentDescription = "Open Stream URL", tint = Color.White)
                    }
                    IconButton(onClick = onRefreshVideos) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = onOpenFilePicker,
                    containerColor = Color(0xFF4CC9F0),
                    contentColor = Color(0xFF06080D)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Pick Video File")
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF10141D)) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                    label = { Text("Videos") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Memory, contentDescription = null) },
                    label = { Text("8K / HDR Check") }
                )
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            VideoListTab(
                modifier = Modifier.padding(innerPadding),
                videos = videos,
                hasStoragePermission = hasStoragePermission,
                onRequestPermission = onRequestPermission,
                onOpenFilePicker = onOpenFilePicker,
                onOpenStream = { showStreamDialog = true },
                onPlayVideo = onPlayVideo
            )
        } else {
            HardwareReportTab(
                modifier = Modifier.padding(innerPadding),
                report = hardwareReport
            )
        }
    }

    if (showStreamDialog) {
        AlertDialog(
            onDismissRequest = { showStreamDialog = false },
            title = { Text("Open Network Stream") },
            text = {
                Column {
                    Text(
                        "Enter an HTTP/HTTPS, HLS (.m3u8), DASH (.mpd), or RTSP stream URL:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        singleLine = true,
                        placeholder = { Text("https://.../stream.m3u8") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = streamUrl.trim()
                        if (trimmed.isNotEmpty()) {
                            showStreamDialog = false
                            onPlayVideo(Uri.parse(trimmed), trimmed.substringAfterLast("/").ifBlank { "Network Stream" })
                        }
                    }
                ) { Text("Play") }
            },
            dismissButton = {
                TextButton(onClick = { showStreamDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VideoListTab(
    modifier: Modifier,
    videos: List<LocalVideoItem>,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenStream: () -> Unit,
    onPlayVideo: (Uri, String) -> Unit
) {
    if (!hasStoragePermission && videos.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "Grant video library access or pick any file directly",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onRequestPermission) { Text("Allow Media Access") }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenFilePicker) { Text("Browse Storage / USB-C") }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onOpenStream) { Text("Play Network Stream URL") }
        }
        return
    }

    if (videos.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("No local videos indexed yet", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onOpenFilePicker) { Text("Open Any Video File") }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(videos, key = { it.id }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayVideo(item.uri, item.title) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF141926)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(Color(0xFF1F2937), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PlayCircleFilled,
                            contentDescription = null,
                            tint = Color(0xFF4CC9F0),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(4.dp))
                        val res = resolutionBadge(item.width, item.height)
                        val meta = listOfNotNull(
                            formatDuration(item.durationMs),
                            res.takeIf { it.isNotBlank() },
                            formatFileSize(item.sizeBytes).takeIf { it.isNotBlank() },
                            item.folderName
                        ).joinToString(" • ")
                        Text(
                            text = meta,
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareReportTab(
    modifier: Modifier,
    report: DeviceHardwareReport
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF141926))) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Device & Display HDR Capabilities", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("SoC: ${report.socModel}", color = Color(0xFF4CC9F0))
                    Spacer(Modifier.height(6.dp))
                    val hdrText = if (report.displayHdrModes.isEmpty()) {
                        "SDR only reported by panel"
                    } else {
                        report.displayHdrModes.joinToString(" • ")
                    }
                    Text("Display HDR: $hdrText", color = Color(0xFFE2E8F0))
                }
            }
        }

        item {
            Text(
                "Hardware & Software Video Decoders",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(report.codecs) { codec ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF141926))) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(codec.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${shortCodecLabel(codec.mimeType)} • Max ${codec.maxWidth}x${codec.maxHeight}",
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = if (codec.isHardware) Color(0xFF0F766E) else Color(0xFF475569),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (codec.isHardware) "HW" else "SW",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (codec.supports8K) {
                            Surface(color = Color(0xFF7C3AED), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "8K",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
