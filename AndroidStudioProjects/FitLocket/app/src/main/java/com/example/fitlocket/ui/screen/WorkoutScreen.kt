package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.viewmodel.WorkoutPlayerState
import com.example.fitlocket.ui.theme.FitLocketTheme
import com.example.fitlocket.ui.viewmodel.WorkoutViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel = viewModel()
) {
    val uiState by viewModel.state.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()

    // Auto-scroll khi sinh bài tập
    val contentLen = uiState.generatedWorkout.length
    LaunchedEffect(contentLen) {
        if (contentLen > 0) {
            delay(100)
            scrollState.animateScrollTo(scrollState.maxValue, animationSpec = tween(200))
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D0D))) {
        // ─── WORKOUT PLAYER (full màn hình) ───
        if (uiState.playerData.playerState != WorkoutPlayerState.IDLE) {
            WorkoutPlayer(
                playerData = uiState.playerData,
                onPauseResume = { viewModel.togglePause() },
                onSkip = { viewModel.skipExercise() },
                onDone = { viewModel.doneEarly() },
                onCompleteSet = { viewModel.completeCurrentSet() },
                onSkipRest = { viewModel.skipRest() },
                onCloseCelebration = { viewModel.closeCelebration() }
            )
        } else {
            // ─── MAIN UI (khi không ở chế độ player) ───
            WorkoutMainUI(
                uiState = uiState,
                viewModel = viewModel,
                keyboardController = keyboardController,
                scrollState = scrollState
            )
        }
    }
}

// ========================================================================
//  MAIN UI (Tạo bài tập)
// ========================================================================

@Composable
private fun WorkoutMainUI(
    uiState: com.example.fitlocket.ui.viewmodel.WorkoutUiState,
    viewModel: WorkoutViewModel,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
    scrollState: androidx.compose.foundation.ScrollState
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0D))
    ) {
        // ─── HEADER ───
        Surface(color = Color(0xFF1A1A1A), shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFE65100), Color(0xFFFF9800)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.FitnessCenter, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Tập luyện", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = when {
                            uiState.isLoading -> "Đang tạo bài tập..."
                            uiState.generatedWorkout.isNotEmpty() -> "Đã tạo xong"
                            else -> "Của bạn"
                        },
                        color = when {
                            uiState.isLoading -> Color(0xFFFFC107)
                            uiState.generatedWorkout.isNotEmpty() -> Color(0xFF00E676)
                            else -> Color(0xFFFF9800)
                        },
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                if (uiState.generatedWorkout.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearWorkout() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.RestartAlt, "Xoá", tint = Color(0xFF9E9E9E), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }


        // Nội dung chính
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                uiState.isLoading && uiState.generatedWorkout.isEmpty() -> LoadingState()
                uiState.generatedWorkout.isNotEmpty() || uiState.error != null -> WorkoutResult(
                    uiState = uiState,
                    viewModel = viewModel,
                    scrollState = scrollState
                )
                else -> WorkoutInitial(viewModel = viewModel)
            }
        }

        // Input field (ẩn khi có kết quả để nhường chỗ cho nút Bắt đầu tập)
        if (uiState.generatedWorkout.isEmpty()) {
            WorkoutInputField(
                value = uiState.inputText,
                isLoading = uiState.isLoading,
                onValueChange = { viewModel.updateInput(it) },
                onSend = { viewModel.generateWorkout(); keyboardController?.hide() }
            )
        }
    }
}

// ========================================================================
//  WORKOUT PLAYER (FULL SCREEN OVERLAY)
// ========================================================================

@Composable
private fun WorkoutPlayer(
    playerData: com.example.fitlocket.ui.viewmodel.WorkoutPlayerData,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
    onCompleteSet: () -> Unit,
    onSkipRest: () -> Unit,
    onCloseCelebration: () -> Unit
) {
    when (playerData.playerState) {
        WorkoutPlayerState.COMPLETED -> CelebrationScreen(
            xpEarned = playerData.xpEarned,
            totalSets = playerData.totalSets,
            completedSets = playerData.totalSetsCompleted,
            durationSeconds = playerData.totalElapsedSeconds,
            onClose = onCloseCelebration
        )
        else -> WorkoutPlayingUI(
            playerData = playerData,
            onPauseResume = onPauseResume,
            onSkip = onSkip,
            onDone = onDone,
            onCompleteSet = onCompleteSet,
            onSkipRest = onSkipRest
        )
    }
}

