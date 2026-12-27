package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AuthorizedDevice
import com.example.data.DeviceStorageSummary
import com.example.data.LocalVideoStorageManager
import com.example.data.ShortItem
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserBookmark
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userAccountState: UiState<UserAccount?>,
    devicesState: UiState<List<AuthorizedDevice>>,
    myShortsState: UiState<List<ShortItem>>,
    bookmarks: List<UserBookmark>,
    storageSummary: DeviceStorageSummary,
    currentDeviceId: String,
    isPinEnabled: Boolean,
    storageManager: LocalVideoStorageManager,
    onEditProfile: (displayName: String, handle: String, bio: String) -> Unit,
    onDeleteShort: (ShortItem) -> Unit,
    onRevokeDevice: (String) -> Unit,
    onReauthorizeDevice: (String) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit,
    isAdmin: Boolean = false,
    onOpenAdmin: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val account = (userAccountState as? UiState.Success)?.data
    val myShorts = (myShortsState as? UiState.Success)?.data ?: emptyList()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val totalLikes = myShorts.sumOf { it.likesCount }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Shorts, 1 = Saved
    var showEditDialog by remember { mutableStateOf(false) }
    var showDevicesSheet by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 155.dp),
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Profile", style = MaterialTheme.typography.headlineLarge)
                    Row {
                        IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit profile")
                        }
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.sign_out))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CoralPrimary, EmeraldSecondary)))
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (account?.displayName ?: "B").take(1).uppercase(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp),
                        color = Color.White
                    )
                }

                Text(
                    text = account?.displayName ?: "bd6shorts Creator",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "@${account?.handle ?: "creator"}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = EmeraldSecondary.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(15.dp))
                        Text(
                            text = stringResource(R.string.device_authorized_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldSecondary
                        )
                    }
                }

                if (!account?.bio.isNullOrBlank()) {
                    Text(
                        text = account?.bio.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Stats row
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ProfileStat("${myShorts.size}", "Shorts")
                        ProfileStat("$totalLikes", "Likes")
                        ProfileStat(LocalVideoStorageManager.formatBytes(storageSummary.bd6UsedBytes), "Phone Used")
                    }
                }

                // Device Authorization & Security card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = EmeraldSecondary)
                                Column {
                                    Text("Device PIN Lock", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (isPinEnabled) "Protected with 4-digit PIN" else "Optional extra lock on this phone",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = isPinEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) showPinDialog = true else onDisablePin()
                                },
                                modifier = Modifier.testTag("pin_lock_switch")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showDevicesSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("manage_devices_button")
                            ) {
                                Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Devices (${devices.size})")
                            }
                            if (isPinEnabled) {
                                Button(
                                    onClick = onLockNow,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("lock_now_button")
                                ) {
                                    Text("Lock Now", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (isAdmin) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = EmeraldSecondary.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Admin console",
                                    tint = EmeraldSecondary
                                )
                                Column {
                                    Text("Admin Console", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Moderate shorts, verify creators & manage admins",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onOpenAdmin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldSecondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("open_admin_console_button")
                            ) {
                                Text("Open", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // My Shorts / Saved tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("My Shorts (${myShorts.size})") },
                        modifier = Modifier.testTag("profile_tab_my_shorts")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Saved (${bookmarks.size})") },
                        leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("profile_tab_saved")
                    )
                }
            }
        }

        if (selectedTab == 0) {
            if (myShorts.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "You haven't uploaded any shorts yet. Tap + to publish your first video (max 100 MB).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(myShorts, key = { it.id }) { item ->
                    val thumb = remember(item.localFileName) { storageManager.getThumbnailFile(item.localFileName) }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.aspectRatio(9f / 13f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (thumb != null) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = item.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Smartphone, contentDescription = null, tint = EmeraldSecondary)
                                }
                            }
                            IconButton(
                                onClick = { onDeleteShort(item) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("profile_delete_short_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete short",
                                    tint = CoralPrimary
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = item.caption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = CoralPrimary, modifier = Modifier.size(12.dp))
                                    Text("${item.likesCount}", fontFamily = MonoFontFamily, fontSize = 10.sp, color = Color.White)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        LocalVideoStorageManager.formatBytes(item.fileSizeBytes),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = EmeraldSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (bookmarks.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No saved shorts yet. Tap the bookmark icon on any short in the feed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(bookmarks, key = { it.shortId }) { bm ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("@${bm.authorHandle}", style = MaterialTheme.typography.labelLarge, color = EmeraldSecondary)
                            Text(bm.caption, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text(
                                LocalVideoStorageManager.formatBytes(bm.fileSizeBytes),
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(account?.displayName ?: "") }
        var handle by remember { mutableStateOf(account?.handle ?: "") }
        var bio by remember { mutableStateOf(account?.bio ?: "") }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = handle, onValueChange = { handle = it.take(32) }, label = { Text("Handle") }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it.take(200) }, label = { Text("Bio") }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditProfile(name, handle, bio)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            confirmButton = {},
            text = {
                SetPinDialogContent(
                    onSavePin = { pin ->
                        onSetPin(pin)
                        showPinDialog = false
                    },
                    onDismiss = { showPinDialog = false }
                )
            }
        )
    }

    if (showDevicesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDevicesSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Authorized Devices", style = MaterialTheme.typography.titleLarge)
                if (devices.isEmpty()) {
                    Text("Registering this device…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    devices.forEach { dev ->
                        val isCurrent = dev.deviceId == currentDeviceId
                        val isAuthorized = dev.status == "AUTHORIZED"
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isCurrent) androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.deviceName + if (isCurrent) " (This Phone)" else "",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${dev.androidVersion} • ${dev.status}",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = if (isAuthorized) EmeraldSecondary else CoralPrimary
                                    )
                                }
                                if (isAuthorized) {
                                    OutlinedButton(onClick = { onRevokeDevice(dev.deviceId) }) {
                                        Text("Revoke")
                                    }
                                } else {
                                    Button(
                                        onClick = { onReauthorizeDevice(dev.deviceId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = MaterialTheme.colorScheme.onSecondary)
                                    ) {
                                        Text("Authorize")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
