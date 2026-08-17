package com.example.fitlocket.ui.components

import androidx.annotation.RawRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.airbnb.lottie.compose.*
import com.example.fitlocket.data.model.ExerciseLibrary
import com.example.fitlocket.ui.theme.FitLocketTheme
import com.example.fitlocket.ui.utils.GifImageLoader

/**
 * Thành phần hiển thị hướng dẫn trực quan 4 chế độ:
 * 1. ExoPlayer Video (Media3)
 * 2. Lottie Vector Animation
 * 3. Coil Animated GIF
 * 4. Fallback Emoji & Muscle Group Badge
 */
@Composable
fun VisualGuidanceComponent(
    exerciseName: String,
    exerciseEmoji: String = "💪",
    muscleGroupEmoji: String? = null,
    videoUrl: String? = null,
    lottieUrl: String? = null,
    @RawRes lottieResId: Int? = null,
    imageUrl: String? = null,
    isPaused: Boolean = false,
    modifier: Modifier = Modifier
) {
    var videoError by remember(videoUrl) { mutableStateOf(false) }
    var lottieError by remember(lottieUrl, lottieResId) { mutableStateOf(false) }
    var gifError by remember(imageUrl, exerciseName) { mutableStateOf(false) }

    val resolvedGifUrl = remember(imageUrl, exerciseName) {
        imageUrl ?: ExerciseLibrary.imageUrlByName(exerciseName)
    }

    CardContainer(modifier = modifier) {
        when {
            // Mode 1: Media3 ExoPlayer Video
            !videoUrl.isNullOrBlank() && !videoError -> {
                ExoVideoPlayer(
                    videoUrl = videoUrl,
                    isPaused = isPaused,
                    onError = { videoError = true }
                )
            }

            // Mode 2: Lottie Vector Animation
            (lottieResId != null || !lottieUrl.isNullOrBlank()) && !lottieError -> {
                LottieGuidanceAnimation(
                    lottieResId = lottieResId,
                    lottieUrl = lottieUrl,
                    isPaused = isPaused,
                    onError = { lottieError = true }
                )
            }

            // Mode 3: Coil GIF Animation
            !resolvedGifUrl.isNullOrBlank() && !gifError -> {
                CoilGifGuidance(
                    gifUrl = resolvedGifUrl,
                    exerciseName = exerciseName,
                    onError = { gifError = true }
                )
            }

            // Mode 4: Fallback Emoji & Muscle Group Badge
            else -> {
                FallbackEmojiBadge(
                    exerciseEmoji = exerciseEmoji,
                    exerciseName = exerciseName,
                    muscleGroupEmoji = muscleGroupEmoji
                )
            }
        }
    }
}

@Composable
private fun CardContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(180.dp)
            .shadow(8.dp, RoundedCornerShape(24.dp))
            .border(2.dp, FitLocketTheme.colors.workout.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF1E1E1E)),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** Mode 1: ExoPlayer Video Player */
@Composable
private fun ExoVideoPlayer(
    videoUrl: String,
    isPaused: Boolean,
    onError: () -> Unit
) {
    val context = LocalContext.current
    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(videoUrl) {
        val player = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = !isPaused
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    onError()
                }
            })
            prepare()
        }
        exoPlayer = player

        onDispose {
            player.stop()
            player.release()
            exoPlayer = null
        }
    }

    LaunchedEffect(isPaused) {
        exoPlayer?.let { player ->
            if (isPaused) {
                player.pause()
            } else {
                player.play()
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                player = exoPlayer
            }
        },
        update = { playerView ->
            playerView.player = exoPlayer
        },
        modifier = Modifier.fillMaxSize()
    )
}

/** Mode 2: Lottie Vector Animation */
@Composable
private fun LottieGuidanceAnimation(
    @RawRes lottieResId: Int?,
    lottieUrl: String?,
    isPaused: Boolean,
    onError: () -> Unit
) {
    val spec = remember(lottieResId, lottieUrl) {
        when {
            lottieResId != null -> LottieCompositionSpec.RawRes(lottieResId)
            !lottieUrl.isNullOrEmpty() -> LottieCompositionSpec.Url(lottieUrl)
            else -> null
        }
    }

    if (spec != null) {
        val compositionResult = rememberLottieComposition(spec)
        val composition by compositionResult

        if (compositionResult.isFailure) {
            LaunchedEffect(compositionResult) { onError() }
        }

        val progress by animateLottieCompositionAsState(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            isPlaying = !isPaused
        )

        if (composition != null) {
            LottieAnimation(
                composition = composition,
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    } else {
        LaunchedEffect(Unit) { onError() }
    }
}

/** Mode 3: Coil Animated GIF */
@Composable
private fun CoilGifGuidance(
    gifUrl: String,
    exerciseName: String,
    onError: () -> Unit
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) { GifImageLoader.get(context) }

    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(gifUrl)
            .crossfade(false)
            .build(),
        imageLoader = gifImageLoader,
        contentDescription = exerciseName,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        onError = { onError() }
    )
}

/** Mode 4: Fallback Emoji & Muscle Group Badge */
@Composable
private fun FallbackEmojiBadge(
    exerciseEmoji: String,
    exerciseName: String,
    muscleGroupEmoji: String?
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(exerciseEmoji, fontSize = 48.sp)
            if (!muscleGroupEmoji.isNullOrEmpty() && muscleGroupEmoji != exerciseEmoji) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(muscleGroupEmoji, fontSize = 16.sp)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = exerciseName.split(" ").take(2).joinToString("\n"),
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

