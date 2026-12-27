package com.example.ui.components

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.CoralPrimary
import kotlinx.coroutines.delay
import java.io.File

/**
 * Lightweight, zero-extra-dependency looping vertical video player
 * using Android TextureView + MediaPlayer for local phone-storage videos.
 */
@Composable
fun LocalVideoPlayer(
    videoFile: File,
    shouldPlay: Boolean,
    muted: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mediaPlayer by remember(videoFile.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(videoFile.absolutePath) { mutableStateOf(false) }
    var progress by remember(videoFile.absolutePath) { mutableFloatStateOf(0f) }

    LaunchedEffect(mediaPlayer, isPrepared, shouldPlay) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        try {
            if (shouldPlay && !player.isPlaying) {
                player.start()
            } else if (!shouldPlay && player.isPlaying) {
                player.pause()
            }
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(mediaPlayer, isPrepared, muted) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = if (muted) 0f else 1f
        try {
            player.setVolume(vol, vol)
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(mediaPlayer, isPrepared, shouldPlay) {
        while (isPrepared && shouldPlay) {
            val player = mediaPlayer
            if (player != null) {
                try {
                    val dur = player.duration
                    if (dur > 0) {
                        progress = (player.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    }
                } catch (_: Exception) {
                }
            }
            delay(200L)
        }
    }

    DisposableEffect(videoFile.absolutePath) {
        onDispose {
            try {
                mediaPlayer?.stop()
            } catch (_: Exception) {
            }
            try {
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var surface: Surface? = null

                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            surface = Surface(st)
                            try {
                                val mp = MediaPlayer().apply {
                                    setDataSource(videoFile.absolutePath)
                                    setSurface(surface)
                                    isLooping = true
                                    setOnPreparedListener { prepared ->
                                        isPrepared = true
                                        val vol = if (muted) 0f else 1f
                                        prepared.setVolume(vol, vol)
                                        if (shouldPlay) prepared.start()
                                    }
                                    setOnErrorListener { _, _, _ -> true }
                                    prepareAsync()
                                }
                                mediaPlayer = mp
                            } catch (_: Exception) {
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            try {
                                mediaPlayer?.release()
                            } catch (_: Exception) {
                            }
                            mediaPlayer = null
                            isPrepared = false
                            surface?.release()
                            surface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            }
        )

        AnimatedVisibility(
            visible = !shouldPlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            color = CoralPrimary,
            trackColor = Color.White.copy(alpha = 0.2f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .align(Alignment.BottomCenter)
        )
    }
}
