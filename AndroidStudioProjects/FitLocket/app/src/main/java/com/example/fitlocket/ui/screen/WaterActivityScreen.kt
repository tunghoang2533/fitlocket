package com.example.fitlocket.ui.screen

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.WaterUiState
import com.example.fitlocket.ui.viewmodel.WaterViewModel
import com.example.fitlocket.ui.theme.FitLocketTheme
import com.example.fitlocket.util.formatNumber
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// ========================================================================
//  WATER SCREEN — Chỉ uống nước (không có tab vận động)
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterOnlyScreen(
    viewModel: FitViewModel = viewModel(),
    waterViewModel: WaterViewModel = viewModel(),
    currentUserId: Int? = null
) {
    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser = fitUiState.currentUser
    val waterState by waterViewModel.uiState.collectAsState()

    LaunchedEffect(currentUser?.id) {
        currentUser?.id?.let { uid -> waterViewModel.loadTodayData(uid) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        WaterTrackerContent(
            uiState = waterState,
            onAddWater = { amount ->
                currentUser?.id?.let { uid -> waterViewModel.addWater(amount, uid) }
            },
            onDeleteEntry = { entry -> waterViewModel.deleteEntry(entry) },
            onSetGoal = { goal -> waterViewModel.setDailyGoal(goal, currentUserId ?: currentUser?.id ?: 0) }
        )
    }
}

// ========================================================================
//  ACTIVITY SCREEN — Chỉ vận động (không có tab uống nước)
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityOnlyScreen(
    viewModel: FitViewModel = viewModel(),
    waterViewModel: WaterViewModel = viewModel()
) {
    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser = fitUiState.currentUser

    val todaySteps = fitUiState.todaySteps
    val weeklySteps = fitUiState.weeklySteps
    val stepsCalories = fitUiState.stepsCalories
    val stepsDistance = fitUiState.stepsDistance

    LaunchedEffect(currentUser?.id) {
        currentUser?.id?.let { viewModel.loadStepsData() }
    }

    // Auto-refresh mỗi 30s
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.loadStepsData()
            delay(30_000)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ActivityTrackerContent(
            todaySteps = todaySteps,
            weeklySteps = weeklySteps,
            calories = stepsCalories,
            distanceKm = stepsDistance,
            dailyStepGoal = currentUser?.dailyStepGoal ?: 10000,
            onRefresh = { viewModel.loadStepsData() },
            onAddSteps = { steps -> currentUser?.id?.let { uid -> viewModel.setManualSteps(uid, steps) } }
        )
    }
}

// ========================================================================
//  WATER + ACTIVITY SCREEN — Tab Nước & Vận động (giữ lại nếu cần dùng chung)
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterActivityScreen(
    viewModel: FitViewModel = viewModel(),
    waterViewModel: WaterViewModel = viewModel(),
    initialTab: Int = 0
) {
    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser = fitUiState.currentUser
    val waterState by waterViewModel.uiState.collectAsState()

    val todaySteps = fitUiState.todaySteps
    val weeklySteps = fitUiState.weeklySteps
    val stepsCalories = fitUiState.stepsCalories
    val stepsDistance = fitUiState.stepsDistance

    var selectedTabIndex by remember { mutableIntStateOf(initialTab) }

    LaunchedEffect(currentUser?.id) {
        currentUser?.id?.let { uid ->
            waterViewModel.loadTodayData(uid)
            viewModel.loadStepsData()
        }
    }

    LaunchedEffect(selectedTabIndex) {
        if (selectedTabIndex == 1) {
            while (true) {
                viewModel.loadStepsData()
                delay(30_000)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 24.dp, end = 24.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf("💧 Nước", "🚶 Vận động")
                tabs.forEachIndexed { index, label ->
                    val selected = selectedTabIndex == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable { selectedTabIndex = index },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 17.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (index < tabs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                }
            }

            when (selectedTabIndex) {
                0 -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WaterTrackerContent(
                            uiState = waterState,
                            onAddWater = { amount ->
                                currentUser?.id?.let { uid ->
                                    waterViewModel.addWater(amount, uid)
                                }
                            },
                            onDeleteEntry = { entry -> waterViewModel.deleteEntry(entry) },
                            onSetGoal = { goal -> waterViewModel.setDailyGoal(goal, currentUser?.id ?: 0) }
                        )
                    }
                }
                1 -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ActivityTrackerContent(
                            todaySteps = todaySteps,
                            weeklySteps = weeklySteps,
                            calories = stepsCalories,
                            distanceKm = stepsDistance,
                            dailyStepGoal = currentUser?.dailyStepGoal ?: 10000,
                            onRefresh = { viewModel.loadStepsData() },
                            onAddSteps = { steps -> currentUser?.id?.let { uid -> viewModel.setManualSteps(uid, steps) } }
                        )
                    }
                }
            }
        }
    }
}

