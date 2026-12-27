package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminRecord
import com.example.data.LocalVideoStorageManager
import com.example.data.PublicProfile
import com.example.data.ROOT_ADMIN_EMAIL
import com.example.data.ShortItem
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.MonoFontFamily

@Composable
fun AdminDashboardScreen(
    shorts: List<ShortItem>,
    profiles: List<PublicProfile>,
    admins: List<AdminRecord>,
    currentUserId: String,
    onDeleteShort: (ShortItem) -> Unit,
    onToggleCreatorVerified: (PublicProfile) -> Unit,
    onAddAdmin: (uid: String, email: String) -> Unit,
    onRemoveAdmin: (uid: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Shorts, 1 = Creators, 2 = Admins
    var showAddAdminDialog by remember { mutableStateOf(false) }

    val totalTrackedBytes = remember(shorts) { shorts.sumOf { it.fileSizeBytes } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = EmeraldSecondary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Admin Console",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://console.firebase.google.com/")
                    )
                    context.startActivity(intent)
                },
                modifier = Modifier.testTag("open_firebase_console_button")
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = "Open Firebase Console", tint = EmeraldSecondary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Metrics row
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Root Admin: $ROOT_ADMIN_EMAIL",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = EmeraldSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AdminStat("${shorts.size}", "Shorts")
                            AdminStat("${profiles.size}", "Creators")
                            AdminStat(LocalVideoStorageManager.formatBytes(totalTrackedBytes), "Phone Video")
                            AdminStat("${admins.size + 1}", "Admins")
                        }
                    }
                }
            }

            // Tab Chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Shorts") },
                        modifier = Modifier.testTag("admin_tab_shorts")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Creators") },
                        modifier = Modifier.testTag("admin_tab_creators")
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("Admins") },
                        modifier = Modifier.testTag("admin_tab_admins")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (shorts.isEmpty()) {
                        item {
                            Text(
                                "No shorts found yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else {
                        items(shorts, key = { it.id }) { item ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = item.caption,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${item.authorHandle} • ${item.visibility.uppercase()} • ${LocalVideoStorageManager.formatBytes(item.fileSizeBytes)}",
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteShort(item) },
                                        modifier = Modifier.testTag("admin_delete_short_${item.id}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove short", tint = CoralPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    items(profiles, key = { it.userId }) { profile ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("@${profile.handle}", style = MaterialTheme.typography.titleMedium)
                                        if (profile.deviceVerified) {
                                            Icon(Icons.Default.VerifiedUser, contentDescription = "Verified", tint = EmeraldSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = "${profile.displayName} • UID: ${profile.userId.take(10)}…",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onToggleCreatorVerified(profile) },
                                    modifier = Modifier.testTag("admin_verify_${profile.userId}")
                                ) {
                                    Text(if (profile.deviceVerified) "Unverify" else "Verify")
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        Button(
                            onClick = { showAddAdminDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(50.dp).testTag("add_admin_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Co-Admin", fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(ROOT_ADMIN_EMAIL, style = MaterialTheme.typography.titleMedium, color = EmeraldSecondary)
                                Text("Root Admin (verified Google account)", style = MaterialTheme.typography.bodySmall)
                                Text("Your UID: $currentUserId", fontFamily = MonoFontFamily, fontSize = 10.sp)
                            }
                        }
                    }
                    items(admins, key = { it.userId }) { admin ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(admin.email, style = MaterialTheme.typography.titleMedium)
                                    Text("UID: ${admin.userId}", fontFamily = MonoFontFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onRemoveAdmin(admin.userId) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Revoke admin", tint = CoralPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAdminDialog) {
        var uid by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAdminDialog = false },
            title = { Text("Add Co-Admin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the user's Firebase UID (shown in their Profile/Admin view or Firebase Console) and email.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Firebase UID") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAdmin(uid, email)
                        showAddAdminDialog = false
                    },
                    enabled = uid.isNotBlank() && email.contains("@"),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White)
                ) { Text("Grant Admin") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAdminDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = MonoFontFamily, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
