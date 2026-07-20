package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.viewmodel.AiViewModel
import com.example.fitlocket.ui.viewmodel.ChatMessage
import com.example.fitlocket.ui.viewmodel.MessageRole
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.ParsedExercise
import com.example.fitlocket.data.model.ChatSession
import android.widget.Toast
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScreen(
    fitViewModel: FitViewModel = viewModel(),
    aiViewModel: AiViewModel = viewModel()
) {
    val scaleData by fitViewModel.currentScaleData.observeAsState()
    val user by fitViewModel.currentUser.observeAsState()
    val uiState by aiViewModel.state.collectAsState()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showHistorySheet by remember { mutableStateOf(false) }
    var inputRowBounds by remember { mutableStateOf<Rect?>(null) }

    val showAppTour by fitViewModel.showAppTour.observeAsState(false)
    val tourStep by fitViewModel.tourStep.observeAsState(1)

    // Trạng thái dialog áp dụng bài tập
    var showApplyDialog by remember { mutableStateOf(false) }
    var showWeeklyApplyDialog by remember { mutableStateOf(false) }

    // Tự động phân tích khi có dữ liệu cân (nếu chưa có chat nào)
    LaunchedEffect(scaleData, user) {
        val sd = scaleData
        val u = user
        if (sd != null && u != null && uiState.messages.isEmpty() && !uiState.isLoading) {
            aiViewModel.startAnalysis(
                userName = u.name,
                scaleData = sd,
                userAge = u.actualAge,
                userHeight = u.height.toInt(),
                userGoal = u.goal.ifEmpty { "Cải thiện sức khỏe" }
            )
        }
    }

    // Auto-scroll xuống cuối khi có tin nhắn mới hoặc đang streaming
    val lastMsgLen = uiState.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(uiState.messages.size, lastMsgLen) {
        if (uiState.messages.isNotEmpty()) {
            delay(80)
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.let {
                it.index == uiState.messages.size - 1 || it.index == uiState.messages.size - 2
            } ?: true
            if (lastVisible) {
                listState.animateScrollToItem(uiState.messages.size - 1)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
        // ─── HEADER ───
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icon + Title
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0288D1), Color(0xFF00BCD4))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "FitBot AI",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            uiState.isLoading -> "Đang suy nghĩ..."
                            uiState.selectedMemberName.isNotEmpty() -> "Tư vấn cho ${uiState.selectedMemberName}"
                            else -> "Trực tuyến"
                        },
                        color = when {
                            uiState.isLoading -> Color(0xFFFFC107)
                            uiState.selectedMemberName.isNotEmpty() -> Color(0xFF00BCD4)
                            else -> Color(0xFF00E676)
                        },
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                // Nút lịch sử
                if (uiState.sessions.isNotEmpty()) {
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = "Lịch sử",
                            tint = Color(0xFF9E9E9E),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                // Nút xoá chat
                if (uiState.messages.isNotEmpty()) {
                    IconButton(
                        onClick = { aiViewModel.clearChat() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.RestartAlt,
                            contentDescription = "Xoá chat",
                            tint = Color(0xFF9E9E9E),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // ─── MEMBER SELECTOR ───
        if (uiState.members.isNotEmpty()) {
            MemberSelector(
                members = uiState.members,
                selectedId = uiState.selectedMemberId,
                onSelect = { id, name -> aiViewModel.selectMember(id, name) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // ─── NỘI DUNG CHÍNH (với AnimatedContent) ───
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // Key xác định trạng thái hiện tại để AnimatedContent chuyển đổi
            val contentKey = when {
                uiState.isLoadingHistory -> "loading_${uiState.selectedMemberId}"
                !uiState.hasData && uiState.messages.isEmpty() && !uiState.isLoading -> "nodata_${uiState.selectedMemberId}"
                uiState.messages.isNotEmpty() -> "chat_${uiState.selectedMemberId}"
                else -> "empty_${uiState.selectedMemberId}"
            }

            AnimatedContent(
                targetState = contentKey,
                transitionSpec = {
                    if (targetState.startsWith("chat") && !initialState.startsWith("chat")) {
                        // Chat xuất hiện: slide từ dưới lên
                        (slideInVertically { it } + fadeIn()) togetherWith
                            (slideOutVertically { -it / 3 } + fadeOut()) using
                            SizeTransform(clip = false)
                    } else if (targetState.startsWith("nodata") && initialState.startsWith("chat")) {
                        // Chuyển từ chat sang NoData: slide từ trên xuống
                        (slideInVertically { -it / 3 } + fadeIn()) togetherWith
                            (slideOutVertically { it } + fadeOut()) using
                            SizeTransform(clip = false)
                    } else {
                        // Mặc định: cross-fade nhẹ
                        (fadeIn(animationSpec = tween(250)) togetherWith
                            fadeOut(animationSpec = tween(150))) using
                            SizeTransform(clip = false)
                    }
                },
                label = "mainContent"
            ) { key ->
                when {
                    // Đang tải lịch sử
                    key.startsWith("loading") -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    color = Color(0xFF0288D1),
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Đang tải dữ liệu...",
                                    color = Color(0xFF666666),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // Chưa có dữ liệu — hướng dẫn
                    key.startsWith("nodata") -> {
                        NoDataContent(
                            selectedMemberName = uiState.selectedMemberName,
                            hasHistory = uiState.weightHistory.isNotEmpty(),
                            hasMembers = uiState.members.isNotEmpty(),
                            onRefresh = {
                                val sd = scaleData
                                val u = user
                                if (sd != null && u != null) {
                                    aiViewModel.startAnalysis(
                                        userName = u.name,
                                        scaleData = sd,
                                        userAge = u.actualAge,
                                        userHeight = u.height.toInt(),
                                        userGoal = u.goal.ifEmpty { "Cải thiện sức khỏe" }
                                    )
                                }
                            }
                        )
                    }

                    // Có tin nhắn → hiển thị chat
                    key.startsWith("chat") -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = uiState.messages,
                                key = { it.id }
                            ) { message ->
                                MessageBubble(message = message)
                            }

                            // Card đề xuất bài tập từ AI (nếu có)
                            val suggestedExercises = uiState.suggestedWorkoutExercises
                            if (suggestedExercises != null && suggestedExercises.isNotEmpty()) {
                                item {
                                    WorkoutSuggestionCard(
                                        exercises = suggestedExercises,
                                        onApply = { showApplyDialog = true },
                                        onDismiss = { aiViewModel.dismissSuggestedWorkout() }
                                    )
                                }
                            }

                            // Card đề xuất lịch tập tuần từ AI (nếu có)
                            val suggestedWeekly = uiState.suggestedWeeklyWorkouts
                            if (suggestedWeekly != null && suggestedWeekly.isNotEmpty()) {
                                item {
                                    WeeklyWorkoutSuggestionCard(
                                        weeklyMap = suggestedWeekly,
                                        onApply = { showWeeklyApplyDialog = true },
                                        onDismiss = { aiViewModel.dismissSuggestedWorkout() }
                                    )
                                }
                            }

                            if (uiState.isLoading) {
                                item { TypingIndicator() }
                            }

                            item { Spacer(Modifier.height(8.dp)) }
                        }
                    }

                    // Fallback (empty) — không hiện gì
                    else -> {}
                }
            }
        }

        // ─── SUGGESTION CHIPS (animated) ───
        AnimatedVisibility(
            visible = uiState.messages.isNotEmpty() && !uiState.isLoading,
            enter = slideInVertically { it / 2 } + fadeIn(animationSpec = tween(300)),
            exit = slideOutVertically { it / 2 } + fadeOut(animationSpec = tween(200))
        ) {
            SuggestionChips(
                onChipClick = { text -> aiViewModel.sendMessage(text) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }            // ─── INPUT FIELD ───
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .onGloballyPositioned { coordinates ->
                        inputRowBounds = coordinates.boundsInRoot()
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = { aiViewModel.updateInput(it) },
                    placeholder = {
                        Text(
                            text = "Hỏi FitBot về sức khỏe...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    },
                    modifier = Modifier.weight(1f),
                    textStyle = LocalTextStyle.current.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        cursorColor = Color(0xFF0288D1),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (uiState.inputText.isNotBlank() && !uiState.isLoading) {
                                aiViewModel.sendMessage(uiState.inputText)
                                keyboardController?.hide()
                            }
                        }
                    ),
                    singleLine = false
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (uiState.inputText.isNotBlank() && !uiState.isLoading) {
                            aiViewModel.sendMessage(uiState.inputText)
                            keyboardController?.hide()
                        }
                    },
                    enabled = uiState.inputText.isNotBlank() && !uiState.isLoading,
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF0288D1),
                        disabledContainerColor = Color(0xFF333333)
                    )
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Gửi",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    // ─── DIALOG ÁP DỤNG BÀI TẬP ───
    val suggestedExercisesForDialog = uiState.suggestedWorkoutExercises
    if (showApplyDialog && suggestedExercisesForDialog != null) {
        val todayOfWeek = java.time.LocalDate.now().dayOfWeek.value
        val todayIndex = todayOfWeek - 1
        val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
        val todayName = dayNames.getOrElse(todayIndex) { "Hôm nay" }

        WorkoutTodayConfirmationDialog(
            exercises = suggestedExercisesForDialog,
            todayName = todayName,
            onDismiss = { showApplyDialog = false },
            onConfirm = {
                aiViewModel.applySuggestedWorkout(todayIndex, suggestedExercisesForDialog)
                showApplyDialog = false
                Toast.makeText(context, "✅ Đã áp dụng bài tập AI vào $todayName (Hôm nay)", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // ─── DIALOG ÁP DỤNG LỊCH TẬP TUẦN ───
    val suggestedWeeklyForDialog = uiState.suggestedWeeklyWorkouts
    if (showWeeklyApplyDialog && suggestedWeeklyForDialog != null) {
        AlertDialog(
            onDismissRequest = { showWeeklyApplyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "⚠️ Áp dụng lịch tập cả tuần",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            text = {
                Text(
                    text = "Bạn có đồng ý áp dụng lịch tập trọn gói này cho toàn bộ tuần không?\n\nLưu ý: Hành động này sẽ thay thế và ghi đè hoàn toàn lịch tập hiện tại của tất cả các ngày từ Thứ hai đến Chủ nhật.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp
                )
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = { showWeeklyApplyDialog = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hủy bỏ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            aiViewModel.applySuggestedWeeklyWorkout(suggestedWeeklyForDialog)
                            showWeeklyApplyDialog = false
                            Toast.makeText(context, "✅ Đã áp dụng lịch tập mới cho cả tuần!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Text("Chấp nhận", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }

    // ─── LỊCH SỬ TƯ VẤN (BOTTOM SHEET) ───
    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = "📋 Lịch sử tư vấn",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Chọn một phân tích trước để xem lại",
                    color = Color(0xFF9E9E9E),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(16.dp))

                if (uiState.sessions.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Chưa có lịch sử tư vấn",
                            color = Color(0xFF666666),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(380.dp)
                    ) {
                        items(uiState.sessions, key = { it.id }) { session ->
                            SessionCard(
                                session = session,
                                onClick = {
                                    aiViewModel.loadSession(session)
                                    showHistorySheet = false
                                },
                                onDelete = { aiViewModel.deleteSession(session) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ─── GAME-STYLE TOUR OVERLAY FOR STEP 3 ───
    GameTourOverlay(
        visible = showAppTour && tourStep == 3,
        stepData = TourStepData(
            stepNumber = 3,
            totalSteps = 5,
            emoji = "🤖",
            title = "FitBot - Trợ lý AI",
            description = "Trò chuyện trực tiếp với trợ lý AI. Bấm vào câu hỏi gợi ý bên dưới để FitBot tư vấn thực đơn tăng cơ lập tức.",
            actionLabel = "🤖 Hỏi AI ngay",
            action = {
                aiViewModel.sendMessage("Hãy gợi ý thực đơn tăng cơ tốt nhất cho hôm nay")
            },
            spotlightArea = SpotlightArea.BOTTOM
        ),
        onNext = { fitViewModel.nextTourStep() },
        onBack = { fitViewModel.prevTourStep() },
        onSkip = { fitViewModel.skipTour() },
        spotlightRect = inputRowBounds
    )
}
}

// ========================================================================
//  MEMBER SELECTOR
// ========================================================================

@Composable
private fun MemberSelector(
    members: List<com.example.fitlocket.data.model.User>,
    selectedId: Int,
    onSelect: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    // Tự động scroll đến chip được chọn
    LaunchedEffect(selectedId) {
        if (members.isEmpty()) return@LaunchedEffect
        val selectedIndex = members.indexOfFirst { it.id == selectedId }
        if (selectedIndex >= 0) {
            // Scroll đến chip được chọn (mỗi chip ~100dp)
            val targetScroll = (selectedIndex * 100).coerceAtLeast(0)
            scrollState.animateScrollTo(targetScroll, animationSpec = tween(300, easing = FastOutSlowInEasing))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        members.forEach { member ->
            val isSelected = member.id == selectedId

            // Màu sắc animated
            val avatarColor by animateColorAsState(
                targetValue = if (isSelected) Color(0xFF0288D1) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                animationSpec = tween(350, easing = FastOutSlowInEasing),
                label = "avatarColor"
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                animationSpec = tween(350, easing = FastOutSlowInEasing),
                label = "bgColor"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(350, easing = FastOutSlowInEasing),
                label = "textColor"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                animationSpec = tween(350, easing = FastOutSlowInEasing),
                label = "borderColor"
            )
            // Scale: chip được chọn hơi lớn hơn một chút
            val chipScale by animateFloatAsState(
                targetValue = if (isSelected) 1.05f else 1.0f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
                label = "chipScale"
            )

            val initial = member.name.take(1).uppercase()

            Row(
                modifier = Modifier
                    .graphicsLayer(scaleX = chipScale, scaleY = chipScale)
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                    .clickable { onSelect(member.id, member.name) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar nhỏ (animated)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(avatarColor),
                    contentAlignment = Alignment.Center
                ) {
                    // AnimatedVisibility để chuyển giữa icon và chữ
                    AnimatedContent(
                        targetState = isSelected,
                        transitionSpec = {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(100))
                        },
                        label = "avatarContent"
                    ) { selected ->
                        if (selected) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Text(
                                text = initial,
                                color = Color(0xFF666666),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = member.name,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

// ========================================================================
//  MESSAGE BUBBLE
// ========================================================================

@Composable
private fun MessageBubble(message: ChatMessage) {
    when (message.role) {
        MessageRole.AI -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0288D1), Color(0xFF00BCD4))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("F", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = com.example.fitlocket.util.parseMarkdown(message.text),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatTimestamp(message.timestamp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.width(48.dp))
            }
        }

        MessageRole.USER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Spacer(Modifier.width(48.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp),
                    color = Color(0xFF0288D1),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = message.text,
                            color = Color.White,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatTimestamp(message.timestamp),
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text("B", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        MessageRole.SYSTEM -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = message.text,
                        color = Color(0xFF9E9E9E),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// ========================================================================
//  TYPING INDICATOR
// ========================================================================

@Composable
private fun TypingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val dot1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "dot1"
    )
    val dot2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "dot2"
    )
    val dot3Alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "dot3"
    )

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF0288D1), Color(0xFF00BCD4)))),
            contentAlignment = Alignment.Center
        ) { Text("F", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(dot1Alpha, dot2Alpha, dot3Alpha).forEach { alpha ->
                    Box(
                        modifier = Modifier.size(8.dp).alpha(alpha).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

// ========================================================================
//  SUGGESTION CHIPS
// ========================================================================

@Composable
private fun SuggestionChips(
    onChipClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val suggestions = listOf(
        "🥗 Thực đơn chi tiết hôm nay",
        "🏋️ Bài tập cho người mới",
        "📊 Giải thích BMI và mỡ",
        "💧 Chế độ nước uống"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        suggestions.forEach { label ->
            SuggestionChip(
                onClick = { onChipClick(label) },
                label = {
                    Text(label, color = Color(0xFFB3E5FC), fontSize = 12.sp, maxLines = 1)
                },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                border = null,
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

// ========================================================================
//  NO DATA CONTENT
// ========================================================================

@Composable
private fun NoDataContent(
    selectedMemberName: String,
    hasHistory: Boolean,
    hasMembers: Boolean,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0288D1), Color(0xFF00BCD4))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "FitBot AI",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Trợ lý sức khỏe thông minh",
            color = Color(0xFF9E9E9E),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        if (selectedMemberName.isEmpty()) {
            // Chưa chọn thành viên hoặc chưa có thành viên nào
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (hasMembers) {
                        Text(
                            text = "👤 Chọn thành viên ở phía trên",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Sau đó AI sẽ phân tích lịch sử sức khỏe",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "👤 Chưa có thành viên nào!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Thêm thành viên ở tab Hồ sơ trước",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (!hasHistory) {
            // Thành viên chưa có lịch sử cân
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "📊 Chưa có dữ liệu cho $selectedMemberName",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Hãy cân ở tab Sức khỏe trước để AI có dữ liệu phân tích",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (!hasHistory) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onRefresh,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0288D1),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp).widthIn(max = 200.dp)
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kiểm tra lại", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

// ========================================================================
//  SESSION CARD
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionCard(
    session: ChatSession,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember {
        java.text.SimpleDateFormat("HH:mm dd/MM", java.util.Locale.getDefault())
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF1A3A4A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF0288D1),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title.take(60),
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = dateFormat.format(java.util.Date(session.createdAt)),
                    color = Color(0xFF666666),
                    fontSize = 11.sp
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Xoá",
                    tint = Color(0xFF666666),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ========================================================================
//  WORKOUT SUGGESTION CARD
// ========================================================================

@Composable
private fun WorkoutSuggestionCard(
    exercises: List<ParsedExercise>,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val expanded = remember { mutableStateOf<Int?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFFFF6F00), Color(0xFFFFB300))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🏋️", fontSize = 14.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Bài tập AI đề xuất",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${exercises.size} động tác",
                    color = Color(0xFFFFB300),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(10.dp))

            // Danh sách bài tập
            exercises.forEachIndexed { index, ex ->
                val isExpanded = expanded.value == index

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clickable {
                            expanded.value = if (isExpanded) null else index
                        }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(ex.emoji, fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ex.name,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Row {
                                    Text(
                                        text = "${ex.sets} hiệp",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                    if (ex.reps != null) {
                                        Text(
                                            text = " x ${ex.reps} lần",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (ex.durationSeconds != null) {
                                        Text(
                                            text = " x ${ex.durationSeconds}s",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (isExpanded) "▲" else "▼",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }

                        // Chi tiết mở rộng
                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "⏱️ Nghỉ ${ex.restSeconds}s giữa các hiệp",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                if (ex.weightKg != null) {
                                    Text(
                                        text = "🏋️ Tạ: ${ex.weightKg}kg",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                if (ex.notes.isNotEmpty()) {
                                    Text(
                                        text = "📝 ${ex.notes}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Bỏ qua", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF6F00),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Áp dụng vào lịch tập", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ========================================================================
//  WORKOUT DAY PICKER DIALOG
// ========================================================================

@Composable
private fun WorkoutTodayConfirmationDialog(
    exercises: List<ParsedExercise>,
    todayName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "⚠️ Thay đổi lịch tập hôm nay",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Bạn có đồng ý áp dụng bài tập đề xuất này vào lịch tập của Hôm nay ($todayName) không?",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Lưu ý: Hành động này sẽ thay thế hoàn toàn danh sách bài tập hiện tại của Hôm nay.",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Danh sách bài tập mới (${exercises.size} động tác):",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(exercises) { ex ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ex.emoji, fontSize = 18.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    val repsText = if (ex.reps != null) "${ex.reps} lần" else "${ex.durationSeconds}s"
                                    Text(
                                        text = "${ex.sets} hiệp x $repsText",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Hủy bỏ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF6F00)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.5f)
                ) {
                    Text("Chấp nhận", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

@Composable
private fun WeeklyWorkoutSuggestionCard(
    weeklyMap: Map<Int, List<ParsedExercise>>,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF00C853), Color(0xFF64DD17))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("📅", fontSize = 14.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Đề xuất lịch tập trọn tuần",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))

            // Tóm tắt 7 ngày
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0..6) {
                    val dayName = dayNames[i]
                    val exercises = weeklyMap[i] ?: emptyList()
                    val isRest = exercises.isEmpty()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
                            .padding(vertical = 6.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isRest) "Ngày nghỉ phục hồi" else "${exercises.size} bài tập",
                            fontSize = 12.sp,
                            color = if (isRest) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else Color(0xFF00C853),
                            fontWeight = if (isRest) FontWeight.Normal else FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Bỏ qua", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1.5f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00C853),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Áp dụng cả tuần", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ========================================================================
//  UTILITY
// ========================================================================

private fun formatTimestamp(timestamp: Long): String {
    val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
    return sdf.format(java.util.Date(timestamp))
}