// ─── CHẾ ĐỘ TẬP / NGHỈ ───

@Composable
private fun WorkoutPlayingUI(
    playerData: com.example.fitlocket.ui.viewmodel.WorkoutPlayerData,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
    onCompleteSet: () -> Unit,
    onSkipRest: () -> Unit
) {
    val isResting = playerData.playerState == WorkoutPlayerState.RESTING
    val isPaused = playerData.playerState == WorkoutPlayerState.PAUSED
    val ex = playerData.currentExercise

    val bgGradient = if (isResting) {
        listOf(Color(0xFF003300), Color(0xFF004D00), Color(0xFF006600))
    } else {
        listOf(Color(0xFF1A0000), Color(0xFF2D0000), Color(0xFF1A0000))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgGradient))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ─── PROGRESS BAR ───
            ProgressBar(
                fraction = playerData.progressFraction,
                color = if (isResting) Color(0xFF00E676) else Color(0xFFFF9800)
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = "${playerData.totalSetsCompleted}/${playerData.totalSets} hiệp",
                color = Color(0xFF666666),
                fontSize = 12.sp
            )

            Spacer(Modifier.weight(0.3f))

            // ─── REST STATE ───
            if (isResting) {
                RestContent(
                    remainingSeconds = playerData.timerSeconds,
                    nextExerciseName = playerData.nextExerciseName,
                    nextSet = if (playerData.isLastExercise && playerData.currentSet >= (ex?.sets ?: 1)) {
                        "Hoàn thành!"
                    } else {
                        "Hiệp ${playerData.currentSet}/${ex?.sets ?: 0}"
                    },
                    onSkipRest = onSkipRest
                )
            } else {
                // ─── PLAYING STATE ───
                val totalSec = ex?.durationSeconds ?: 30
                PlayingContent(
                    exerciseName = ex?.name ?: "...",
                    currentSet = playerData.currentSet,
                    totalSets = ex?.sets ?: 3,
                    reps = ex?.reps,
                    timerSeconds = if (ex?.durationSeconds != null) playerData.timerSeconds else null,
                    totalTimerSeconds = totalSec,
                    isPaused = isPaused,
                    onCompleteSet = onCompleteSet
                )
            }

            Spacer(Modifier.weight(0.5f))

            // ─── CONTROLS (luôn hiển thị) ───
            WorkoutControls(
                    isPaused = isPaused,
                    onPauseResume = onPauseResume,
                    onSkip = onSkip,
                    onDone = onDone
                )
            }
        }
    }

// ─── PROGRESS BAR ───

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "progress"
    )
    Box(
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedFraction)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(color.copy(alpha = 0.7f), color)
                    )
                )
        )
    }
}

// ─── PLAYING CONTENT ───

@Composable
private fun PlayingContent(
    exerciseName: String,
    currentSet: Int,
    totalSets: Int,
    reps: Int?,
    timerSeconds: Int?,
    totalTimerSeconds: Int = 30,
    isPaused: Boolean,
    onCompleteSet: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Số hiệp
        Text(
            text = "Hiệp $currentSet/$totalSets",
            color = Color(0xFFFF9800),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(8.dp))

        // Tên động tác (chữ rất to)
        val pulseAlpha by if (!isPaused) {
            rememberInfiniteTransition(label = "exercisePulse").animateFloat(
                initialValue = 0.85f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ), label = "pulse"
            )
        } else remember { mutableStateOf(0.6f) }

        Text(
            text = exerciseName.uppercase(),
            color = Color.White.copy(alpha = pulseAlpha),
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            lineHeight = 42.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))

        // Đồng hồ đếm ngược (vòng tròn) hoặc số lần reps
        if (timerSeconds != null) {
            // Circular countdown
            CircularTimer(seconds = timerSeconds, totalSeconds = totalTimerSeconds, isPaused = isPaused)
        } else if (reps != null) {
            // Reps display
            Text(
                text = "$reps",
                fontSize = 72.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFF9800)
            )
            Text(
                text = "lần",
                color = Color(0xFF666666),
                fontSize = 18.sp
            )
        }

        Spacer(Modifier.height(24.dp))

        // Nút "Hoàn thành hiệp"
        Button(
            onClick = onCompleteSet,
            enabled = !isPaused,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFF9800),
                disabledContainerColor = Color(0xFF333333)
            ),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.height(56.dp).widthIn(min = 200.dp)
        ) {
            Icon(Icons.Default.Done, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (currentSet >= totalSets) "Xong động tác" else "Xong hiệp $currentSet",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
    }
}

