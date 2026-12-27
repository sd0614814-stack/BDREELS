package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LocalVideoStorageManager
import com.example.data.ShortComment
import com.example.data.ShortItem
import com.example.data.UiState
import com.example.ui.components.LocalVideoPlayer
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    shortsState: UiState<List<ShortItem>>,
    likedIds: Set<String>,
    savedIds: Set<String>,
    followingIds: Set<String>,
    currentUserId: String,
    comments: List<ShortComment>,
    storageManager: LocalVideoStorageManager,
    onToggleLike: (ShortItem) -> Unit,
    onToggleBookmark: (ShortItem) -> Unit,
    onToggleFollow: (String, String) -> Unit,
    onOpenComments: (String?) -> Unit,
    onPostComment: (ShortItem, String) -> Unit,
    onNavigateToUpload: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Following
    var muted by remember { mutableStateOf(false) }
    var commentTarget by remember { mutableStateOf<ShortItem?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(bottom = contentPadding.calculateBottomPadding())
    ) {
        when (shortsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CoralPrimary)
                }
            }
            is UiState.Error -> {
                FeedEmptyState(
                    title = "Couldn't load feed",
                    subtitle = shortsState.message,
                    ctaLabel = "Upload a Short",
                    onCtaClick = onNavigateToUpload
                )
            }
            is UiState.Success -> {
                val filtered = remember(shortsState.data, selectedTab, followingIds) {
                    if (selectedTab == 0) shortsState.data
                    else shortsState.data.filter { followingIds.contains(it.authorId) }
                }
                if (filtered.isEmpty()) {
                    FeedEmptyState(
                        title = if (selectedTab == 0) "No shorts yet" else "No following shorts yet",
                        subtitle = if (selectedTab == 0)
                            "Be the first on bd6shorts! Upload a short up to 100 MB saved right on your phone."
                        else
                            "Follow creators in Discover or For You to see their shorts here.",
                        ctaLabel = "Upload Short (Max 100 MB)",
                        onCtaClick = onNavigateToUpload
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { filtered.size })
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("feed_vertical_pager")
                    ) { page ->
                        val item = filtered[page]
                        val isCurrentPage = pagerState.currentPage == page
                        ShortFeedPage(
                            shortItem = item,
                            isCurrentPage = isCurrentPage,
                            isLiked = likedIds.contains(item.id),
                            isSaved = savedIds.contains(item.id),
                            isFollowing = followingIds.contains(item.authorId),
                            isOwnShort = item.authorId == currentUserId,
                            muted = muted,
                            storageManager = storageManager,
                            onToggleMute = { muted = !muted },
                            onToggleLike = { onToggleLike(item) },
                            onToggleBookmark = { onToggleBookmark(item) },
                            onToggleFollow = { onToggleFollow(item.authorId, item.authorHandle) },
                            onOpenComments = {
                                commentTarget = item
                                onOpenComments(item.id)
                            }
                        )
                    }
                }
            }
        }

        // Translucent floating top tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedTabButton(
                label = stringResource(R.string.tab_following),
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                tag = "feed_tab_following"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .width(1.dp)
                    .height(14.dp)
                    .background(Color.White.copy(alpha = 0.35f))
            )
            FeedTabButton(
                label = stringResource(R.string.tab_for_you),
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                tag = "feed_tab_for_you"
            )
        }
    }

    val activeShort = commentTarget
    if (activeShort != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                commentTarget = null
                onOpenComments(null)
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CommentsSheetContent(
                shortItem = activeShort,
                comments = comments,
                onPostComment = { text -> onPostComment(activeShort, text) }
            )
        }
    }
}

@Composable
private fun FeedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 24.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(CoralPrimary)
        )
    }
}