// ========================================================================
//  ACTIVITY TRACKER — Steps / Calories / Distance
// ========================================================================

@Composable
fun ActivityTrackerContent(
    todaySteps: Long,
    weeklySteps: Map<java.time.LocalDate, Long>,
    calories: Int,
    distanceKm: Double,
    dailyStepGoal: Int = 10000,
    onRefresh: () -> Unit,
    onAddSteps: (Long) -> Unit
) {
    val isDark = FitLocketTheme.colors.isDark

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 56.dp)
    ) {
        Text(
            text = "🚶 Vận động hôm nay",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Dữ liệu từ đồng hồ qua Health Connect",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(20.dp))

        // Steps circle
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) Color(0xFF1A3A4A) else Color(0xFFE3F2FD)
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val goalSteps = dailyStepGoal.coerceAtLeast(1).toFloat()
                val progress = (todaySteps.toFloat() / goalSteps).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }

                Box(
                    modifier = Modifier.size(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val canvasSize = size.minDimension
                        drawCircle(
                            color = Color(0xFF4CAF50).copy(alpha = 0.15f),
                            radius = canvasSize / 2
                        )
                        val sweepAngle = progress * 360f
                        drawArc(
                            color = Color(0xFF4CAF50),
                            startAngle = -90f,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            style = Stroke(width = 14f, cap = StrokeCap.Round),
                            topLeft = Offset(7f, 7f),
                            size = androidx.compose.ui.geometry.Size(canvasSize - 14f, canvasSize - 14f)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatNumber(todaySteps),
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF4CAF50)
                        )
                        Text(
                            text = "/ ${formatNumber(dailyStepGoal.toLong())} bước",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Dynamic goal progress indicator
                val progressPercent = ((todaySteps.toFloat() / dailyStepGoal.coerceAtLeast(1)) * 100).let { if (it.isNaN() || it.isInfinite()) 0 else it.toInt().coerceIn(0, 100) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (progressPercent >= 100) Color(0xFF00E676).copy(alpha = 0.15f)
                                else Color(0xFF4CAF50).copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (progressPercent >= 100) "🎉 Đã đạt mục tiêu!"
                                   else "$progressPercent% mục tiêu",
                            color = if (progressPercent >= 100) Color(0xFF00E676)
                                    else Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                // Mini progress bar
                if (progressPercent < 100) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.15f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (progressPercent >= 60) Color(0xFF4CAF50)
                                    else if (progressPercent >= 30) Color(0xFF8BC34A)
                                    else Color(0xFFFFC107)
                                )
                        )
                    }
                    Text(
                        text = "Còn ${formatNumber((dailyStepGoal - todaySteps).coerceAtLeast(0))} bước nữa",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        textAlign = TextAlign.Center
                    )
                }

                // Custom steps input
                var showCustomStepsInput by remember { mutableStateOf(false) }
                var customStepsAmount by remember { mutableStateOf("") }

                if (showCustomStepsInput) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = customStepsAmount,
                            onValueChange = { if (it.all { c -> c.isDigit() }) customStepsAmount = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Nhập số bước chân", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF4CAF50),
                                cursorColor = Color(0xFF4CAF50),
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                customStepsAmount.toLongOrNull()?.let { onAddSteps(it) }
                                customStepsAmount = ""
                                showCustomStepsInput = false
                            },
                            enabled = customStepsAmount.toLongOrNull() != null,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFF4CAF50)
                            )
                        ) {
                            Icon(Icons.Default.Add, "Cập nhật", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showCustomStepsInput = false }) {
                        Text("Huỷ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                } else {
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        onClick = { showCustomStepsInput = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp), tint = Color(0xFF4CAF50))
                        Spacer(Modifier.width(4.dp))
                        Text("Nhập số bước chân thủ công", color = Color(0xFF4CAF50), fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(36.dp).clip(CircleShape)
                        .background(Color(0xFFFF9800).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                        Text("🔥", fontSize = 18.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("$calories", color = Color(0xFFFF9800), fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("Calo", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(36.dp).clip(CircleShape)
                        .background(Color(0xFF0288D1).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                        Text("📍", fontSize = 18.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("$distanceKm", color = Color(0xFF0288D1), fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("km", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Weekly chart
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📊 7 ngày qua", color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onRefresh, modifier = Modifier.size(28.dp)) {
                        Text("🔄", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))

                if (weeklySteps.isEmpty()) {
                    Text("Chưa có dữ liệu tuần này",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 20.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center)
                } else {
                    val maxSteps = weeklySteps.values.maxOrNull()?.toFloat()?.coerceAtLeast(1f) ?: 1f
                    val dayOrder = weeklySteps.keys.sorted()
                    dayOrder.forEach { date ->
                        val steps = weeklySteps[date] ?: 0L
                        val fraction = (steps.toFloat() / maxSteps).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0.05f, 1f) }
                        val isToday = date == java.time.LocalDate.now()
                        val dayLabel = when (date.dayOfWeek) {
                            java.time.DayOfWeek.MONDAY -> "T2"
                            java.time.DayOfWeek.TUESDAY -> "T3"
                            java.time.DayOfWeek.WEDNESDAY -> "T4"
                            java.time.DayOfWeek.THURSDAY -> "T5"
                            java.time.DayOfWeek.FRIDAY -> "T6"
                            java.time.DayOfWeek.SATURDAY -> "T7"
                            java.time.DayOfWeek.SUNDAY -> "CN"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isToday) "Hôm nay" else dayLabel,
                                color = if (isToday) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.width(52.dp))
                            Box(modifier = Modifier.weight(1f).height(22.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isDark) Color(0xFF2A2A2A) else Color(0xFFE8F5E9))) {
                                Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(fraction)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isToday) Color(0xFF4CAF50) else Color(0xFF81C784)))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(formatNumber(steps),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
                                modifier = Modifier.width(48.dp), textAlign = TextAlign.End, maxLines = 1)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                val totalSteps = weeklySteps.values.sum()
                val avgSteps = if (weeklySteps.isNotEmpty()) totalSteps / weeklySteps.size else 0L
                Text("Tổng: ${formatNumber(totalSteps)} bước · TB: ${formatNumber(avgSteps)} bước/ngày",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) Color(0xFF1A3A4A) else Color(0xFFE3F2FD)
            ),
            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("ℹ️ Thông tin", color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Dữ liệu được đồng bộ từ đồng hồ qua Health Connect.\n" +
                        "• Mục tiêu hiện tại: ${formatNumber(dailyStepGoal.toLong())} bước/ngày\n" +
                        "• Bạn có thể đổi mục tiêu trong Hồ sơ → Mục tiêu cá nhân\n" +
                        "• Calo ước tính: ~40 calo / 1.000 bước\n" +
                        "• Khoảng cách: sải chân trung bình 75cm",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}