// ─── CIRCULAR TIMER ───

@Composable
private fun CircularTimer(
    seconds: Int,
    totalSeconds: Int = 30,
    isPaused: Boolean = false,
    color: Color = Color(0xFFFF9800)
) {
    val fraction = if (totalSeconds > 0) seconds.toFloat() / totalSeconds else 0f
    val displayTime = if (seconds < 10) "0$seconds" else "$seconds"
    val sweepAngle = 360f * fraction

    Box(
        modifier = Modifier.size(200.dp),
        contentAlignment = Alignment.Center
    ) {
        // Vòng nền
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0xFF333333),
                radius = size.minDimension / 2,
                center = Offset(size.width / 2, size.height / 2)
            )
        }
        // Vòng đếm ngược
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(width = 10f, cap = StrokeCap.Round),
                topLeft = Offset(4f, 4f),
                size = Size(size.width - 8f, size.height - 8f)
            )
        }

        // Số giây
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isPaused) "||" else displayTime,
                fontSize = if (isPaused) 36.sp else 56.sp,
                fontWeight = if (isPaused) FontWeight.Bold else FontWeight.Black,
                color = if (isPaused) Color(0xFF666666) else Color.White
            )
            if (!isPaused) {
                Text(
                    text = if (seconds == 1) "giây" else "giây",
                    color = Color(0xFF666666),
                    fontSize = 14.sp
                )
            }
        }
    }
}

// ─── REST CONTENT ───

@Composable
private fun RestContent(
    remainingSeconds: Int,
    nextExerciseName: String,
    nextSet: String,
    onSkipRest: () -> Unit
) {
    val pulseAlpha = rememberInfiniteTransition(label = "restPulse").animateFloat(
        initialValue = 0.6f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "restAlpha"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "😌",
            fontSize = 48.sp,
            modifier = Modifier.alpha(pulseAlpha.value)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "NGHỈ NGƠI",
            color = Color(0xFF00E676).copy(alpha = pulseAlpha.value),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))

        // Rest countdown
        Box(
            modifier = Modifier.size(160.dp),
            contentAlignment = Alignment.Center
        ) {
            // Vòng tròn countdown xanh
            val fraction = (remainingSeconds.toFloat() / 15f).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                drawArc(
                    color = Color(0xFF00E676).copy(alpha = 0.2f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(8f, cap = StrokeCap.Round),
                    topLeft = Offset(3f, 3f),
                    size = Size(size.width - 6f, size.height - 6f)
                )
                drawArc(
                    color = Color(0xFF00E676),
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    style = Stroke(8f, cap = StrokeCap.Round),
                    topLeft = Offset(3f, 3f),
                    size = Size(size.width - 6f, size.height - 6f)
                )
            }
            Text(
                text = if (remainingSeconds < 10) "0$remainingSeconds" else "$remainingSeconds",
                fontSize = 48.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF00E676)
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "Chuẩn bị cho động tác tiếp theo:",
            color = Color(0xFF9E9E9E),
            fontSize = 13.sp
        )
        Text(
            text = nextExerciseName.uppercase(),
            color = Color(0xFF00E676),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = nextSet,
            color = Color(0xFF666666),
            fontSize = 14.sp
        )

        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = onSkipRest,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF00E676)),
            shape = RoundedCornerShape(20.dp)
        ) {
            Text("Bỏ qua nghỉ", fontWeight = FontWeight.Bold)
        }
    }
}

// ─── CONTROLS ───

