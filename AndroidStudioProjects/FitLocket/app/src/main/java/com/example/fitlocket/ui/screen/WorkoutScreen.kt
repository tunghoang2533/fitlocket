package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import com.example.fitlocket.R
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.example.fitlocket.ui.theme.FitLocketTheme
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.viewmodel.WorkoutPlayerState
import com.example.fitlocket.ui.viewmodel.WorkoutViewModel
import com.example.fitlocket.ui.viewmodel.FitViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlocket.ui.viewmodel.ParsedExercise
import com.example.fitlocket.ui.viewmodel.PredefinedDayWorkout
import com.example.fitlocket.ui.viewmodel.RestDuration
import com.example.fitlocket.ui.viewmodel.WorkoutPhase
import com.example.fitlocket.data.model.ExerciseLibrary
import com.example.fitlocket.ui.components.VisualGuidanceComponent
import com.example.fitlocket.ui.utils.GifImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel = viewModel(),
    fitViewModel: FitViewModel = viewModel()
) {
    val uiState by viewModel.state.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    var workoutButtonBounds by remember { mutableStateOf<Rect?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (uiState.playerData.playerState != WorkoutPlayerState.IDLE) {
            WorkoutPlayer(
                playerData = uiState.playerData,
                onPauseResume = { viewModel.togglePause() },
                onSkip = { viewModel.skipExercise() },
                onDone = { viewModel.doneEarly() },
                onCompleteSet = { viewModel.completeCurrentSet() },
                onSkipRest = { viewModel.skipRest() },
                onCloseCelebration = { viewModel.closeCelebration() },
                viewModel = viewModel
            )
        } else if (!uiState.hasCompletedAssessment) {
            WorkoutAssessmentOnboarding(
                uiState = uiState,
                viewModel = viewModel,
                onButtonPositioned = { bounds ->
                    workoutButtonBounds = bounds
                }
            )
        } else {
            WorkoutMainUI(
                uiState = uiState,
                viewModel = viewModel,
                scrollState = scrollState
            )
        }

        // ─── GAME-STYLE TOUR OVERLAY FOR STEP 4 ───
        val fitUiState by fitViewModel.uiState.collectAsStateWithLifecycle()
        val tourVisible = fitUiState.showAppTour
        val tourStep = fitUiState.tourStep
        GameTourOverlay(
            visible = tourVisible == true && tourStep == 4 && !uiState.showAssessmentWizard && !uiState.showAssessmentResultDialog,
            stepData = TourStepData(
                stepNumber = 4,
                totalSteps = 5,
                emoji = "🏋️",
                title = "Lịch tập & Lộ trình",
                description = if (!uiState.hasCompletedAssessment) {
                    "Bấm Bắt đầu đánh giá để làm khảo sát sức khỏe và nhận lộ trình tập riêng từ AI."
                } else {
                    "AI đã lên lộ trình 4 tuần. Bấm vào bài tập để xem hướng dẫn và bắt đầu luyện tập."
                },
                actionLabel = if (!uiState.hasCompletedAssessment) "📝 Khảo sát ngay" else null,
                action = if (!uiState.hasCompletedAssessment) {
                    { viewModel.startAssessment() }
                } else null,
                spotlightArea = SpotlightArea.CENTER
            ),
            onNext = { fitViewModel.nextTourStep() },
            onBack = { fitViewModel.prevTourStep() },
            onSkip = { fitViewModel.skipTour() },
            spotlightRect = workoutButtonBounds
        )
    }

    // ─── SAMPLE ROADMAP DIALOG ───
    if (uiState.showSampleRoadmapDialog) {
        SampleRoadmapDialog(
            onDismiss = { viewModel.dismissSampleRoadmap() },
            onStartAssessment = { viewModel.startAssessment() }
        )
    }

    // ─── FITNESS ASSESSMENT WIZARD ───
    if (uiState.showAssessmentWizard) {
        FitnessAssessmentWizard(
            onDismiss = { viewModel.dismissAssessmentWizard() },
            onSubmit = { goal, level, physicalCapacity, conditions, frequency, duration, equipment ->
                viewModel.submitAssessment(goal, level, physicalCapacity, conditions, frequency, duration, equipment)
            }
        )
    }

    // ─── FITNESS ASSESSMENT RESULT ───
    if (uiState.showAssessmentResultDialog) {
        AssessmentResultDialog(
            aiResponse = uiState.assessmentAiResponse,
            isLoading = uiState.isSubmittingAssessment,
            onDismiss = { viewModel.dismissAssessmentResult() },
            onFinish = { viewModel.finishAssessment() }
        )
    }

    // ─── POST-WORKOUT SURVEY DIALOG ───
    if (uiState.showSurveyDialog && !uiState.showSurveyResultDialog) {
        PostWorkoutSurveyDialog(
            dayIndex = uiState.surveyDayIndex,
            exercises = uiState.surveyExercises,
            isSubmitting = uiState.isSubmittingSurvey,
            onDismiss = { viewModel.dismissSurvey() },
            onSubmit = { difficulty, painLocs, intensity, changeExs, increaseSets, other ->
                viewModel.submitSurvey(difficulty, painLocs, intensity, changeExs, increaseSets, other)
            }
        )
    }

    // ─── POST-WORKOUT SURVEY RESULT DIALOG ───
    if (uiState.showSurveyResultDialog) {
        PostWorkoutSurveyResultDialog(
            aiResponse = uiState.surveyAiResponse,
            isLoading = uiState.isSubmittingSurvey,
            onDismiss = { viewModel.closeSurveyResult() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutMainUI(
    uiState: com.example.fitlocket.ui.viewmodel.WorkoutUiState,
    viewModel: WorkoutViewModel,
    scrollState: androidx.compose.foundation.ScrollState
) {
    var selectedDay by remember { mutableStateOf<PredefinedDayWorkout?>(null) }
    val currentDayOfWeek = remember {
        java.time.LocalDate.now().dayOfWeek.value
    }
    var showNotTodayWarning by remember { mutableStateOf(false) }
    var showRetakeAssessmentWarning by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // ─── HEADER ───
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "4 TUẦN",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))

                // Nút chọn thời gian nghỉ
                RestDurationButton(
                    current = uiState.selectedRestDuration,
                    showPicker = uiState.showRestPicker,
                    onTogglePicker = { viewModel.toggleRestPicker() },
                    onSelect = { viewModel.selectRestDuration(it) }
                )

                Spacer(Modifier.width(6.dp))

                // Nút thiết lập lại đánh giá thể chất AI
                IconButton(
                    onClick = { showRetakeAssessmentWarning = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Đánh giá lại thể chất",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Image(
                painter = painterResource(id = R.drawable.slogan_banner),
                contentDescription = "Banner khẩu hiệu",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.FillWidth
            )

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${(uiState.weeklyProgress * 100).toInt()}%",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(10.dp))
                LinearProgressIndicator(
                    progress = { uiState.weeklyProgress },
                    color = FitLocketTheme.colors.workout,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }

        // ─── LIST OF DAYS ───
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.weeklyWorkouts.forEachIndexed { index, day ->
                val isToday = (index == currentDayOfWeek - 1)

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isToday) Modifier.border(2.dp, FitLocketTheme.colors.workout, RoundedCornerShape(18.dp))
                            else Modifier
                        )
                        .alpha(if (isToday) 1f else 0.55f)
                        .clickable { selectedDay = day }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(day.colorLong)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(day.emoji, fontSize = 28.sp)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = day.dayName,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = day.description,
                                color = if (day.isRestDay) MaterialTheme.colorScheme.onSurfaceVariant else FitLocketTheme.colors.workout,
                                fontSize = 13.sp,
                                fontWeight = if (day.isRestDay) FontWeight.Normal else FontWeight.Medium
                            )
                            // Hiển thị số bài warmup/cooldown
                            if (!day.isRestDay && (day.warmupExercises.isNotEmpty() || day.cooldownExercises.isNotEmpty())) {
                                Row {
                                    if (day.warmupExercises.isNotEmpty()) {
                                        Text("🔥 ${day.warmupExercises.size} khởi động", 
                                            color = Color(0xFF4CAF50), fontSize = 10.sp)
                                    }
                                    if (day.cooldownExercises.isNotEmpty()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text("🧘 ${day.cooldownExercises.size} thư giãn",
                                            color = Color(0xFF0288D1), fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        if (!day.isRestDay) {
                            Icon(
                                Icons.Default.ChevronRight, null,
                                tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }


    // ─── DIALOG CHI TIẾT BÀI TẬP ───
    selectedDay?.let { day ->
        val dayIndex = uiState.weeklyWorkouts.indexOf(day)
        var isEditing by remember { mutableStateOf(false) }
        var editableExercises by remember(day.exercises) { mutableStateOf(day.exercises) }

        AlertDialog(
            onDismissRequest = { selectedDay = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Sửa bài tập ${day.dayName}" else "Bài tập ${day.dayName}",
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp
                        )
                        Text(
                            text = day.title, color = FitLocketTheme.colors.workout, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!day.isRestDay) {
                        IconButton(onClick = { isEditing = !isEditing }) {
                            Text(
                                text = if (isEditing) "Xem" else "Sửa",
                                color = FitLocketTheme.colors.workout, fontWeight = FontWeight.Bold, fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            text = {
                if (day.isRestDay) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(day.emoji, fontSize = 56.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Hôm nay là ngày nghỉ phục hồi. Hãy dành thời gian thư giãn cơ bắp, uống đủ nước và ngủ đủ giấc nhé! 💤",
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp
                        )
                    }
                } else if (isEditing) {
                    EditExercisesContent(
                        exercises = editableExercises,
                        onExercisesChange = { editableExercises = it }
                    )
                } else {
                    ViewExercisesContent(day = day)
                }
            },
            confirmButton = {
                if (isEditing) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            viewModel.resetWorkoutToDefault(dayIndex)
                            isEditing = false; selectedDay = null
                        }) { Text("Khôi phục", color = Color.Red, fontWeight = FontWeight.Bold) }
                        Button(onClick = {
                            viewModel.saveCustomWorkout(dayIndex, editableExercises)
                            isEditing = false; selectedDay = null
                        }, colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Lưu", fontWeight = FontWeight.Bold, color = Color.White) }
                    }
                } else if (!day.isRestDay) {
                    val dayIndex = uiState.weeklyWorkouts.indexOf(day)
                    val isToday = (dayIndex == currentDayOfWeek - 1)
                    Button(onClick = {
                        if (isToday) {
                            viewModel.startPredefinedWorkout(day, dayIndex)
                            selectedDay = null
                        } else {
                            showNotTodayWarning = true
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("BẮT ĐẦU TẬP", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary) }
                } else {
                    Button(onClick = { selectedDay = null },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Đóng", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
                }
            },
            dismissButton = {
                if (!isEditing && !day.isRestDay) {
                    TextButton(onClick = { selectedDay = null }) {
                        Text("Hủy", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        )

        // Dialog cảnh báo sai ngày tập
        if (showNotTodayWarning) {
            val todayName = uiState.weeklyWorkouts.getOrNull(currentDayOfWeek - 1)?.dayName ?: "Hôm nay"
            AlertDialog(
                onDismissRequest = { showNotTodayWarning = false },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "⚠️ Cảnh báo sai ngày tập",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Text(
                        text = "Hôm nay là $todayName. Bạn chỉ có thể bắt đầu tập luyện bài tập của ngày hôm nay để đảm bảo đúng lộ trình tập luyện!",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNotTodayWarning = false
                            selectedDay = uiState.weeklyWorkouts.getOrNull(currentDayOfWeek - 1)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Tập ngày hôm nay ngay", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNotTodayWarning = false }) {
                        Text("Hủy", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    }

    if (showRetakeAssessmentWarning) {
        RetakeAssessmentWarningDialog(
            onConfirm = {
                showRetakeAssessmentWarning = false
                viewModel.retakeAssessment()
            },
            onDismiss = { showRetakeAssessmentWarning = false }
        )
    }
}

// ========================================================================
//  EXERCISE IMAGE (with fallback)
// ========================================================================

/**
 * Hiển thị ảnh bài tập với fallback emoji nếu ảnh không tải được.
 */
@Composable
private fun ExerciseImageDisplay(
    imageUrl: String?,
    emoji: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    var showFallback by remember(imageUrl) { mutableStateOf(imageUrl.isNullOrBlank()) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (imageUrl != null && !showFallback) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(true)
                    .listener(onError = { _, _ -> showFallback = true })
                    .build(),
                contentDescription = "Hình ảnh bài tập",
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        }
        // Fallback nếu ảnh không tải được hoặc không có URL
        if (imageUrl == null || showFallback) {
            Text(emoji, fontSize = 22.sp)
        }
    }
}

// ─── REST DURATION BUTTON ───

@Composable
private fun RestDurationButton(
    current: RestDuration,
    showPicker: Boolean,
    onTogglePicker: () -> Unit,
    onSelect: (RestDuration) -> Unit
) {
    Box {
        TextButton(
            onClick = onTogglePicker,
            colors = ButtonDefaults.textButtonColors(contentColor = FitLocketTheme.colors.workout),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp)
        ) {
            Text("⏱️ ${current.seconds}s", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        DropdownMenu(
            expanded = showPicker,
            onDismissRequest = onTogglePicker
        ) {
            RestDuration.values().forEach { duration ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(duration.label, fontSize = 13.sp)
                            if (duration == current) {
                                Spacer(Modifier.width(8.dp))
                                Text("✓", color = FitLocketTheme.colors.workout, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    onClick = { onSelect(duration) }
                )
            }
        }
    }
}

// ─── EDIT EXERCISES CONTENT ───

@Composable
private fun EditExercisesContent(
    exercises: List<ParsedExercise>,
    onExercisesChange: (List<ParsedExercise>) -> Unit
) {
    Column {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(exercises) { index, ex ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${ex.emoji} Động tác ${index + 1}",
                                fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { onExercisesChange(exercises.toMutableList().apply { if (index in indices) removeAt(index) }) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Delete, null, tint = Color.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))

                        // Tên động tác
                        OutlinedTextField(
                            value = ex.name,
                            onValueChange = { newName ->
                                onExercisesChange(exercises.toMutableList().apply {
                                    if (index in indices) {
                                        this[index] = this[index].copy(name = newName)
                                    }
                                })
                            },
                            label = { Text("Tên động tác", fontSize = 10.sp) },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FitLocketTheme.colors.workout, unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                        Spacer(Modifier.height(6.dp))

                        // Sets + Reps/Duration + Weight
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = ex.sets.toString(),
                                onValueChange = { newSets ->
                                    val parsed = newSets.toIntOrNull() ?: 1
                                    onExercisesChange(exercises.toMutableList().apply {
                                        if (index in indices) {
                                            this[index] = this[index].copy(sets = parsed)
                                        }
                                    })
                                },
                                label = { Text("Hiệp", fontSize = 10.sp) },
                                singleLine = true, modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FitLocketTheme.colors.workout, unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            val isTimed = ex.durationSeconds != null
                            val countVal = if (isTimed) ex.durationSeconds.toString() else (ex.reps?.toString() ?: "12")

                            OutlinedTextField(
                                value = countVal,
                                onValueChange = { newVal ->
                                    val parsed = newVal.toIntOrNull() ?: 10
                                    onExercisesChange(exercises.toMutableList().apply {
                                        if (index in indices) {
                                            this[index] = if (isTimed) {
                                                this[index].copy(durationSeconds = parsed, reps = null)
                                            } else {
                                                this[index].copy(reps = parsed, durationSeconds = null)
                                            }
                                        }
                                    })
                                },
                                label = { Text(if (isTimed) "Giây" else "Lần", fontSize = 10.sp) },
                                singleLine = true, modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FitLocketTheme.colors.workout, unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            // Weight input
                            val weightStr = ex.weightKg?.let { if (it == it.toInt().toDouble()) it.toInt().toString() else it.toString() } ?: ""
                            OutlinedTextField(
                                value = weightStr,
                                onValueChange = { newW ->
                                    val w = newW.toDoubleOrNull()
                                    onExercisesChange(exercises.toMutableList().apply {
                                        if (index in indices) {
                                            this[index] = this[index].copy(weightKg = w)
                                        }
                                    })
                                },
                                label = { Text("Kg", fontSize = 10.sp) },
                                singleLine = true, modifier = Modifier.weight(0.8f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FitLocketTheme.colors.workout, unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            // Toggle timed/reps
                            IconButton(
                                onClick = {
                                    onExercisesChange(exercises.toMutableList().apply {
                                        if (index in indices) {
                                            val current = this[index]
                                            if (current.durationSeconds != null) {
                                                this[index] = current.copy(reps = 12, durationSeconds = null)
                                            } else {
                                                this[index] = current.copy(durationSeconds = 30, reps = null)
                                            }
                                        }
                                    })
                                },
                                modifier = Modifier.align(Alignment.CenterVertically).size(36.dp)
                            ) {
                                  Text(text = if (isTimed) "⏱️" else "🔢", fontSize = 18.sp)
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        // Rest seconds per exercise
                        val restStr = ex.restSeconds.toString()
                        OutlinedTextField(
                            value = restStr,
                            onValueChange = { newRest ->
                                val parsed = newRest.toIntOrNull() ?: 60
                                onExercisesChange(exercises.toMutableList().apply {
                                    if (index in indices) {
                                        this[index] = this[index].copy(restSeconds = parsed)
                                    }
                                })
                            },
                            label = { Text("Nghỉ (giây)", fontSize = 10.sp) },
                            singleLine = true, modifier = Modifier.width(120.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FitLocketTheme.colors.workout, unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                onExercisesChange(exercises + ParsedExercise(
                    name = "Động tác mới", sets = 3, reps = 12
                ))
            }) {
                Icon(Icons.Default.Add, null, tint = FitLocketTheme.colors.workout)
                Spacer(Modifier.width(6.dp))
                Text("Thêm động tác", color = FitLocketTheme.colors.workout, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ─── VIEW EXERCISES CONTENT ───

@Composable
private fun ViewExercisesContent(day: PredefinedDayWorkout) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Warmup section
        if (day.warmupExercises.isNotEmpty()) {
            item {
                Text("🔥 Khởi động", color = Color(0xFF4CAF50), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            items(day.warmupExercises) { ex ->
                MiniExerciseCard(ex, color = Color(0xFF4CAF50))
            }
        }

        // Main exercises
        item {
            Text("💪 Tập chính", color = FitLocketTheme.colors.workout, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        items(day.exercises) { ex ->
            MiniExerciseCard(ex, color = FitLocketTheme.colors.workout)
        }

        // Cooldown section
        if (day.cooldownExercises.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("🧘 Thư giãn", color = Color(0xFF0288D1), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            items(day.cooldownExercises) { ex ->
                MiniExerciseCard(ex, color = Color(0xFF0288D1))
            }
        }
    }
}

@Composable
private fun MiniExerciseCard(ex: ParsedExercise, color: Color) {
    // Tìm imageUrl từ ExerciseLibrary nếu có exerciseId
    val imageUrl = remember(ex.exerciseId, ex.name) {
        ex.exerciseId?.let { ExerciseLibrary.getById(it)?.imageUrl }
            ?: ExerciseLibrary.imageUrlByName(ex.name)
    }
    var showImgFallback by remember(imageUrl) { mutableStateOf(imageUrl == null) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Ảnh bài tập (hoặc emoji fallback) — dùng ExerciseImageDisplay helper
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (imageUrl != null && !showImgFallback) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .listener(onError = { _, _ -> showImgFallback = true })
                            .build(),
                        contentDescription = "Hình ảnh bài tập",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                if (imageUrl == null || showImgFallback) {
                    Text(ex.emoji, fontSize = 16.sp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(ex.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Row {
                    Text(
                        text = "${ex.sets} hiệp" +
                                (if (ex.reps != null) " x ${ex.reps} lần" else "") +
                                (if (ex.durationSeconds != null) " x ${ex.durationSeconds}s" else ""),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                    )
                    if (ex.weightKg != null) {
                        Spacer(Modifier.width(8.dp))
                        Text("🏋️ ${ex.weightKg}kg", color = FitLocketTheme.colors.workout, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ========================================================================
//  WORKOUT PLAYER
// ========================================================================

@Composable
private fun WorkoutPlayer(
    playerData: com.example.fitlocket.ui.viewmodel.WorkoutPlayerData,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
    onCompleteSet: () -> Unit,
    onSkipRest: () -> Unit,
    onCloseCelebration: () -> Unit,
    viewModel: WorkoutViewModel = viewModel()
) {
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> viewModel.onLifecyclePause()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleResume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            com.example.fitlocket.util.WorkoutSoundManager.stop()
        }
    }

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
    val isWarmup = playerData.playerState == WorkoutPlayerState.WARMING_UP
    val isCooldown = playerData.playerState == WorkoutPlayerState.COOLING_DOWN
    val ex = when (playerData.currentPhase) {
        WorkoutPhase.WARMUP -> playerData.warmupExercises.getOrNull(playerData.currentExerciseIndex)
        WorkoutPhase.COOLDOWN -> playerData.cooldownExercises.getOrNull(playerData.currentExerciseIndex)
        else -> playerData.currentExercise
    }

    // ─── Danh sách ảnh động lực (hiển thị ngẫu nhiên mỗi khoảng nghỉ) ───
    val motivationImages = listOf(
        R.drawable.rest_motivation_bg,
        R.drawable.rest_motivation_2,
        R.drawable.rest_motivation_3,
        R.drawable.rest_motivation_4,
        R.drawable.rest_motivation_5
    )
    // Chọn ảnh ngẫu nhiên, đổi mỗi khi hoàn thành 1 hiệp (totalSetsCompleted thay đổi)
    val randomRestImage by remember(playerData.totalSetsCompleted) {
        mutableStateOf(motivationImages.random())
    }

    val bgGradient = when {
        isWarmup -> listOf(Color(0xFF1A3300), Color(0xFF2D4D00), Color(0xFF1A3300))
        isCooldown -> listOf(Color(0xFF001A33), Color(0xFF002D4D), Color(0xFF001A33))
        else -> listOf(Color(0xFF1A0000), Color(0xFF2D0000), Color(0xFF1A0000))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ─── Nền gradient đầy màn hình (luôn dùng gradient tối) ───
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isResting)
                        Brush.verticalGradient(listOf(Color(0xFF0D0D0D), Color(0xFF1A1A2E)))
                    else
                        Brush.verticalGradient(bgGradient)
                )
        )
        // ─── Layout: controls cố định ở dưới, content cuộn ở trên ───
        Box(modifier = Modifier.fillMaxSize()) {
            // Content phía trên (có thể cuộn nếu nội dung dài)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 100.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Phase name badge
                if (playerData.phaseName.isNotEmpty()) {
                    Text(
                        text = playerData.phaseName,
                        color = when {
                            isWarmup -> Color(0xFF8BC34A)
                            isCooldown -> Color(0xFF42A5F5)
                            else -> FitLocketTheme.colors.workout
                        },
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                }
                // Progress
                Text(
                    text = "${playerData.totalSetsCompleted}/${playerData.totalSets} hiệp",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 12.sp
                )
                Spacer(Modifier.height(16.dp))

                if (isResting) {
                    val nextEx = playerData.exercises.getOrNull(playerData.currentExerciseIndex + 1)
                    RestContent(
                        remainingSeconds = playerData.timerSeconds,
                        nextExerciseName = playerData.nextExerciseName,
                        nextSet = if (playerData.isLastExercise && playerData.currentSet >= (ex?.sets ?: 1)) {
                            "Hoàn thành!"
                        } else {
                            "Hiệp ${playerData.currentSet}/${ex?.sets ?: 0}"
                        },
                        imageRes = randomRestImage,
                        nextExercise = nextEx,
                        onSkipRest = onSkipRest
                    )
                } else {
                    val totalSec = ex?.durationSeconds ?: 30
                    PlayingContent(
                        exerciseName = ex?.name ?: "...",
                        exerciseEmoji = ex?.emoji ?: "💪",
                        muscleGroupEmoji = ex?.muscleGroupEmoji,
                        videoUrl = ex?.videoUrl,
                        lottieUrl = ex?.lottieUrl,
                        lottieResId = ex?.lottieResId,
                        imageUrl = ex?.imageUrl,
                        currentSet = playerData.currentSet,
                        totalSets = ex?.sets ?: 3,
                        reps = ex?.reps,
                        weightKg = ex?.weightKg,
                        timerSeconds = if (ex?.durationSeconds != null) playerData.timerSeconds else null,
                        totalTimerSeconds = totalSec,
                        isPaused = isPaused,
                        onCompleteSet = onCompleteSet
                    )
                }
            }

            // Controls cố định ở dưới
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                            startY = 0f
                        )
                    )
                    .padding(bottom = 16.dp, top = 12.dp)
            ) {
                WorkoutControls(
                    isPaused = isPaused,
                    showDone = !isWarmup && !isCooldown,
                    onPauseResume = onPauseResume,
                    onSkip = onSkip,
                    onDone = onDone
                )
            }
        }
    }
}
// ─── PLAYING CONTENT ───

@Composable
private fun PlayingContent(
    exerciseName: String,
    exerciseEmoji: String,
    muscleGroupEmoji: String? = null,
    videoUrl: String? = null,
    lottieUrl: String? = null,
    lottieResId: Int? = null,
    imageUrl: String? = null,
    currentSet: Int,
    totalSets: Int,
    reps: Int?,
    weightKg: Double? = null,
    timerSeconds: Int?,
    totalTimerSeconds: Int = 30,
    isPaused: Boolean,
    onCompleteSet: () -> Unit
) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Hiệp $currentSet/$totalSets",
            color = FitLocketTheme.colors.workout, fontSize = 14.sp, fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))

        // ─── Visual Guidance Component ───
        VisualGuidanceComponent(
            exerciseName = exerciseName,
            exerciseEmoji = exerciseEmoji,
            muscleGroupEmoji = muscleGroupEmoji,
            videoUrl = videoUrl,
            lottieUrl = lottieUrl,
            lottieResId = lottieResId,
            imageUrl = imageUrl,
            isPaused = isPaused
        )

        Spacer(Modifier.height(10.dp))

        // Nút xem hướng dẫn trên YouTube
        TextButton(
            onClick = {
                val query = "hướng dẫn tập ${exerciseName.substringBefore(" (").trim()}"
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(query))
                )
                context.startActivity(intent)
            },
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.8f)),
            modifier = Modifier.height(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Xem video",
                tint = Color(0xFFFF0000), // YouTube Red
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("Xem hướng dẫn Video", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(8.dp))

        // Exercise name
        val pulseAlpha by if (!isPaused) {
            rememberInfiniteTransition(label = "playPulse").animateFloat(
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
            fontSize = 32.sp, fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center, lineHeight = 36.sp,
            modifier = Modifier.fillMaxWidth()
        )

        if (weightKg != null) {
            Text(
                text = "🏋️ ${weightKg}kg",
                color = FitLocketTheme.colors.workout, fontSize = 16.sp, fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))

        if (timerSeconds != null) {
            CircularTimer(seconds = timerSeconds, totalSeconds = totalTimerSeconds, isPaused = isPaused)
        } else if (reps != null) {
            Text(text = "$reps", fontSize = 72.sp, fontWeight = FontWeight.Black, color = FitLocketTheme.colors.workout)
            Text(text = "lần", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 18.sp)
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onCompleteSet,
            enabled = !isPaused,
            colors = ButtonDefaults.buttonColors(
                containerColor = FitLocketTheme.colors.workout,
                disabledContainerColor = Color(0xFF333333)
            ),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.height(56.dp).widthIn(min = 200.dp)
        ) {
            Icon(Icons.Default.Done, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (currentSet >= totalSets) "Xong động tác" else "Xong hiệp $currentSet",
                fontWeight = FontWeight.Bold, fontSize = 16.sp
            )
        }
    }
}

private fun formatMmSs(seconds: Int): String {
    val totalSec = seconds.coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
}

// ─── CIRCULAR TIMER ───

@Composable
private fun CircularTimer(
    seconds: Int,
    totalSeconds: Int = 30,
    isPaused: Boolean = false,
    color: Color = FitLocketTheme.colors.workout
) {
    val safeTotal = if (totalSeconds > 0) totalSeconds else 30
    val targetFraction = (seconds.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 300, easing = LinearEasing),
        label = "timerProgress"
    )

    val isWarning = seconds in 1..5 && !isPaused

    val pulseScale by if (isWarning) {
        rememberInfiniteTransition(label = "warningPulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseScale"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    val activeColor by animateColorAsState(
        targetValue = if (isWarning) Color(0xFFFF3D00) else color,
        animationSpec = tween(300),
        label = "timerColor"
    )

    val timerText = formatMmSs(seconds)

    Box(
        modifier = Modifier
            .size(180.dp)
            .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0xFF262626),
                radius = size.minDimension / 2 - 4f,
                center = Offset(size.width / 2, size.height / 2),
                style = Stroke(width = 10f)
            )
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                style = Stroke(width = 12f, cap = StrokeCap.Round),
                topLeft = Offset(4f, 4f),
                size = Size(size.width - 8f, size.height - 8f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isPaused) "||" else timerText,
                fontSize = if (isPaused) 36.sp else 44.sp,
                fontWeight = FontWeight.Black,
                color = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else if (isWarning) Color(0xFFFF3D00) else Color.White
            )
            if (isPaused) {
                Text(
                    text = "TẠM DỪNG ($timerText)",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = if (isWarning) "⚠️ SẮP HẾT GIỜ" else "thời gian",
                    color = if (isWarning) Color(0xFFFF5722) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    fontWeight = if (isWarning) FontWeight.Bold else FontWeight.Normal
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
    imageRes: Int,
    nextExercise: ParsedExercise? = null,
    onSkipRest: () -> Unit
) {
    val pulseAlpha = rememberInfiniteTransition(label = "restPulse").animateFloat(
        initialValue = 0.6f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing), repeatMode = RepeatMode.Reverse
        ), label = "restAlpha"
    )

    val totalRestSec = nextExercise?.restSeconds ?: 60
    val safeTotal = maxOf(remainingSeconds, totalRestSec)
    val targetFraction = if (safeTotal > 0) (remainingSeconds.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 300, easing = LinearEasing),
        label = "restProgress"
    )

    val isWarning = remainingSeconds in 1..5

    val warningPulseScale by if (isWarning) {
        rememberInfiniteTransition(label = "restWarningPulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "restPulseScale"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    val activeColor by animateColorAsState(
        targetValue = if (isWarning) Color(0xFFFF3D00) else Color.White,
        animationSpec = tween(300),
        label = "restColor"
    )

    val formattedRestText = formatMmSs(remainingSeconds)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ─── Phần trên: Timer + info ───
        Text(text = "💪", fontSize = 36.sp, modifier = Modifier.alpha(pulseAlpha.value))
        Spacer(Modifier.height(4.dp))
        Text(
            text = "NGHỈ NGƠI",
            color = Color.White.copy(alpha = pulseAlpha.value),
            fontSize = 20.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .size(140.dp)
                .graphicsLayer(scaleX = warningPulseScale, scaleY = warningPulseScale),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                drawArc(
                    color = Color.White.copy(alpha = 0.2f),
                    startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(8f, cap = StrokeCap.Round),
                    topLeft = Offset(3f, 3f), size = Size(size.width - 6f, size.height - 6f)
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f, sweepAngle = 360f * animatedFraction, useCenter = false,
                    style = Stroke(10f, cap = StrokeCap.Round),
                    topLeft = Offset(3f, 3f), size = Size(size.width - 6f, size.height - 6f)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formattedRestText,
                    fontSize = 38.sp, fontWeight = FontWeight.Black, color = activeColor
                )
                if (isWarning) {
                    Text(
                        text = "Chuẩn bị!",
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF3D00)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(text = "Tiếp theo:", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
        Text(
            text = nextExerciseName.uppercase(), color = Color.White,
            fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Text(text = nextSet, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)

        if (nextExercise != null) {
            Spacer(Modifier.height(8.dp))
            VisualGuidanceComponent(
                exerciseName = nextExercise.name,
                exerciseEmoji = nextExercise.emoji,
                muscleGroupEmoji = nextExercise.muscleGroupEmoji,
                videoUrl = nextExercise.videoUrl,
                lottieUrl = nextExercise.lottieUrl,
                lottieResId = nextExercise.lottieResId,
                imageUrl = nextExercise.imageUrl,
                isPaused = false,
                modifier = Modifier.size(120.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSkipRest,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
        ) { Text("Bỏ qua nghỉ", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White) }

        Spacer(Modifier.height(16.dp))

        // ─── Phần dưới: Ảnh động lực ngang ───
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = "Inspiration",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 150.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
    }
}

// ─── CONTROLS ───

@Composable
private fun WorkoutControls(
    isPaused: Boolean,
    showDone: Boolean = true,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledIconButton(
            onClick = onPauseResume,
            modifier = Modifier.size(60.dp), shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color(0xFF424242), contentColor = Color.White
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, null, modifier = Modifier.size(24.dp))
                Text(text = if (isPaused) "Tiếp" else "Tạm dừng", fontSize = 9.sp, fontWeight = FontWeight.Medium)
            }
        }

        FilledIconButton(
            onClick = onSkip,
            modifier = Modifier.size(60.dp), shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color(0xFF424242), contentColor = Color.White
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.SkipNext, null, modifier = Modifier.size(24.dp))
                Text("Bỏ qua", fontSize = 9.sp, fontWeight = FontWeight.Medium)
            }
        }

        if (showDone) {
            FilledIconButton(
                onClick = onDone,
                modifier = Modifier.size(60.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color(0xFF1B5E20), contentColor = FitLocketTheme.colors.success
                )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Done, null, modifier = Modifier.size(24.dp))
                    Text("Hoàn thành", fontSize = 9.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// ========================================================================
//  CELEBRATION
// ========================================================================

@Composable
private fun CelebrationScreen(
    xpEarned: Int,
    totalSets: Int,
    completedSets: Int,
    durationSeconds: Int,
    onClose: () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    val springTrophyScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "trophySpringScale"
    )

    val animatedXp by animateIntAsState(
        targetValue = if (isVisible) xpEarned else 0,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "animatedXpCounter"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "celebrationParticles")

    val particleDataList = remember {
        (0..15).map { index ->
            val angle = (index * (360f / 16f)) * (Math.PI.toFloat() / 180f)
            val radius = 90f + (index % 4) * 35f
            val icon = when (index % 6) {
                0 -> "🏆"
                1 -> "🌟"
                2 -> "✨"
                3 -> "⭐"
                4 -> "💪"
                else -> "🎉"
            }
            val color = listOf(
                Color(0xFFFF6D00),
                Color(0xFFFFD700),
                Color(0xFF00E676),
                Color(0xFF0288D1),
                Color(0xFFE91E63),
                Color(0xFFFF9800)
            )[index % 6]
            Triple(icon, color, Pair(angle, radius))
        }
    }

    val particleAnimProgress = particleDataList.mapIndexed { index, _ ->
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200 + (index % 5) * 200, delayMillis = index * 80, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "particleProgress$index"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF140026), Color(0xFF0A0A10), Color(0xFF000000))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        particleDataList.forEachIndexed { index, triple ->
            val icon = triple.first
            val particleColor = triple.second
            val angle = triple.third.first
            val baseRadius = triple.third.second

            val animVal = particleAnimProgress[index].value
            val currentRadius = baseRadius * (0.6f + 0.4f * animVal)
            val xOffset = (currentRadius * kotlin.math.cos(angle)).dp
            val yOffset = (currentRadius * kotlin.math.sin(angle) - (animVal * 30f)).dp

            Text(
                text = icon,
                fontSize = (20 + (index % 4) * 4).sp,
                color = particleColor.copy(alpha = (0.4f + 0.6f * animVal)),
                modifier = Modifier
                    .offset(x = xOffset, y = yOffset)
                    .graphicsLayer(
                        rotationZ = animVal * 360f,
                        scaleX = 0.8f + 0.4f * animVal,
                        scaleY = 0.8f + 0.4f * animVal
                    )
            )
        }

        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(animationSpec = tween(600)) + scaleIn(initialScale = 0.8f, animationSpec = spring()),
            exit = fadeOut(animationSpec = tween(300))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .graphicsLayer(scaleX = springTrophyScale, scaleY = springTrophyScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFFD700), Color(0xFFFF6D00), FitLocketTheme.colors.workout)
                            )
                        )
                        .border(3.dp, Color(0xFFFFF59D), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🏆", fontSize = 54.sp)
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = "🎉 HOÀN THÀNH XUẤT SẮC! 🎉",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Bạn vừa hoàn thành buổi tập hôm nay",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(20.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C24)),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(FitLocketTheme.colors.workout, Color(0xFFFFD700)))),
                    modifier = Modifier.fillMaxWidth(0.9f)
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
                            StatItem(
                                "⏱️",
                                "Thời gian",
                                formatMmSs(durationSeconds)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = Color(0xFF2C2C36))
                        Spacer(Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            FitLocketTheme.colors.workout.copy(alpha = 0.25f),
                                            Color(0xFFFFD700).copy(alpha = 0.25f)
                                        )
                                    )
                                )
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Kinh nghiệm",
                                    tint = Color(0xFFFFD700),
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "+$animatedXp XP",
                                    color = Color(0xFFFFD700),
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tiếp tục duy trì tập luyện mỗi ngày bạn nhé! 💪",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout, contentColor = Color.White),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(52.dp)
                ) {
                    Text("Tiếp tục", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun StatItem(icon: String, label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 24.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// ========================================================================
//  POST-WORKOUT SURVEY DIALOG
// ========================================================================

@Composable
private fun PostWorkoutSurveyDialog(
    dayIndex: Int,
    exercises: List<ParsedExercise>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        difficulty: String,
        painLocations: List<String>,
        intensityAdjustment: String,
        exercisesToChange: List<String>,
        increaseSetsExercises: List<String>,
        otherFeedback: String
    ) -> Unit
) {
    val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
    val dayName = dayNames.getOrElse(dayIndex) { "Hôm nay" }

    var selectedDifficulty by remember { mutableStateOf("") }
    val painOptions = listOf("Khớp gối", "Lưng", "Vai/Cổ", "Cổ tay/Khuỷu tay", "Không đau nhức")
    var selectedPain by remember { mutableStateOf(setOf<String>()) }
    
    val intensityOptions = listOf(
        "Giữ nguyên cường độ (Vừa sức)",
        "Giảm cường độ (Giảm hiệp/giây)",
        "Tăng cường độ (Tăng hiệp/giây)"
    )
    var selectedIntensity by remember { mutableStateOf("Giữ nguyên cường độ (Vừa sức)") }
    
    var exercisesToChange by remember { mutableStateOf(setOf<String>()) }
    var increaseSetsExercises by remember { mutableStateOf(setOf<String>()) }
    var otherFeedback by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "📝 Khảo sát sau buổi tập",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            if (isSubmitting) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = FitLocketTheme.colors.workout)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // ─── 1. Độ khó ───
                    Text(
                        text = "🔥 Độ khó bài tập $dayName",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Quá dễ 🥱", "Phù hợp 😊", "Quá khó 🥵").forEach { level ->
                            FilterChip(
                                selected = selectedDifficulty == level,
                                onClick = { selectedDifficulty = level },
                                label = { Text(level, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FitLocketTheme.colors.workout.copy(alpha = 0.2f),
                                    selectedLabelColor = FitLocketTheme.colors.workout
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    // ─── 2. Vị trí đau nhức ───
                    Text(
                        text = "🤕 Vị trí đau nhức (nếu có)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    painOptions.forEach { pain ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPain = if (pain == "Không đau nhức") {
                                        setOf(pain)
                                    } else {
                                        val newSet = selectedPain.toMutableSet()
                                        newSet.remove("Không đau nhức")
                                        if (newSet.contains(pain)) newSet.remove(pain) else newSet.add(pain)
                                        newSet
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = selectedPain.contains(pain),
                                onCheckedChange = {
                                    if (pain == "Không đau nhức") {
                                        selectedPain = if (selectedPain.contains(pain)) emptySet() else setOf(pain)
                                    } else {
                                        val newSet = selectedPain.toMutableSet()
                                        newSet.remove("Không đau nhức")
                                        if (newSet.contains(pain)) newSet.remove(pain) else newSet.add(pain)
                                        selectedPain = newSet
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = FitLocketTheme.colors.workout)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(pain, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    // ─── 3. Điều chỉnh cường độ ───
                    Text(
                        text = "⚡ Bạn muốn điều chỉnh cường độ thế nào?",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    intensityOptions.forEach { option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedIntensity = option }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selectedIntensity == option,
                                onClick = { selectedIntensity = option },
                                colors = RadioButtonDefaults.colors(selectedColor = FitLocketTheme.colors.workout)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(option, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    // ─── 4. Thay đổi bài tập ───
                    if (exercises.isNotEmpty()) {
                        Text(
                            text = "🔄 Bài tập bạn muốn THAY THẾ (đổi bài khác)?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "(Chọn bài bạn thấy không thích, quá mệt hoặc muốn đổi)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        exercises.forEach { ex ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val newSet = exercisesToChange.toMutableSet()
                                        if (newSet.contains(ex.name)) newSet.remove(ex.name) else newSet.add(ex.name)
                                        exercisesToChange = newSet
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = exercisesToChange.contains(ex.name),
                                    onCheckedChange = {
                                        val newSet = exercisesToChange.toMutableSet()
                                        if (newSet.contains(ex.name)) newSet.remove(ex.name) else newSet.add(ex.name)
                                        exercisesToChange = newSet
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = FitLocketTheme.colors.workout)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "${ex.emoji} ${ex.name}",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(12.dp))
                    }

                    // ─── 5. Tăng hiệp ───
                    if (exercises.isNotEmpty()) {
                        Text(
                            text = "📈 Bài tập muốn TĂNG THÊM hiệp",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "(Chọn bài bạn thấy quá dễ, muốn tập nhiều hơn)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        exercises.forEach { ex ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val newSet = increaseSetsExercises.toMutableSet()
                                        if (newSet.contains(ex.name)) newSet.remove(ex.name) else newSet.add(ex.name)
                                        increaseSetsExercises = newSet
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = increaseSetsExercises.contains(ex.name),
                                    onCheckedChange = {
                                        val newSet = increaseSetsExercises.toMutableSet()
                                        if (newSet.contains(ex.name)) newSet.remove(ex.name) else newSet.add(ex.name)
                                        increaseSetsExercises = newSet
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = FitLocketTheme.colors.workout)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "${ex.emoji} ${ex.name} (${ex.sets} hiệp)",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(12.dp))
                    }

                    // ─── 6. Ý kiến khác ───
                    Text(
                        text = "💬 Ý kiến đóng góp khác",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = otherFeedback,
                        onValueChange = { otherFeedback = it },
                        placeholder = { Text("Nhập ý kiến của bạn...", fontSize = 13.sp) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FitLocketTheme.colors.workout,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }
            }
        },
        confirmButton = {
            if (!isSubmitting) {
                Button(
                    onClick = {
                        onSubmit(
                            selectedDifficulty,
                            selectedPain.toList(),
                            selectedIntensity,
                            exercisesToChange.toList(),
                            increaseSetsExercises.toList(),
                            otherFeedback
                        )
                    },
                    enabled = selectedDifficulty.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Gửi phản hồi", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        },
        dismissButton = {
            if (!isSubmitting) {
                TextButton(onClick = onDismiss) {
                    Text("Bỏ qua", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

// ========================================================================
//  RETAKE ASSESSMENT WARNING DIALOG
// ========================================================================

@Composable
private fun RetakeAssessmentWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "⚠️ Xác nhận làm lại khảo sát",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = "Nếu làm lại khảo sát, toàn bộ lộ trình và bài tập hiện tại của bạn sẽ bị mất và được thay thế bằng lộ trình mới từ AI. Bạn có chắc chắn muốn tiếp tục?",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Đồng ý", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

// ========================================================================
//  POST-WORKOUT SURVEY RESULT DIALOG
// ========================================================================

@Composable
private fun PostWorkoutSurveyResultDialog(
    aiResponse: String?,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isLoading) "⏳ Đang phân tích..." else "✅ Điều chỉnh hoàn tất",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (isLoading) {
                    // Trạng thái loading
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = FitLocketTheme.colors.workout,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Cảm ơn bạn đã phản hồi! Tôi đang phân tích và điều chỉnh lịch tập của bạn...",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // Đã có phản hồi từ AI
                    Text(
                        text = "Cảm ơn bạn đã phản hồi! Tôi đã điều chỉnh lịch tập của bạn dựa trên phản hồi.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))

                    // Hiển thị phản hồi từ AI
                    if (aiResponse != null && aiResponse.isNotBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "🤖 FitBot nói:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = FitLocketTheme.colors.workout
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = com.example.fitlocket.util.parseMarkdown(aiResponse ?: ""),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (isLoading) "Đang xử lý..." else "Đóng",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        },
        dismissButton = {}
    )
}

// ─── ĐÁNH GIÁ THỂ CHẤT BAN ĐẦU ───

@Composable
private fun StepIndicatorHeader(currentStep: Int) {
    val steps = listOf(
        Pair(Icons.Default.Person, "Mục tiêu"),
        Pair(Icons.Default.Favorite, "Sức khỏe"),
        Pair(Icons.AutoMirrored.Filled.List, "Lịch tập"),
        Pair(Icons.Default.Build, "Dụng cụ")
    )
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        // Line behind the circles
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(2.dp)
        ) {
            drawLine(
                color = Color.LightGray.copy(alpha = 0.5f),
                start = Offset(0f, size.height / 2),
                end = Offset(size.width, size.height / 2),
                strokeWidth = 2.dp.toPx()
            )
        }
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, pair ->
                val stepNum = index + 1
                val isActive = stepNum == currentStep
                val isCompleted = stepNum < currentStep && currentStep > 0
                
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(70.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isActive -> FitLocketTheme.colors.workout
                                    isCompleted -> Color(0xFF0288D1)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .border(
                                width = 2.dp,
                                color = when {
                                    isActive -> FitLocketTheme.colors.workout
                                    isCompleted -> Color(0xFF0288D1)
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Hoàn thành",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = pair.first,
                                contentDescription = "Bước",
                                tint = if (isActive) Color.White else Color.Gray.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = pair.second,
                        fontSize = 11.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        color = if (isActive) FitLocketTheme.colors.workout else Color.Gray.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkoutAssessmentOnboarding(
    uiState: com.example.fitlocket.ui.viewmodel.WorkoutUiState,
    viewModel: WorkoutViewModel,
    onButtonPositioned: (Rect) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Step Header at the top
        StepIndicatorHeader(currentStep = 0)

        Spacer(Modifier.height(24.dp))

        // Title and Subtitle
        Text(
            text = "Thiết kế lộ trình tập hoàn hảo",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Trả lời 4 câu hỏi nhanh để nhận lịch tập cá nhân hóa từ AI tối ưu theo mục tiêu của bạn.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(Modifier.height(28.dp))

        // Sample Preview Card (MuscleWiki style)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .clickable { viewModel.showSampleRoadmap() },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Preview Tag
                Box(
                    modifier = Modifier
                        .background(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Xem trước lộ trình mẫu",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left side: glowing robot PT emoji Box
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        FitLocketTheme.colors.workout.copy(alpha = 0.15f),
                                        FitLocketTheme.colors.workout.copy(alpha = 0.05f)
                                    )
                                )
                            )
                            .border(1.5.dp, FitLocketTheme.colors.workout.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🤖", fontSize = 36.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "FitBot PT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FitLocketTheme.colors.workout
                            )
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    // Right side: Sample exercise list
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "NGÀY 1 - TOÀN THÂN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = FitLocketTheme.colors.workout
                        )

                        val sampleExercises = listOf(
                            Pair("Đẩy ngực nằm (Bench Press)", "3 x 8-12"),
                            Pair("Kéo lưng tạ đòn (Barbell Row)", "3 x 8-12"),
                            Pair("Gánh đùi (Squat)", "3 x 8-12"),
                            Pair("Đẩy vai tạ đơn (Shoulder Press)", "3 x 10-12"),
                            Pair("Cuốn tạ tay trước (Bicep Curl)", "2 x 12-15")
                        )

                        sampleExercises.forEach { (name, format) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = name,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = format,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(36.dp))

        // Get Started Button
        Button(
            onClick = { viewModel.startAssessment() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .shadow(6.dp, RoundedCornerShape(14.dp), spotColor = Color(0xFF0288D1))
                .onGloballyPositioned { coordinates ->
                    onButtonPositioned(coordinates.boundsInRoot())
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Bắt đầu ngay",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Mất chưa đầy 30 giây",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun ProgressChip(text: String) {
    Surface(
        color = Color(0xFFE3F2FD),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0xFF81D4FA))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Hoàn thành",
                    tint = Color(0xFF0288D1),
                    modifier = Modifier.size(12.dp)
                )
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                fontSize = 11.sp,
                color = Color(0xFF01579B),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ProgressChipsRow(
    selectedGoal: String,
    selectedLevel: String,
    selectedConditions: List<String>,
    selectedFrequency: String,
    selectedDuration: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selectedGoal.isNotEmpty()) {
            val shortGoal = when {
                selectedGoal.contains("Giảm cân") -> "🔥 Giảm cân"
                selectedGoal.contains("Tăng cân") -> "💪 Tăng cơ"
                selectedGoal.contains("thể lực") -> "⚡ Thể lực"
                else -> "🎯 Sức khỏe"
            }
            ProgressChip(text = shortGoal)
        }
        if (selectedLevel.isNotEmpty()) {
            val shortLevel = when {
                selectedLevel.contains("mới bắt đầu") -> "🌱 Người mới"
                selectedLevel.contains("Trung bình") -> "🏃 Trung bình"
                else -> "⚡ Nâng cao"
            }
            ProgressChip(text = shortLevel)
        }
        if (selectedConditions.isNotEmpty()) {
            if (selectedConditions.contains("Bình thường, không chấn thương")) {
                ProgressChip(text = "✅ Khỏe mạnh")
            } else {
                ProgressChip(text = "🤕 Hạn chế (${selectedConditions.size})")
            }
        }
        if (selectedFrequency.isNotEmpty() && selectedDuration.isNotEmpty()) {
            val shortFreq = when {
                selectedFrequency.contains("2 - 3") -> "2-3 buổi"
                selectedFrequency.contains("3 - 4") -> "3-4 buổi"
                else -> "4-5 buổi"
            }
            val shortDur = when {
                selectedDuration.contains("15 - 30") -> "15-30p"
                selectedDuration.contains("30 - 45") -> "30-45p"
                selectedDuration.contains("45 - 60") -> "45-60p"
                else -> "60p+"
            }
            ProgressChip(text = "📅 $shortFreq ($shortDur)")
        }
    }
}

@Composable
private fun SurveyCard(
    text: String,
    emoji: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                FitLocketTheme.colors.workout.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) FitLocketTheme.colors.workout else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) FitLocketTheme.colors.workout.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 20.sp)
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text = text,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) FitLocketTheme.colors.workout else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(FitLocketTheme.colors.workout),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Hoàn thành",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp)
                        .size(20.dp)
                        .border(1.5.dp, Color.LightGray.copy(alpha = 0.5f), CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FitnessAssessmentWizard(
    onDismiss: () -> Unit,
    onSubmit: (goal: String, level: String, physicalCapacity: String, conditions: List<String>, frequency: String, duration: String, equipment: String) -> Unit
) {
    var step by remember { mutableStateOf(1) }

    // State for selections
    var selectedGoal by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf("") }
    var selectedPhysicalCapacity by remember { mutableStateOf("") }
    val selectedConditions = remember { mutableStateListOf<String>() }
    val selectedDays = remember { mutableStateListOf<Int>() }
    var selectedFrequency by remember { mutableStateOf("") }
    var selectedDuration by remember { mutableStateOf("") }
    var equipmentCategory by remember { mutableStateOf("Full Gym") } // "Full Gym", "Home Gym", "Bodyweight"
    val selectedHomeTools = remember { mutableStateListOf<String>() }

    val goalsMapping = listOf(
        Triple("Giảm cân & Đốt mỡ", "🔥", "Giảm cân & Đốt mỡ thừa"),
        Triple("Tăng cân & Tăng cơ", "💪", "Tăng cân & Tăng cơ bắp"),
        Triple("Tăng thể lực & Sức bền", "⚡", "Tăng thể lực & Sức bền"),
        Triple("Giữ dáng & Sức khỏe", "🎯", "Duy trì vóc dáng & Sức khỏe chung")
    )

    val levelsMapping = listOf(
        Triple("Người mới bắt đầu", "🌱", "Người mới bắt đầu (Ít khi tập luyện, dưới 1 tháng kinh nghiệm)"),
        Triple("Trung bình (Tập 1-2 lần/tuần)", "🏃", "Trung bình (Tập 1-2 lần / tuần, 1-6 tháng kinh nghiệm)"),
        Triple("Nâng cao (Tập >3 lần/tuần)", "⚡", "Nâng cao (Tập trên 3 lần / tuần, trên 6 tháng kinh nghiệm)")
    )

    val physicalCapacityMapping = listOf(
        Triple("Thể lực yếu", "🐢", "Thể lực yếu: Đi bộ nhanh 10 phút đã mệt, khó hít đất, không leo cầu thang được nhiều tầng"),
        Triple("Thể lực trung bình", "🚶", "Thể lực trung bình: Có thể đi bộ 30 phút, leo được 3-5 tầng cầu thang, hít đất được 5-15 cái"),
        Triple("Thể lực tốt", "🏃", "Thể lực tốt: Có thể chạy bộ 15-20 phút liên tục, hít đất 15-30 cái, squat tốt"),
        Triple("Thể lực xuất sắc", "🔥", "Thể lực xuất sắc: Chạy bộ trên 30 phút, hít đất 30+ cái, tập gym đều đặn không mệt mỏi")
    )

    val conditionsMapping = listOf(
        Triple("Bình thường, không chấn thương", "✅", "Bình thường, không chấn thương"),
        Triple("Đau khớp gối / Cổ chân", "🦵", "Đau khớp gối / Cổ chân"),
        Triple("Đau thắt lưng / Cột sống", "🦴", "Đau thắt lưng / Cột sống"),
        Triple("Vấn đề tim mạch / Huyết áp", "❤️", "Vấn đề tim mạch / Huyết áp cao"),
        Triple("Đau vai / Cổ tay", "💪", "Đau vai / Cổ tay")
    )

    val weekDays = listOf(
        Pair("T2", 0),
        Pair("T3", 1),
        Pair("T4", 2),
        Pair("T5", 3),
        Pair("T6", 4),
        Pair("T7", 5),
        Pair("CN", 6)
    )

    val durationsMapping = listOf(
        Triple("Tập nhanh (15 - 30 phút/buổi)", "⏱️", "Tập nhanh (15 - 30 phút / buổi)"),
        Triple("Trung bình (30 - 45 phút/buổi)", "🕒", "Trung bình (30 - 45 phút / buổi)"),
        Triple("Tiêu chuẩn (45 - 60 phút/buổi)", "⏰", "Tiêu chuẩn (45 - 60 phút / buổi)"),
        Triple("Chuyên sâu (Trên 60 phút/buổi)", "⏳", "Chuyên sâu (Trên 60 phút / buổi)")
    )

    val homeEquipments = listOf(
        Triple("Tạ đòn (Barbell)", "🏋️‍♂️", "Tạ đòn"),
        Triple("Tạ đơn (Dumbbell)", "🏋️", "Tạ đơn"),
        Triple("Tạ ấm (Kettlebell)", "🔔", "Tạ ấm"),
        Triple("Máy tập (Machine)", "🦾", "Máy tập"),
        Triple("Cáp tập (Cables)", "🪢", "Cáp tập"),
        Triple("Dây kháng lực (Band)", "🎗️", "Dây kháng lực")
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top header bar (Title + Close button)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 1) {
                        IconButton(onClick = { step-- }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Quay lại",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }

                    Text(
                        text = "Khảo sát thể chất",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Đóng",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Horizontal thin progress bar
                LinearProgressIndicator(
                    progress = { step / 4f },
                    color = FitLocketTheme.colors.workout,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )

                // 4 Steps Header indicators
                StepIndicatorHeader(currentStep = step)

                // Summary chips for previous steps
                if (step > 1) {
                    ProgressChipsRow(
                        selectedGoal = selectedGoal,
                        selectedLevel = selectedLevel,
                        selectedConditions = selectedConditions.toList(),
                        selectedFrequency = selectedFrequency,
                        selectedDuration = selectedDuration
                    )
                }

                // Question Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (step) {
                        1 -> {
                            // Step 1: Mục tiêu & Thể chất
                            Text(
                                text = "Mục tiêu tập luyện chính của bạn là gì?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val item1 = goalsMapping[0]
                                    SurveyCard(
                                        text = item1.first,
                                        emoji = item1.second,
                                        isSelected = selectedGoal == item1.third,
                                        onClick = { selectedGoal = item1.third },
                                        modifier = Modifier.weight(1f)
                                    )
                                    val item2 = goalsMapping[1]
                                    SurveyCard(
                                        text = item2.first,
                                        emoji = item2.second,
                                        isSelected = selectedGoal == item2.third,
                                        onClick = { selectedGoal = item2.third },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val item3 = goalsMapping[2]
                                    SurveyCard(
                                        text = item3.first,
                                        emoji = item3.second,
                                        isSelected = selectedGoal == item3.third,
                                        onClick = { selectedGoal = item3.third },
                                        modifier = Modifier.weight(1f)
                                    )
                                    val item4 = goalsMapping[3]
                                    SurveyCard(
                                        text = item4.first,
                                        emoji = item4.second,
                                        isSelected = selectedGoal == item4.third,
                                        onClick = { selectedGoal = item4.third },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = "Kinh nghiệm / Thể lực tập luyện hiện tại?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                levelsMapping.forEach { item ->
                                    SurveyCard(
                                        text = item.first,
                                        emoji = item.second,
                                        isSelected = selectedLevel == item.third,
                                        onClick = { selectedLevel = item.third }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = "Khả năng thể chất thực tế của bạn?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Đánh giá dựa trên sức bền và thể lực thực tế — không phụ thuộc vào cân nặng hay vóc dáng.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                physicalCapacityMapping.forEach { item ->
                                    SurveyCard(
                                        text = item.first,
                                        emoji = item.second,
                                        isSelected = selectedPhysicalCapacity == item.third,
                                        onClick = { selectedPhysicalCapacity = item.third }
                                    )
                                }
                            }
                        }
                        2 -> {
                            // Step 2: Sức khỏe & Hạn chế
                            Text(
                                text = "Tình trạng sức khỏe & hạn chế chấn thương?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "AI FitBot sẽ tự động tránh các bài tập gây áp lực lên vùng bị đau nhức của bạn.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                conditionsMapping.forEach { item ->
                                    val isSelected = selectedConditions.contains(item.third)
                                    SurveyCard(
                                        text = item.first,
                                        emoji = item.second,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (item.third == "Bình thường, không chấn thương") {
                                                selectedConditions.clear()
                                                selectedConditions.add(item.third)
                                            } else {
                                                selectedConditions.remove("Bình thường, không chấn thương")
                                                if (isSelected) {
                                                    selectedConditions.remove(item.third)
                                                } else {
                                                    selectedConditions.add(item.third)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        3 -> {
                            // Step 3: Tần suất (Chọn ngày tập cụ thể) & Thời lượng
                            Text(
                                text = "Những ngày nào bạn có thể tập luyện?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                weekDays.forEach { (label, index) ->
                                    val isSelected = selectedDays.contains(index)
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color(0xFF0288D1) else MaterialTheme.colorScheme.surface)
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) Color(0xFF0288D1) else Color.LightGray.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                if (isSelected) selectedDays.remove(index) else selectedDays.add(index)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            if (selectedDays.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Hoàn thành",
                                        tint = Color(0xFF2E7D32),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Tuyệt vời! Bạn đã chọn ${selectedDays.size} ngày tập mỗi tuần.",
                                        fontSize = 13.sp,
                                        color = Color(0xFF2E7D32),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = "Thời lượng rảnh tối đa mỗi buổi tập?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                durationsMapping.forEach { item ->
                                    SurveyCard(
                                        text = item.first,
                                        emoji = item.second,
                                        isSelected = selectedDuration == item.third,
                                        onClick = { selectedDuration = item.third }
                                    )
                                }
                            }
                        }
                        4 -> {
                            // Step 4: Dụng cụ & Địa điểm (MuscleWiki checklist)
                            Text(
                                text = "Không gian tập và dụng cụ sẵn có của bạn?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple("Full Gym", "🏢", "Phòng Gym"),
                                    Triple("Home Gym", "🏋️", "Tự chọn"),
                                    Triple("Bodyweight", "🏠", "Tay không")
                                ).forEach { (category, emoji, label) ->
                                    val isSelected = equipmentCategory == category
                                    Card(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { equipmentCategory = category },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) Color(0xFF0288D1).copy(alpha = 0.08f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        ),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) Color(0xFF0288D1) else Color.LightGray.copy(alpha = 0.3f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(text = emoji, fontSize = 24.sp)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = label,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color(0xFF0288D1) else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            
                            if (equipmentCategory == "Home Gym") {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Chọn dụng cụ bạn có sẵn:",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    homeEquipments.chunked(2).forEach { rowItems ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            rowItems.forEach { item ->
                                                val isToolSelected = selectedHomeTools.contains(item.third)
                                                Card(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable {
                                                            if (isToolSelected) selectedHomeTools.remove(item.third)
                                                            else selectedHomeTools.add(item.third)
                                                        },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = if (isToolSelected) Color(0xFF0288D1).copy(alpha = 0.08f)
                                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                                    ),
                                                    border = BorderStroke(
                                                        width = if (isToolSelected) 1.5.dp else 1.dp,
                                                        color = if (isToolSelected) Color(0xFF0288D1) else Color.LightGray.copy(alpha = 0.3f)
                                                    )
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(text = item.second, fontSize = 20.sp)
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = item.first,
                                                            fontSize = 12.sp,
                                                            fontWeight = if (isToolSelected) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (isToolSelected) Color(0xFF0288D1) else MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (isToolSelected) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(16.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(0xFF0288D1)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                 Icon(
                                                                     imageVector = Icons.Default.Check,
                                                                     contentDescription = "Đã chọn",
                                                                     tint = Color.White,
                                                                     modifier = Modifier.size(10.dp)
                                                                 )
                                                            }
                                                        } else {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(16.dp)
                                                                    .border(1.dp, Color.LightGray, CircleShape)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (rowItems.size < 2) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action buttons
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    tonalElevation = 2.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (step > 1) {
                            OutlinedButton(
                                onClick = { step-- },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Quay lại", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        }

                        val isNextEnabled = when (step) {
                            1 -> selectedGoal.isNotEmpty() && selectedLevel.isNotEmpty() && selectedPhysicalCapacity.isNotEmpty()
                            2 -> selectedConditions.isNotEmpty()
                            3 -> selectedDays.isNotEmpty() && selectedDuration.isNotEmpty()
                            4 -> if (equipmentCategory == "Home Gym") selectedHomeTools.isNotEmpty() else true
                            else -> false
                        }

                        Button(
                            onClick = {
                                if (step < 4) {
                                    if (step == 3) {
                                        val sortedDays = selectedDays.sorted()
                                        val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
                                        val selectedDayNames = sortedDays.map { dayNames[it] }
                                        selectedFrequency = "Tập ${selectedDays.size} buổi / tuần vào các ngày: ${selectedDayNames.joinToString(", ")}"
                                    }
                                    step++
                                } else {
                                    val finalEquipment = when (equipmentCategory) {
                                        "Full Gym" -> "Phòng Gym (Đầy đủ dụng cụ)"
                                        "Bodyweight" -> "Tập tại nhà (Không cần dụng cụ)"
                                        else -> {
                                            if (selectedHomeTools.isEmpty()) {
                                                "Tập tại nhà (Không cần dụng cụ)"
                                            } else {
                                                "Tập tại nhà có dụng cụ: ${selectedHomeTools.joinToString(", ")}"
                                            }
                                        }
                                    }
                                    onSubmit(
                                        selectedGoal,
                                        selectedLevel,
                                        selectedPhysicalCapacity,
                                        selectedConditions.toList(),
                                        selectedFrequency,
                                        selectedDuration,
                                        finalEquipment
                                    )
                                }
                            },
                            enabled = isNextEnabled,
                            modifier = Modifier
                                .weight(if (step > 1) 2f else 1f)
                                .height(52.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0288D1),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (step < 4) "Tiếp theo" else "Hoàn thành & Phân tích",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssessmentResultDialog(
    aiResponse: String?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onFinish: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (!isLoading) onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        title = {
            Text(
                text = if (isLoading) "🤖 AI đang xây dựng lịch tập..." else "📋 Lộ trình tập riêng của bạn",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 20.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalAlignment = if (isLoading && aiResponse.isNullOrBlank()) Alignment.CenterHorizontally else Alignment.Start
            ) {
                if (isLoading && aiResponse.isNullOrBlank()) {
                    Spacer(Modifier.height(32.dp))
                    CircularProgressIndicator(
                        color = FitLocketTheme.colors.workout,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Đang kết nối huấn luyện viên AI...",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(32.dp))
                } else {
                    val responseText = aiResponse ?: ""
                    // Render response with markdown support
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "🤖 Lịch tập thiết kế bởi FitBot:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = FitLocketTheme.colors.workout
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = com.example.fitlocket.util.parseMarkdown(responseText),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    if (isLoading) {
                        Spacer(Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = FitLocketTheme.colors.workout,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "FitBot đang thiết lập lịch tập...",
                                fontSize = 12.sp,
                                color = FitLocketTheme.colors.workout,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onFinish,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isLoading) "Đang xử lý..." else "BẮT ĐẦU LUYỆN TẬP!",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (!isLoading) {
                TextButton(onClick = onDismiss) {
                    Text("Đóng", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

@Composable
private fun SampleRoadmapDialog(
    onDismiss: () -> Unit,
    onStartAssessment: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📋 Lộ Trình Tập Mẫu (4 Tuần)",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Đóng",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Intro subtitle
                Text(
                    text = "Đây là lộ trình mẫu chuẩn giúp cân bằng các nhóm cơ toàn thân và tối ưu sức bền. Để nhận lịch cá nhân hóa từ AI, hãy thực hiện khảo sát thể chất.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )

                Spacer(Modifier.height(20.dp))

                // List of sample weeks/days
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    val sampleWeeks = listOf(
                        Pair("TUẦN 1 & 2: THÍCH NGHI & KÍCH HOẠT CƠ", listOf(
                            Triple("Thứ 2 (Toàn thân)", "Tập trung các bài đa khớp (Compound): Squat, Bench Press, Barbell Row để kích hoạt hệ thần kinh.", listOf("Bench Press (3x10)", "Squat (3x10)", "Barbell Row (3x10)")),
                            Triple("Thứ 4 (Cardio & Bụng)", "Gia tăng sức bền tim mạch và làm săn chắc cơ trung tâm.", listOf("Plank (3x60s)", "Bicycle Crunch (3x15)", "Jumping Jacks (3x45s)")),
                            Triple("Thứ 6 (Pha cơ/Lực)", "Bài tập kết hợp thân trên & thân dưới tăng cường trao đổi chất.", listOf("Deadlift (3x8)", "Military Press (3x10)", "Lunges (3x12)")),
                        )),
                        Pair("TUẦN 3 & 4: TĂNG CƯỜNG THỂ LỰC & CƯỜNG ĐỘ", listOf(
                            Triple("Thứ 2 (Thân trên - Push)", "Kích thích cơ ngực, vai, tay sau phát triển.", listOf("Incline Dumbbell Press (4x10)", "Lateral Raise (3x12)", "Tricep Pushdown (4x12)")),
                            Triple("Thứ 4 (Thân dưới - Pull)", "Xây dựng cơ đùi sau, mông và lưng xô.", listOf("Romanian Deadlift (4x10)", "Lat Pulldown (4x12)", "Leg Curl (3x15)")),
                            Triple("Thứ 6 (Toàn thân tối ưu)", "Kết hợp tất cả các chuyển động căn bản để đốt mỡ tối đa.", listOf("Thruster (3x10)", "Pull-up / Inverted Row (3x10)", "Kettlebell Swing (3x15)")),
                        ))
                    )

                    sampleWeeks.forEach { (weekTitle, days) ->
                        Text(
                            text = weekTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = FitLocketTheme.colors.workout,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        days.forEach { (dayName, dayDesc, exercises) ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = dayName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = dayDesc,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 15.sp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Danh sách bài tập mẫu:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    exercises.forEach { ex ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "•",
                                                fontSize = 12.sp,
                                                color = FitLocketTheme.colors.workout,
                                                modifier = Modifier.width(12.dp)
                                            )
                                            Text(
                                                text = ex,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Bottom CTA action button to transition to assessment
                Button(
                    onClick = {
                        onDismiss()
                        onStartAssessment()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Nhận lộ trình cá nhân hóa từ AI ngay",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
