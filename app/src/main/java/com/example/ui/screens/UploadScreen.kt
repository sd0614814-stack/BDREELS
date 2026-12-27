package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LocalVideoStorageManager
import com.example.data.MAX_PHOTOS_PER_USER
import com.example.data.MAX_VIDEO_BYTES
import com.example.ui.UploadStatus
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.MonoFontFamily

@Composable
fun UploadScreen(
    uploadStatus: UploadStatus,
    myPhotoCount: Int = 0,
    onVideoPicked: (android.net.Uri) -> Unit,
    onPhotoPicked: (android.net.Uri) -> Unit = {},
    onClearPending: () -> Unit,
    onPublishShort: (caption: String, hashtags: String, audio: String, visibility: String) -> Unit,
    onPublishedNavigateFeed: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    var caption by remember { mutableStateOf("") }
    var hashtags by remember { mutableStateOf("bd6shorts") }
    var audioTitle by remember { mutableStateOf("Original Audio") }
    var visibility by remember { mutableStateOf("public") }
    var isPhotoMode by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onVideoPicked(uri)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPhotoPicked(uri)
    }

    LaunchedEffect(uploadStatus) {
        if (uploadStatus is UploadStatus.Published) {
            caption = ""
            hashtags = "bd6shorts"
            audioTitle = "Original Audio"
            onClearPending()
            onPublishedNavigateFeed()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.upload_title),
                    style = MaterialTheme.typography.headlineLarge
                )
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = EmeraldSecondary.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "MAX 100 MB",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Phone-only policy banner
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Smartphone,
                        contentDescription = null,
                        tint = EmeraldSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stored Strictly on Your Phone",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Videos up to 100 MB stay inside your own device storage. Only caption & metadata sync to the social feed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Media Type Switcher: Video (100 MB) vs Photo (Max 5 per user)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !isPhotoMode,
                    onClick = { isPhotoMode = false },
                    leadingIcon = { Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Video (100 MB)") },
                    modifier = Modifier.testTag("upload_mode_video_chip")
                )
                FilterChip(
                    selected = isPhotoMode,
                    onClick = { isPhotoMode = true },
                    leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Photo ($myPhotoCount/$MAX_PHOTOS_PER_USER)") },
                    modifier = Modifier.testTag("upload_mode_photo_chip")
                )
            }

            // Picker / Status Area
            when (uploadStatus) {
                is UploadStatus.Idle -> {
                    val photoLimitReached = isPhotoMode && myPhotoCount >= MAX_PHOTOS_PER_USER
                    val remainingPhotos = (MAX_PHOTOS_PER_USER - myPhotoCount).coerceAtLeast(0)
                    Surface(
                        onClick = {
                            if (isPhotoMode) {
                                if (!photoLimitReached) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            } else {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        },
                        enabled = !photoLimitReached,
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.5.dp,
                            if (photoLimitReached) MaterialTheme.colorScheme.outline else CoralPrimary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .testTag(if (isPhotoMode) "pick_photo_button" else "pick_video_button")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    photoLimitReached -> Icons.Default.ErrorOutline
                                    isPhotoMode -> Icons.Default.PhotoLibrary
                                    else -> Icons.Default.VideoLibrary
                                },
                                contentDescription = if (isPhotoMode) "Pick photo" else "Pick video",
                                tint = if (photoLimitReached) MaterialTheme.colorScheme.onSurfaceVariant else CoralPrimary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = when {
                                    photoLimitReached -> "Photo Limit Reached ($MAX_PHOTOS_PER_USER/$MAX_PHOTOS_PER_USER)"
                                    isPhotoMode -> "Pick Photo ($remainingPhotos left)"
                                    else -> stringResource(R.string.pick_video_button)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    photoLimitReached -> "Delete a photo in Profile to upload a new one."
                                    isPhotoMode -> "Max $MAX_PHOTOS_PER_USER photos per account • JPG, PNG, WebP"
                                    else -> "Zero-permission Photo Picker • MP4, MOV, WebM"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                is UploadStatus.Importing -> {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = CoralPrimary)
                            Text(
                                text = "Checking 100 MB limit & saving to phone…",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LinearProgressIndicator(
                                progress = { uploadStatus.progress },
                                color = EmeraldSecondary,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
                            )
                        }
                    }
                }

                is UploadStatus.RejectedTooLarge -> {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, CoralPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Video Too Large (Over 100 MB)",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Selected video is ${LocalVideoStorageManager.formatBytes(uploadStatus.actualBytes)}. bd6shorts strictly limits uploads to ${LocalVideoStorageManager.formatBytes(MAX_VIDEO_BYTES)} max.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White),
                                modifier = Modifier.testTag("pick_another_video_button")
                            ) {
                                Text("Choose Smaller Video")
                            }
                        }
                    }
                }

                is UploadStatus.Ready -> {
                    val v = uploadStatus.video
                    val isPhotoItem = v.mimeType.startsWith("image/", ignoreCase = true)
                    val sizeRatio = (v.sizeBytes.toFloat() / MAX_VIDEO_BYTES.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(74.dp)
                                        .aspectRatio(9f / 14f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (v.thumbnailFile != null) {
                                        AsyncImage(
                                            model = v.thumbnailFile,
                                            contentDescription = if (isPhotoItem) "Selected photo preview" else "Video thumbnail",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            if (isPhotoItem) Icons.Default.PhotoLibrary else Icons.Default.VideoFile,
                                            contentDescription = null,
                                            tint = EmeraldSecondary
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (isPhotoItem) "Photo Ready (${myPhotoCount + 1}/$MAX_PHOTOS_PER_USER)" else "Saved on Phone",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmeraldSecondary
                                        )
                                    }
                                    Text(
                                        text = "${LocalVideoStorageManager.formatBytes(v.sizeBytes)} / 100.0 MB",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = if (isPhotoItem) "Photo slot ${myPhotoCount + 1} of $MAX_PHOTOS_PER_USER max" else "Duration: ${LocalVideoStorageManager.formatDuration(v.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = onClearPending,
                                    modifier = Modifier.testTag("clear_selected_video_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove video")
                                }
                            }
                            LinearProgressIndicator(
                                progress = { sizeRatio },
                                color = if (sizeRatio > 0.85f) MaterialTheme.colorScheme.tertiary else EmeraldSecondary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
                            )
                        }
                    }
                }

                is UploadStatus.Publishing -> {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(color = CoralPrimary, modifier = Modifier.size(28.dp))
                            Text("Publishing metadata to bd6shorts feed…", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                is UploadStatus.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uploadStatus.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = onClearPending) { Text("Reset") }
                        }
                    }
                }

                is UploadStatus.Published -> Unit
            }

            // Form fields
            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 280) caption = it },
                label = { Text("Caption (${caption.length}/280)") },
                placeholder = { Text("Describe your short video…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("upload_caption_input")
            )

            OutlinedTextField(
                value = hashtags,
                onValueChange = { hashtags = it },
                label = { Text("Hashtags (comma or space separated)") },
                placeholder = { Text("bd6shorts, dhaka, music") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("upload_hashtags_input")
            )

            OutlinedTextField(
                value = audioTitle,
                onValueChange = { if (it.length <= 100) audioTitle = it },
                label = { Text("Audio Track Label") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("upload_audio_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Visibility:", style = MaterialTheme.typography.labelLarge)
                FilterChip(
                    selected = visibility == "public",
                    onClick = { visibility = "public" },
                    label = { Text("Public") },
                    modifier = Modifier.testTag("visibility_public_chip")
                )
                FilterChip(
                    selected = visibility == "private",
                    onClick = { visibility = "private" },
                    label = { Text("Only Me") },
                    modifier = Modifier.testTag("visibility_private_chip")
                )
            }

            val canPublish = uploadStatus is UploadStatus.Ready && caption.isNotBlank()
            Button(
                onClick = { onPublishShort(caption, hashtags, audioTitle, visibility) },
                enabled = canPublish,
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_short_button")
            ) {
                Text(
                    text = stringResource(R.string.publish_short_button),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