@Composable
private fun WorkoutControls(
    isPaused: Boolean,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Pause / Resume
        FilledIconButton(
            onClick = onPauseResume,
            modifier = Modifier.size(60.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color(0xFF424242),
                contentColor = Color.White
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = if (isPaused) "Tiếp" else "Tạm dừng",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Skip
        FilledIconButton(
            onClick = onSkip,
            modifier = Modifier.size(60.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color(0xFF424242),
                contentColor = Color.White
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.SkipNext, null, modifier = Modifier.size(24.dp))
                Text("Bỏ qua", fontSize = 9.sp, fontWeight = FontWeight.Medium)
            }
        }

        // Done
        FilledIconButton(
            onClick = onDone,
            modifier = Modifier.size(60.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color(0xFF1B5E20),
                contentColor = Color(0xFF00E676)
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Done, null, modifier = Modifier.size(24.dp))
                Text("Hoàn thành", fontSize = 9.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ========================================================================
//  CELEBRATION SCREEN
// ========================================================================

@Composable
private fun CelebrationScreen(
    xpEarned: Int,
    totalSets: Int,
    completedSets: Int,
    durationSeconds: Int,
    onClose: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "celebration")

    // Fireworks-like particles
    val particles = (0..11).map { index ->
        infiniteTransition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(800 + index * 100, delayMillis = index * 150, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ), label = "particle$index"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A0033), Color(0xFF0D0D0D))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Firework particles
        particles.forEachIndexed { index, alpha ->
            val xOffset = 80.dp * (index % 4 - 1.5f)
            val yOffset = 120.dp * (index / 4 - 1f)
            val colors = listOf(
                Color(0xFFFF9800), Color(0xFF00E676), Color(0xFF0288D1),
                Color(0xFFE91E63), Color(0xFFFFEB3B)
            )
            Text(
                text = when (index % 5) { 0 -> "✦" 1 -> "🌟" 2 -> "✨" 3 -> "⭐" else -> "💪" },
                fontSize = (18 + index * 2).sp,
                color = colors[index % colors.size].copy(alpha = alpha.value * 0.6f),
                modifier = Modifier.offset(x = xOffset, y = yOffset)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            // Scale animation
            val scale by animateFloatAsState(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.3f, stiffness = 100f),
                label = "popIn"
            )
            // Start from 0 on first composition
            val firstRender = remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { firstRender.value = false }

            val currentScale = if (firstRender.value) 0f else scale

            Box(
                modifier = Modifier
                    .size(100.dp)
                    .graphicsLayer(scaleX = currentScale, scaleY = currentScale)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFFF9800), Color(0xFFE65100))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("🎉", fontSize = 48.sp)
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "🎉 HOÀN THÀNH! 🎉",
                color = Color(0xFFFF9800),
                fontSize = 28.sp,
                fontWeight = FontWeight.Black
            )

            Spacer(Modifier.height(16.dp))

            // Stats cards
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatItem("⭐", "Hiệp đã tập", "$completedSets/$totalSets")
                        StatItem("⏱️", "Thời gian", "${durationSeconds / 60}:${String.format("%02d", durationSeconds % 60)}")
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Color(0xFF333333))
                    Spacer(Modifier.height(16.dp))

                    // XP display
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF9800).copy(alpha = 0.2f), Color(0xFFE65100).copy(alpha = 0.2f))
                                )
                            )
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, null, tint = Color(0xFFFF9800), modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "+$xpEarned XP",
                                color = Color(0xFFFF9800),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tiếp tục duy trì tập luyện mỗi ngày bạn nhé! 💪",
                        color = Color(0xFF9E9E9E),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF9800),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(52.dp).widthIn(min = 220.dp)
            ) {
                Text("Trở về", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun StatItem(icon: String, label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 24.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color(0xFF666666), fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// ========================================================================
//  LOADING / RESULT / INITIAL STATES
// ========================================================================

@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Color(0xFFFF9800), modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
            Spacer(Modifier.height(12.dp))
            val infiniteTransition = rememberInfiniteTransition(label = "loadingDots")
            val dots by infiniteTransition.animateFloat(0f, 1f,
                infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "dots"
            )
            Text("Đang tạo bài tập${".".repeat((dots * 3).toInt())}", color = Color(0xFF666666), fontSize = 13.sp)
        }
    }
}

