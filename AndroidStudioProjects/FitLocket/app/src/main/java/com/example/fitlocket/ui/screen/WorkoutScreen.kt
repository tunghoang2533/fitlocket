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
import androidx.compose.runtime.livedata.observeAsState
import com.example.fitlocket.ui.viewmodel.ParsedExercise
import com.example.fitlocket.ui.viewmodel.PredefinedDayWorkout
import com.example.fitlocket.ui.viewmodel.RestDuration
import com.example.fitlocket.ui.viewmodel.WorkoutPhase
import com.example.fitlocket.data.model.ExerciseInfo
import com.example.fitlocket.data.model.ExerciseLibrary
import com.example.fitlocket.data.model.MuscleGroup
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay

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
                onCloseCelebration = { viewModel.closeCelebration() }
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
        val tourVisible by fitViewModel.showAppTour.observeAsState(false)
        val tourStep by fitViewModel.tourStep.observeAsState(1)
        GameTourOverlay(
            visible = tourVisible == true && tourStep == 4,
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
                spotlightArea = SpotlightArea.CENTER
            ),
            onNext = { fitViewModel.nextTourStep() },
            onBack = { fitViewModel.prevTourStep() },
            onSkip = { fitViewModel.skipTour() },
            spotlightRect = workoutButtonBounds
        )
    }

    // ─── FITNESS ASSESSMENT WIZARD ───
    if (uiState.showAssessmentWizard) {
        FitnessAssessmentWizard(
            onDismiss = { viewModel.dismissAssessmentWizard() },
            onSubmit = { goal, level, conditions, equipment ->
                viewModel.submitAssessment(goal, level, conditions, equipment)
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
            onSubmit = { difficulty, painLocs, increaseSets, other ->
                viewModel.submitSurvey(difficulty, painLocs, increaseSets, other)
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
                    onClick = { viewModel.retakeAssessment() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Đánh giá lại thể chất",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Nút kho bài tập
                IconButton(
                    onClick = { viewModel.toggleExerciseLibrary() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Kho bài tập",
                        tint = FitLocketTheme.colors.workout,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Image(
                painter = painterResource(id = R.drawable.slogan_banner),
                contentDescription = null,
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
                    progress = uiState.weeklyProgress,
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

    // ─── EXERCISE LIBRARY DIALOG ───
    if (uiState.showExerciseLibrary) {
        ExerciseLibraryDialog(
            onDismiss = { viewModel.toggleExerciseLibrary() },
            onSelectExercise = { exerciseInfo ->
                // Thêm vào ngày được chọn gần nhất
                val todayIdx = currentDayOfWeek - 1
                viewModel.addExerciseFromLibrary(todayIdx, exerciseInfo)
            }
        )
    }

    // ─── DIALOG CHI TIẾT BÀI TẬP ───
    selectedDay?.let { day ->
        val dayIndex = uiState.weeklyWorkouts.indexOf(day)
        var isEditing by remember { mutableStateOf(false) }
        var editableExercises by remember(day.exercises) { mutableStateOf(day.exercises) }
        var showLibraryForEdit by remember { mutableStateOf(false) }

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
                        onExercisesChange = { editableExercises = it },
                        onShowLibrary = { showLibraryForEdit = true }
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

        // Dialog chọn bài từ thư viện (trong chế độ edit)
        if (showLibraryForEdit) {
            ExerciseLibraryDialog(
                onDismiss = { showLibraryForEdit = false },
                onSelectExercise = { info ->
                    val newEx = ParsedExercise(
                        name = info.name, sets = info.defaultSets,
                        reps = info.defaultReps, durationSeconds = info.defaultDurationSeconds,
                        restSeconds = info.defaultRestSeconds, emoji = info.emoji,
                        muscleGroupEmoji = info.muscleGroup.emoji, exerciseId = info.id
                    )
                    editableExercises = editableExercises + newEx
                    showLibraryForEdit = false
                }
            )
        }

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
                contentDescription = null,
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

// ─── EXERCISE LIBRARY DIALOG ───

@Composable
private fun ExerciseLibraryDialog(
    onDismiss: () -> Unit,
    onSelectExercise: (ExerciseInfo) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<MuscleGroup?>(null) }

    val exercises = remember(selectedGroup, searchQuery) {
        val currentGroup = selectedGroup
        val all = if (currentGroup != null) {
            ExerciseLibrary.getByMuscleGroup(currentGroup)
        } else {
            ExerciseLibrary.allExercises
        }
        if (searchQuery.isBlank()) all
        else ExerciseLibrary.search(searchQuery)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text("Kho bài tập", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("🔍 Tìm bài tập...", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FitLocketTheme.colors.workout,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        },
        text = {
            Column {
                // Filter by muscle group
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MuscleGroup.values().filter { it != MuscleGroup.WARMUP && it != MuscleGroup.STRETCH }) { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = { selectedGroup = if (selectedGroup == group) null else group },
                            label = { Text("${group.emoji} ${group.displayName}", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (exercises.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("Không tìm thấy bài tập", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(exercises) { ex ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onSelectExercise(ex) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Ảnh bài tập (hoặc emoji fallback)
                                    ExerciseImageDisplay(
                                        imageUrl = ex.imageUrl,
                                        emoji = ex.emoji,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ex.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row {
                                            Text(ex.difficulty.displayName, color = Color(ex.difficulty.colorLong),
                                                fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                            Spacer(Modifier.width(8.dp))
                                            Text(ex.equipment.displayName, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("🔥 ${ex.caloriesPerMinute.toInt()}/ph", color = FitLocketTheme.colors.workout, fontSize = 10.sp)
                                        }
                                        if (ex.description.isNotEmpty()) {
                                            Text(ex.description.take(60) + if (ex.description.length > 60) "..." else "",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2)
                                        }
                                    }
                                    Icon(Icons.Default.Add, "Thêm", tint = FitLocketTheme.colors.workout, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}

// ─── EDIT EXERCISES CONTENT ───

@Composable
private fun EditExercisesContent(
    exercises: List<ParsedExercise>,
    onExercisesChange: (List<ParsedExercise>) -> Unit,
    onShowLibrary: () -> Unit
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
                                onClick = { onExercisesChange(exercises.toMutableList().apply { removeAt(index) }) },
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
                                    this[index] = this[index].copy(name = newName)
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
                                        this[index] = this[index].copy(sets = parsed)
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
                                        this[index] = if (isTimed) {
                                            this[index].copy(durationSeconds = parsed, reps = null)
                                        } else {
                                            this[index].copy(reps = parsed, durationSeconds = null)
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
                                        this[index] = this[index].copy(weightKg = w)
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
                                        val current = this[index]
                                        if (current.durationSeconds != null) {
                                            this[index] = current.copy(reps = 12, durationSeconds = null)
                                        } else {
                                            this[index] = current.copy(durationSeconds = 30, reps = null)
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
                                    this[index] = this[index].copy(restSeconds = parsed)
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
                Text("Thêm tay", color = FitLocketTheme.colors.workout, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onShowLibrary) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = FitLocketTheme.colors.workout)
                Spacer(Modifier.width(6.dp))
                Text("Thêm từ thư viện", color = FitLocketTheme.colors.workout, fontWeight = FontWeight.Bold)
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
                        contentDescription = null,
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
                    RestContent(
                        remainingSeconds = playerData.timerSeconds,
                        nextExerciseName = playerData.nextExerciseName,
                        nextSet = if (playerData.isLastExercise && playerData.currentSet >= (ex?.sets ?: 1)) {
                            "Hoàn thành!"
                        } else {
                            "Hiệp ${playerData.currentSet}/${ex?.sets ?: 0}"
                        },
                        imageRes = randomRestImage,
                        onSkipRest = onSkipRest
                    )
                } else {
                    val totalSec = ex?.durationSeconds ?: 30
                    PlayingContent(
                        exerciseName = ex?.name ?: "...",
                        exerciseEmoji = ex?.emoji ?: "💪",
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
    currentSet: Int,
    totalSets: Int,
    reps: Int?,
    weightKg: Double? = null,
    timerSeconds: Int?,
    totalTimerSeconds: Int = 30,
    isPaused: Boolean,
    onCompleteSet: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Hiệp $currentSet/$totalSets",
            color = FitLocketTheme.colors.workout, fontSize = 14.sp, fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))

        // Exercise image (rounded, small)
        var showExImgFallback by remember { mutableStateOf(false) }
        val exImageUrl = remember(exerciseName) {
            ExerciseLibrary.imageUrlByName(exerciseName)
        }
        if (exImageUrl != null && !showExImgFallback) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(exImageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                modifier = Modifier.size(100.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
                onError = { showExImgFallback = true }
            )
        } else {
            Text(exerciseEmoji, fontSize = 40.sp)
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

        // Weight display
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

// ─── CIRCULAR TIMER ───

@Composable
private fun CircularTimer(
    seconds: Int,
    totalSeconds: Int = 30,
    isPaused: Boolean = false,
    color: Color = FitLocketTheme.colors.workout
) {
    val fraction = if (totalSeconds > 0) seconds.toFloat() / totalSeconds else 0f
    val displayTime = if (seconds < 10) "0$seconds" else "$seconds"

    Box(
        modifier = Modifier.size(180.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color = Color(0xFF333333), radius = size.minDimension / 2,
                center = Offset(size.width / 2, size.height / 2))
        }
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                style = Stroke(width = 10f, cap = StrokeCap.Round),
                topLeft = Offset(4f, 4f),
                size = Size(size.width - 8f, size.height - 8f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isPaused) "||" else displayTime,
                fontSize = if (isPaused) 36.sp else 52.sp,
                fontWeight = if (isPaused) FontWeight.Bold else FontWeight.Black,
                color = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
            )
            if (!isPaused) {
                Text(text = "giây", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 14.sp)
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
    onSkipRest: () -> Unit
) {
    val pulseAlpha = rememberInfiniteTransition(label = "restPulse").animateFloat(
        initialValue = 0.6f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing), repeatMode = RepeatMode.Reverse
        ), label = "restAlpha"
    )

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

        Box(modifier = Modifier.size(130.dp), contentAlignment = Alignment.Center) {
            val fraction = (remainingSeconds.toFloat() / 60f).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                drawArc(color = Color.White.copy(alpha = 0.25f),
                    startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(8f, cap = StrokeCap.Round),
                    topLeft = Offset(3f, 3f), size = Size(size.width - 6f, size.height - 6f))
                drawArc(color = Color.White,
                    startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false,
                    style = Stroke(8f, cap = StrokeCap.Round),
                    topLeft = Offset(3f, 3f), size = Size(size.width - 6f, size.height - 6f))
            }
            Text(
                text = if (remainingSeconds < 10) "0$remainingSeconds" else "$remainingSeconds",
                fontSize = 42.sp, fontWeight = FontWeight.Black, color = Color.White
            )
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
    val infiniteTransition = rememberInfiniteTransition(label = "celebration")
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
            .background(Brush.verticalGradient(listOf(Color(0xFF1A0033), Color(0xFF0D0D0D))))
            .statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        particles.forEachIndexed { index, alpha ->
            val xOffset = 80.dp * (index % 4 - 1.5f)
            val yOffset = 120.dp * (index / 4 - 1f)
            val colors = listOf(FitLocketTheme.colors.workout, Color(0xFF00E676), Color(0xFF0288D1),
                Color(0xFFE91E63), Color(0xFFFFEB3B))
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
            val scale by animateFloatAsState(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.3f, stiffness = 100f),
                label = "popIn"
            )
            val firstRender = remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { firstRender.value = false }
            val currentScale = if (firstRender.value) 0f else scale

            Box(
                modifier = Modifier.size(100.dp)
                    .graphicsLayer(scaleX = currentScale, scaleY = currentScale)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(FitLocketTheme.colors.workout, Color(0xFFE65100)))),
                contentAlignment = Alignment.Center
            ) { Text("🎉", fontSize = 48.sp) }

            Spacer(Modifier.height(24.dp))
            Text("🎉 HOÀN THÀNH! 🎉", color = FitLocketTheme.colors.workout, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatItem("⭐", "Hiệp đã tập", "$completedSets/$totalSets")
                        StatItem("⏱️", "Thời gian", "${durationSeconds / 60}:${String.format("%02d", durationSeconds % 60)}")
                    }
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Color(0xFF333333))
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(
                                listOf(FitLocketTheme.colors.workout.copy(alpha = 0.2f), Color(0xFFE65100).copy(alpha = 0.2f))
                            )).padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, null, tint = FitLocketTheme.colors.workout, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("+$xpEarned XP", color = FitLocketTheme.colors.workout, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Tiếp tục duy trì tập luyện mỗi ngày bạn nhé! 💪",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(52.dp).widthIn(min = 220.dp)
            ) { Text("Trở về", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            Spacer(Modifier.height(32.dp))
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
    onSubmit: (difficulty: String, painLocations: List<String>, increaseSetsExercises: List<String>, otherFeedback: String) -> Unit
) {
    val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
    val dayName = dayNames.getOrElse(dayIndex) { "Hôm nay" }

    var selectedDifficulty by remember { mutableStateOf("") }
    val painOptions = listOf("Khớp gối", "Lưng", "Vai/Cổ", "Cổ tay/Khuỷu tay", "Không đau nhức")
    var selectedPain by remember { mutableStateOf(setOf<String>()) }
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

                    // ─── 3. Tăng hiệp ───
                    if (exercises.isNotEmpty()) {
                        Text(
                            text = "📈 Bài tập muốn tăng thêm hiệp",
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

                    // ─── 4. Ý kiến khác ───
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
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // A gorgeous visual card using a premium gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            FitLocketTheme.colors.workout.copy(alpha = 0.8f),
                            FitLocketTheme.colors.workout
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "🏋️‍♂️🤖💪",
                    fontSize = 64.sp,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = -5f
                    }
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Lịch tập cá nhân hóa AI",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Được tối ưu theo cân nặng, mục tiêu và hạn chế sức khỏe của bạn",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        Text(
            text = "Chào mừng bạn đến với FitLocket Workout!",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Để thiết lập lịch tập luyện 4 tuần phù hợp nhất, vui lòng hoàn thành 4 câu hỏi trắc nghiệm nhanh về thể trạng và sức khỏe của bạn. AI FitBot sẽ phân tích và lập kế hoạch tập luyện tối ưu nhất cho bạn.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = { viewModel.startAssessment() },
            colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(8.dp, RoundedCornerShape(16.dp), spotColor = FitLocketTheme.colors.workout)
                .onGloballyPositioned { coordinates ->
                    onButtonPositioned(coordinates.boundsInRoot())
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "BẮT ĐẦU ĐÁNH GIÁ NGAY",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FitnessAssessmentWizard(
    onDismiss: () -> Unit,
    onSubmit: (goal: String, level: String, conditions: List<String>, equipment: String) -> Unit
) {
    var step by remember { mutableStateOf(1) }

    // State for selections
    var selectedGoal by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf("") }
    val selectedConditions = remember { mutableStateListOf<String>() }
    var selectedEquipment by remember { mutableStateOf("") }

    val goals = listOf(
        "Giảm cân & Đốt mỡ thừa",
        "Tăng cân & Tăng cơ bắp",
        "Tăng thể lực & Sức bền",
        "Duy trì vóc dáng & Sức khỏe chung"
    )

    val levels = listOf(
        "Người mới bắt đầu (Ít khi tập luyện)",
        "Trung bình (Tập 1-2 lần / tuần)",
        "Nâng cao (Tập trên 3 lần / tuần)"
    )

    val conditions = listOf(
        "Bình thường, không chấn thương",
        "Đau khớp gối / Cổ chân",
        "Đau thắt lưng / Cột sống",
        "Vấn đề tim mạch / Huyết áp cao",
        "Đau vai / Cổ tay"
    )

    val equipments = listOf(
        "Tập tại nhà (Không cần dụng cụ)",
        "Tập tại nhà (Tạ đơn + thảm tập)",
        "Phòng Gym (Đầy đủ dụng cụ)"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        title = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Đánh giá thể chất ($step/4)",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Đóng",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Progress Bar
                LinearProgressIndicator(
                    progress = step / 4f,
                    color = FitLocketTheme.colors.workout,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    1 -> {
                        Text(
                            text = "Mục tiêu tập luyện của bạn là gì?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        goals.forEach { item ->
                            val isSelected = selectedGoal == item
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedGoal = item },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) FitLocketTheme.colors.workout.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, FitLocketTheme.colors.workout) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedGoal = item },
                                        colors = RadioButtonDefaults.colors(selectedColor = FitLocketTheme.colors.workout)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) FitLocketTheme.colors.workout else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        Text(
                            text = "Kinh nghiệm / Thể lực tập luyện hiện tại?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        levels.forEach { item ->
                            val isSelected = selectedLevel == item
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedLevel = item },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) FitLocketTheme.colors.workout.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, FitLocketTheme.colors.workout) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedLevel = item },
                                        colors = RadioButtonDefaults.colors(selectedColor = FitLocketTheme.colors.workout)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) FitLocketTheme.colors.workout else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        Text(
                            text = "Tình trạng sức khỏe & hạn chế cần lưu ý?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "AI sẽ tự động loại bỏ các động tác nguy hiểm cho vùng khớp bị đau.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        conditions.forEach { item ->
                            val isSelected = selectedConditions.contains(item)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (item == "Bình thường, không chấn thương") {
                                            selectedConditions.clear()
                                            selectedConditions.add(item)
                                        } else {
                                            selectedConditions.remove("Bình thường, không chấn thương")
                                            if (isSelected) {
                                                selectedConditions.remove(item)
                                            } else {
                                                selectedConditions.add(item)
                                            }
                                        }
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) FitLocketTheme.colors.workout.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, FitLocketTheme.colors.workout) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = {
                                            if (item == "Bình thường, không chấn thương") {
                                                selectedConditions.clear()
                                                selectedConditions.add(item)
                                            } else {
                                                selectedConditions.remove("Bình thường, không chấn thương")
                                                if (isSelected) {
                                                    selectedConditions.remove(item)
                                                } else {
                                                    selectedConditions.add(item)
                                                }
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = FitLocketTheme.colors.workout)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) FitLocketTheme.colors.workout else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    4 -> {
                        Text(
                            text = "Địa điểm và dụng cụ bạn sẽ sử dụng?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        equipments.forEach { item ->
                            val isSelected = selectedEquipment == item
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedEquipment = item },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) FitLocketTheme.colors.workout.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, FitLocketTheme.colors.workout) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedEquipment = item },
                                        colors = RadioButtonDefaults.colors(selectedColor = FitLocketTheme.colors.workout)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) FitLocketTheme.colors.workout else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step < 4) {
                        step++
                    } else {
                        onSubmit(
                            selectedGoal,
                            selectedLevel,
                            selectedConditions.toList(),
                            selectedEquipment
                        )
                    }
                },
                enabled = when (step) {
                    1 -> selectedGoal.isNotEmpty()
                    2 -> selectedLevel.isNotEmpty()
                    3 -> selectedConditions.isNotEmpty()
                    4 -> selectedEquipment.isNotEmpty()
                    else -> false
                },
                colors = ButtonDefaults.buttonColors(containerColor = FitLocketTheme.colors.workout),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (step < 4) "Tiếp theo" else "Hoàn thành & Phân tích",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (step > 1) {
                TextButton(onClick = { step-- }) {
                    Text("Quay lại", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Hủy", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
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
