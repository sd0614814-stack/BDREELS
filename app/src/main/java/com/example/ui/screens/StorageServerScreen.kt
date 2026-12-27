package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DeviceStorageSummary
import com.example.data.LanHealthResult
import com.example.data.LanServerClient
import com.example.data.LocalVideoStorageManager
import com.example.data.MobileServerState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg

@Composable
fun StorageServerScreen(
    storageSummary: DeviceStorageSummary,
    isAdmin: Boolean,
    mobileQuotaGb: Int,
    mobileServerState: MobileServerState,
    savedLanUrl: String,
    savedQuotaGb: Int,
    lanHealth: LanHealthResult?,
    isPingingLan: Boolean,
    onRefreshStorage: () -> Unit,
    onDeleteLocalFile: (String) -> Unit,
    onToggleMobileServer: () -> Unit,
    onUpdateMobileQuotaGb: (Int) -> Unit,
    onSaveAndTestLan: (url: String, quotaGb: Int) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val context = LocalContext.current
    var lanUrlInput by remember(savedLanUrl) { mutableStateOf(savedLanUrl) }
    var quotaSlider by remember(savedQuotaGb) { mutableFloatStateOf(savedQuotaGb.toFloat()) }
    var mobileQuotaSlider by remember(mobileQuotaGb) { mutableFloatStateOf(mobileQuotaGb.toFloat()) }
    var copiedSnippet by remember { mutableStateOf(false) }
    var copiedMobileUrl by remember { mutableStateOf(false) }
    var showPcNodeSection by remember { mutableStateOf(false) }

    val snippet = remember(quotaSlider.toInt()) {
        LanServerClient.companionServerSnippet(quotaSlider.toInt())
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_storage_node) else null

    val mobileQuotaBytes = mobileQuotaGb.toLong() * 1024L * 1024L * 1024L
    val mobileQuotaRatio = if (mobileQuotaBytes > 0L) {
        (storageSummary.bd6UsedBytes.toFloat() / mobileQuotaBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val mobileRemainingBytes = (mobileQuotaBytes - storageSummary.bd6UsedBytes).coerceAtLeast(0L)

    val usedRatio = if (storageSummary.deviceTotalBytes > 0L) {
        (storageSummary.bd6UsedBytes.toFloat() / storageSummary.deviceTotalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isAdmin) stringResource(R.string.storage_title) else "Phone Storage",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onRefreshStorage, modifier = Modifier.testTag("refresh_storage_button")) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh storage")
                }
            }
        }

        // Hero Banner
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .aspectRatio(16f / 9f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_storage_node,
                        contentDescription = "Local phone storage and PC D drive node illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to ObsidianBg.copy(alpha = 0.85f)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "0 MB Video on Cloud Server",
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldSecondary
                        )
                        Text(
                            text = "Each uploader stores shorts strictly on their own phone (100 MB max per short).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // This Phone's Storage Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Smartphone, contentDescription = null, tint = EmeraldSecondary)
                        Text("This Phone's Video Storage", style = MaterialTheme.typography.titleLarge)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("bd6shorts Used", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = LocalVideoStorageManager.formatBytes(storageSummary.bd6UsedBytes),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Phone Free Space", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = LocalVideoStorageManager.formatBytes(storageSummary.deviceFreeBytes),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { usedRatio.coerceAtLeast(if (storageSummary.bd6UsedBytes > 0) 0.03f else 0f) },
                        color = EmeraldSecondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
                    )
                    Text(
                        text = "${storageSummary.bd6FileCount} video(s) saved locally • Per-short hard cap: 100.0 MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (isAdmin) {
            // Admin-only: Built-in 5 GB Mobile Server (This Phone — No PC or Node.js needed!)
            item {
            val isRunning = mobileServerState.isRunning
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (isRunning) EmeraldSecondary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiTethering,
                                contentDescription = null,
                                tint = if (isRunning) EmeraldSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text("Mobile Server (This Phone)", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "No PC or Node.js needed • $mobileQuotaGb GB limit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (isRunning) EmeraldSecondary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = if (isRunning) "ONLINE" else "OFF",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRunning) EmeraldSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // 5 GB Quota usage bar
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${LocalVideoStorageManager.formatBytes(storageSummary.bd6UsedBytes)} / $mobileQuotaGb.00 GB",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldSecondary
                            )
                            Text(
                                text = "${LocalVideoStorageManager.formatBytes(mobileRemainingBytes)} free",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { mobileQuotaRatio.coerceAtLeast(if (storageSummary.bd6UsedBytes > 0) 0.02f else 0f) },
                            color = if (mobileQuotaRatio > 0.9f) CoralPrimary else EmeraldSecondary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp))
                        )
                    }

                    // Adjustable Mobile Server Quota slider (default 5 GB)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Phone Server Quota", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${mobileQuotaSlider.toInt()} GB",
                                fontFamily = MonoFontFamily,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = mobileQuotaSlider,
                            onValueChange = { mobileQuotaSlider = it },
                            onValueChangeFinished = { onUpdateMobileQuotaGb(mobileQuotaSlider.toInt()) },
                            valueRange = 1f..50f,
                            steps = 48,
                            colors = SliderDefaults.colors(thumbColor = EmeraldSecondary, activeTrackColor = EmeraldSecondary)
                        )
                    }

                    if (isRunning && mobileServerState.serverUrl.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = ObsidianBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mobileServerState.serverUrl,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 13.sp,
                                        color = EmeraldSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Port ${mobileServerState.port} • ${mobileServerState.requestsServed} ping(s) served",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("mobile_server_url", mobileServerState.serverUrl))
                                        copiedMobileUrl = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("copy_mobile_server_url_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy mobile server URL", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (copiedMobileUrl) "Copied" else "Copy")
                                }
                            }
                        }
                    }

                    if (!mobileServerState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = mobileServerState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralPrimary
                        )
                    }

                    Button(
                        onClick = onToggleMobileServer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRunning) MaterialTheme.colorScheme.surfaceContainerHigh else EmeraldSecondary,
                            contentColor = if (isRunning) Color.White else MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("toggle_mobile_server_button")
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isRunning) "Stop Mobile Server" else "Start $mobileQuotaGb GB Mobile Server",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Runs while bd6shorts is open on this phone. Uploads stop automatically if stored shorts reach $mobileQuotaGb GB (max 100 MB per short).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Optional D:\ Drive PC Node Config Card (collapsible so screen stays clean)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Dns, contentDescription = null, tint = AmberWarning)
                            Text("PC D:\\ Drive Node (Optional)", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(
                            onClick = { showPcNodeSection = !showPcNodeSection },
                            modifier = Modifier.testTag("toggle_pc_node_section_button")
                        ) {
                            Icon(
                                imageVector = if (showPcNodeSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showPcNodeSection) "Collapse PC node section" else "Expand PC node section"
                            )
                        }
                    }

                    if (showPcNodeSection) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.d_drive_honest_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    OutlinedTextField(
                        value = lanUrlInput,
                        onValueChange = { lanUrlInput = it },
                        label = { Text("PC LAN Server URL") },
                        placeholder = { Text("http://192.168.1.50:8080") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("lan_server_url_input")
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Target D:\\ Drive Quota", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${quotaSlider.toInt()} GB",
                                fontFamily = MonoFontFamily,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = quotaSlider,
                            onValueChange = { quotaSlider = it },
                            valueRange = 5f..100f,
                            steps = 18,
                            colors = SliderDefaults.colors(thumbColor = EmeraldSecondary, activeTrackColor = EmeraldSecondary)
                        )
                    }

                    Button(
                        onClick = { onSaveAndTestLan(lanUrlInput, quotaSlider.toInt()) },
                        enabled = !isPingingLan,
                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("test_lan_server_button")
                    ) {
                        if (isPingingLan) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Testing /health…")
                        } else {
                            Text("Save & Test D:\\ Node Connection", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (lanHealth != null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (lanHealth.reachable) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (lanHealth.reachable) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (lanHealth.reachable) EmeraldSecondary else CoralPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = lanHealth.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (lanHealth.reachable) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Companion Node.js snippet for Windows D:\bd6shorts_server
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = ObsidianBg
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "D:\\bd6shorts_server\\server.js",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = EmeraldSecondary
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("bd6shorts_server", snippet))
                                        copiedSnippet = true
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("copy_server_snippet_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (copiedSnippet) "Copied!" else "Copy")
                                }
                            }
                            Text(
                                text = snippet,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    }
                }
            }
            }
        } else {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldSecondary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Connected to bd6shorts Server", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Your account is registered to the central bd6shorts server. Only the app admin runs the server; your videos stay stored on this phone (max 100 MB each).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Local video files list
        item {
            Text(
                text = "Local Video Files (${storageSummary.localFiles.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).padding(top = 4.dp)
            )
        }

        if (storageSummary.localFiles.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                ) {
                    Text(
                        text = "No videos saved on this phone yet. Shorts you upload will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(storageSummary.localFiles, key = { it.fileName }) { fileInfo ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            if (fileInfo.thumbnailFile != null) {
                                AsyncImage(
                                    model = fileInfo.thumbnailFile,
                                    contentDescription = fileInfo.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.VideoFile, contentDescription = null, tint = EmeraldSecondary)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fileInfo.fileName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = LocalVideoStorageManager.formatBytes(fileInfo.sizeBytes),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSecondary
                            )
                        }
                        IconButton(
                            onClick = { onDeleteLocalFile(fileInfo.fileName) },
                            modifier = Modifier.testTag("delete_local_file_${fileInfo.fileName}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete local video",
                                tint = CoralPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