@Composable
private fun WorkoutResult(
    uiState: com.example.fitlocket.ui.viewmodel.WorkoutUiState,
    viewModel: WorkoutViewModel,
    scrollState: androidx.compose.foundation.ScrollState
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (uiState.error != null) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF3E2723)), shape = RoundedCornerShape(12.dp)) {
                Text(uiState.error!!, color = Color(0xFFFF8A65), fontSize = 14.sp, modifier = Modifier.padding(16.dp))
            }
        }

        if (uiState.generatedWorkout.isNotEmpty()) {
            // Card bài tập
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF3E2723)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.FitnessCenter, null, tint = Color(0xFFFF9800), modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Bài tập của bạn", color = Color(0xFFFF9800), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))

                    // Nội dung
                    Text(uiState.generatedWorkout, color = Color(0xFFE0E0E0), fontSize = 14.sp, lineHeight = 22.sp)

                    if (uiState.isStreaming) {
                        Spacer(Modifier.height(8.dp))
                        val pulseAlpha = rememberInfiniteTransition(label = "streamAlpha").animateFloat(
                            0.3f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "sa"
                        )
                        Text("✦ Đang soạn...", color = Color(0xFFFF9800).copy(alpha = pulseAlpha.value), fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Nút BẮT ĐẦU TẬP
            Button(
                onClick = { viewModel.startWorkout() },
                enabled = !uiState.isStreaming,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF9800),
                    disabledContainerColor = Color(0xFF333333)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Icon(Icons.Default.FitnessCenter, null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (uiState.isStreaming) "Đang tạo bài tập..." else "🏋️ BẮT ĐẦU TẬP",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(Modifier.height(20.dp))

            // Gợi ý thêm
            Text("Thử lại với bài tập khác:", color = Color(0xFF666666), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            WorkoutTemplateChips(
                templates = viewModel.getTemplates(),
                onSelect = { viewModel.selectTemplate(it) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun WorkoutInitial(viewModel: WorkoutViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier.size(80.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFE65100), Color(0xFFFF9800)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.FitnessCenter, null, tint = Color.White, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Tạo bài tập theo ý muốn", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Chọn một mẫu có sẵn hoặc tự nhập yêu cầu", color = Color(0xFF9E9E9E), fontSize = 13.sp, textAlign = TextAlign.Center)

        Spacer(Modifier.height(24.dp))
        Text("Bài tập phổ biến", color = Color(0xFFFF9800), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
        WorkoutTemplateGrid(templates = viewModel.getTemplates(), onSelect = { viewModel.selectTemplate(it) })

        Spacer(Modifier.height(24.dp))
        Text("Hoặc tự nhập yêu cầu của bạn", color = Color(0xFF666666), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Text("\"Tập vai tại nhà với tạ 5kg\"",
            color = Color(0xFF424242), fontSize = 11.sp, textAlign = TextAlign.Center)

        Spacer(Modifier.height(80.dp))
    }
}

// ========================================================================
//  INPUT FIELD
// ========================================================================

@Composable
private fun WorkoutInputField(
    value: String,
    isLoading: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Surface(color = Color(0xFF1A1A1A), shadowElevation = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text("Mô tả bài tập bạn muốn...", color = Color(0xFF666666), fontSize = 14.sp) },
                modifier = Modifier.weight(1f),
                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFF9800), unfocusedBorderColor = Color(0xFF333333),
                    cursorColor = Color(0xFFFF9800), focusedContainerColor = Color(0xFF252525),
                    unfocusedContainerColor = Color(0xFF252525)
                ),
                shape = RoundedCornerShape(24.dp), maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (value.isNotBlank() && !isLoading) onSend() }),
                singleLine = false
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = onSend,
                enabled = value.isNotBlank() && !isLoading,
                modifier = Modifier.size(48.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0xFFFF9800), disabledContainerColor = Color(0xFF333333)
                )
            ) {
                Icon(Icons.Default.FitnessCenter, "Tạo bài tập", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

// ========================================================================
//  WORKOUT TEMPLATE CHIPS
// ========================================================================

@Composable
private fun WorkoutTemplateChips(templates: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        templates.forEach { template ->
            SuggestionChip(
                onClick = { onSelect(template) },
                label = { Text(template, color = Color(0xFFFFE0B2), fontSize = 12.sp, maxLines = 1) },
                colors = SuggestionChipDefaults.suggestionChipColors(containerColor = Color(0xFF3E2723)),
                border = null, shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

// ========================================================================
//  WORKOUT TEMPLATE GRID
// ========================================================================

@Composable
private fun WorkoutTemplateGrid(templates: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val icons = listOf("🏋️", "🦵", "💪", "🔥", "🔙", "🧘", "⚡", "🏋️")
    Column(modifier = modifier) {
        templates.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { template ->
                    val icon = icons[templates.indexOf(template).coerceIn(0, icons.lastIndex)]
                    Card(
                        onClick = { onSelect(template) },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(icon, fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(template, color = Color(0xFFE0E0E0), fontSize = 13.sp, maxLines = 2, lineHeight = 17.sp)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