@Composable
private fun ShortFeedPage(
    shortItem: ShortItem,
    isCurrentPage: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    isOwnShort: Boolean,
    muted: Boolean,
    storageManager: LocalVideoStorageManager,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenComments: () -> Unit
) {
    val context = LocalContext.current
    var pausedByUser by remember(shortItem.id) { mutableStateOf(false) }
    var showHeartBurst by remember(shortItem.id) { mutableStateOf(false) }

    val localFile = remember(shortItem.localFileName) {
        storageManager.getVideoFile(shortItem.localFileName)
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(750L)
            showHeartBurst = false
        }
    }

    val likeScale by animateFloatAsState(
        targetValue = if (isLiked) 1.2f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "likeScale"
    )

    val discRotation by rememberInfiniteTransition(label = "disc").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "discRot"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .pointerInput(shortItem.id, isLiked) {
                detectTapGestures(
                    onTap = { pausedByUser = !pausedByUser },
                    onDoubleTap = {
                        if (!isLiked) onToggleLike()
                        showHeartBurst = true
                    }
                )
            }
    ) {
        if (localFile != null) {
            if (shortItem.mimeType.startsWith("image/", ignoreCase = true)) {
                AsyncImage(
                    model = localFile,
                    contentDescription = shortItem.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LocalVideoPlayer(
                    videoFile = localFile,
                    shouldPlay = isCurrentPage && !pausedByUser,
                    muted = muted,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Remote creator's video stays on THEIR phone storage (never uploaded to server)
            RemotePhoneHostedPlaceholder(shortItem = shortItem)
        }

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to ObsidianBg.copy(alpha = 0.92f)
                    )
                )
        )

        // Double-tap burst heart
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = CoralPrimary,
                modifier = Modifier.size(110.dp)
            )
        }

        // Right-side action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Creator avatar + follow badge
            Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.padding(bottom = 8.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(CoralPrimary, EmeraldSecondary))
                        )
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shortItem.authorDisplayName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
                if (!isOwnShort) {
                    Surface(
                        onClick = onToggleFollow,
                        shape = CircleShape,
                        color = if (isFollowing) EmeraldSecondary else CoralPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .testTag("follow_button_${shortItem.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFollowing) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = if (isFollowing) "Following creator" else "Follow creator",
                                tint = if (isFollowing) ObsidianBg else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            ActionRailButton(
                icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                tint = if (isLiked) CoralPrimary else Color.White,
                label = formatCount(shortItem.likesCount),
                contentDesc = "Like short",
                onClick = onToggleLike,
                tag = "like_button_${shortItem.id}",
                iconModifier = Modifier.scale(likeScale)
            )

            ActionRailButton(
                icon = Icons.Default.ChatBubble,
                tint = Color.White,
                label = formatCount(shortItem.commentsCount),
                contentDesc = "Open comments",
                onClick = onOpenComments,
                tag = "comment_button_${shortItem.id}"
            )

            ActionRailButton(
                icon = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                tint = if (isSaved) EmeraldSecondary else Color.White,
                label = formatCount(shortItem.bookmarksCount),
                contentDesc = "Save short",
                onClick = onToggleBookmark,
                tag = "bookmark_button_${shortItem.id}"
            )

            ActionRailButton(
                icon = Icons.Default.Share,
                tint = Color.White,
                label = "Share",
                contentDesc = "Share short info",
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Check out @${shortItem.authorHandle} on bd6shorts: \"${shortItem.caption}\" (${LocalVideoStorageManager.formatBytes(shortItem.fileSizeBytes)} stored on phone)"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share bd6shorts"))
                },
                tag = "share_button_${shortItem.id}"
            )

            if (localFile != null) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("mute_button_${shortItem.id}")
                ) {
                    Icon(
                        imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (muted) "Unmute video" else "Mute video",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Spinning vinyl disc
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .rotate(if (isCurrentPage && !pausedByUser) discRotation else 0f)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1A20))
                    .border(6.dp, Color(0xFF2B2B34), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Bottom-left metadata stack
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = EmeraldSecondary.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Smartphone,
                            contentDescription = null,
                            tint = EmeraldSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (localFile != null)
                                "ON THIS PHONE • ${LocalVideoStorageManager.formatBytes(shortItem.fileSizeBytes)}"
                            else
                                "CREATOR PHONE • ${LocalVideoStorageManager.formatBytes(shortItem.fileSizeBytes)}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = EmeraldSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "@${shortItem.authorHandle}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Authorized device",
                    tint = EmeraldSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = shortItem.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (shortItem.hashtags.isNotEmpty()) {
                Text(
                    text = shortItem.hashtags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = shortItem.audioTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RemotePhoneHostedPlaceholder(shortItem: ShortItem) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_shorts) else null
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = R.drawable.img_empty_shorts,
            contentDescription = "Creator phone-hosted short preview",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.62f))
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
            border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSecondary.copy(alpha = 0.45f)),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Smartphone,
                    contentDescription = null,
                    tint = EmeraldSecondary,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = stringResource(R.string.hosted_on_creator_phone),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Video stays on @${shortItem.authorHandle}'s phone storage (${LocalVideoStorageManager.formatBytes(shortItem.fileSizeBytes)} • ${LocalVideoStorageManager.formatDuration(shortItem.durationMs)}), not on a server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ActionRailButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    contentDesc: String,
    onClick: () -> Unit,
    tag: String,
    iconModifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint,
                modifier = iconModifier.size(30.dp)
            )
        }
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            color = Color.White,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FeedEmptyState(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_shorts) else null
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = R.drawable.img_empty_shorts,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.72f))
        )
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.VideoLibrary,
                contentDescription = null,
                tint = CoralPrimary,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onCtaClick,
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(50.dp).testTag("empty_feed_upload_cta")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(ctaLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CommentsSheetContent(
    shortItem: ShortItem,
    comments: List<ShortComment>,
    onPostComment: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "${shortItem.commentsCount} Comments",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (comments.isEmpty()) {
                item {
                    Text(
                        text = "No comments yet. Start the conversation!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(comments, key = { it.id }) { comment ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = comment.authorDisplayName.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "@${comment.authorHandle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = comment.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 300) draft = it },
                placeholder = { Text("Add a comment…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("comment_input")
            )
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onPostComment(draft)
                        draft = ""
                    }
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CoralPrimary)
                    .testTag("comment_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Post comment",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatCount(count: Long): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
}
