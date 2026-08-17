package com.example.fitlocket.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.data.model.CalorieEntry
import com.example.fitlocket.data.model.MealPreset
import com.example.fitlocket.ui.viewmodel.CalorieViewModel
import com.example.fitlocket.util.formatNumber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// ========================================================================
//  CALORIE PROFILE SCREEN
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalorieProfileScreen(
    viewModel: CalorieViewModel,
    currentUserId: Int,
    stepsCalories: Int = 0,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    // ─── Load data ───
    LaunchedEffect(currentUserId) {
        if (currentUserId > 0) {
            viewModel.loadData(currentUserId, stepsCalories)
            viewModel.loadWeeklyData(currentUserId)
            viewModel.loadMealPresets(currentUserId)
        }
    }

    // ─── Update burned calories ───
    LaunchedEffect(stepsCalories) {
        viewModel.updateBurnedCalories(stepsCalories)
    }

    // ─── State ───
    var showAddDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<CalorieEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<CalorieEntry?>(null) }
    var deletePresetTarget by remember { mutableStateOf<MealPreset?>(null) }
    var showManagePresets by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }

    // Nút back vật lý: nếu đang xem lịch sử thì đóng lại, không thoát app
    BackHandler(enabled = showHistory) {
        showHistory = false
    }

    // Snackbar state for feedback
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Colors
    val bgColor = Color(0xFFF7F8FA)
    val textPrimary = Color(0xFF333333)
    val textSec = Color(0xFF666666)
    val accentOrange = Color(0xFFFF9800)
    val accentGreen = Color(0xFF4CAF50)
    val accentBlue = Color(0xFF5B8DEF)
    val accentRed = Color(0xFFF44336)
    val cardWhite = Color.White

    val mealIcons = mapOf(
        "BREAKFAST" to "🌅",
        "LUNCH" to "☀️",
        "DINNER" to "🌙",
        "SNACK" to "🍿"
    )
    val mealLabels = mapOf(
        "BREAKFAST" to "Sáng",
        "LUNCH" to "Trưa",
        "DINNER" to "Tối",
        "SNACK" to "Phụ"
    )

    // Tính net calo
    val netCalories = uiState.todayCaloriesIn - uiState.todayCaloriesBurned
    val bmrDisplay = uiState.latestBmr?.let { "${it.toInt()}" } ?: "---"
    val tdeeEstimate = uiState.latestBmr?.let { (it * 1.2).toInt() } ?: 0

    val todayStr = remember {
        val sdf = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))
        sdf.format(Date())
    }

    Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ─── TOP APP BAR ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        "Quay lại",
                        tint = Color.Black
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "🔥 Hồ sơ calo",
                    color = Color.Black,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.weight(1f))

                // Nút lịch sử
                IconButton(onClick = { showHistory = true }) {
                    Icon(
                        Icons.Default.DateRange,
                        "Lịch sử",
                        tint = Color(0xFF5B8DEF)
                    )
                }

                // Nút quản lý món yêu thích
                if (uiState.mealPresets.isNotEmpty()) {
                    IconButton(onClick = { showManagePresets = true }) {
                        Icon(
                            Icons.Default.Star,
                            "Món yêu thích",
                            tint = Color(0xFFFF9800)
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            // ─── SCROLLABLE CONTENT ───
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // ─── 1. DATE + BMR CARD ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardWhite),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = todayStr.replaceFirstChar { it.uppercase() },
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Theo dõi lượng calo hàng ngày",
                                color = textSec,
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentOrange.copy(alpha = 0.1f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("⚡ BMR", color = accentOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("$bmrDisplay", color = accentOrange, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                // ─── 2. MÓN ĂN YÊU THÍCH (Presets) ───
                if (uiState.mealPresets.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardWhite),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "⭐ Món yêu thích",
                                    color = textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Chạy để thêm",
                                    color = textSec.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.mealPresets.forEach { preset ->
                                    PresetChip(
                                        preset = preset,
                                        mealLabels = mealLabels,
                                        onClick = { viewModel.addFromPreset(preset) },
                                        onLongDelete = { deletePresetTarget = preset }
                                    )
                                }
                                // Nút thêm mới
                                Box(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFFF5F5F5))
                                        .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(14.dp))
                                        .clickable { showAddDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("➕", fontSize = 18.sp)
                                        Text("Thêm", color = textSec, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // ─── 3. CALORIE BALANCE CARD ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardWhite),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Cân bằng calo hôm nay",
                            color = textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(16.dp))

                        // ── Big circular progress ──
                        val goal = uiState.dailyGoal.coerceAtLeast(1)
                        val inFraction = (uiState.todayCaloriesIn.toFloat() / goal).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }

                        Box(
                            modifier = Modifier.size(170.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Donut chart (Canvas removed for simplicity — using simple text display)
                            Box(
                                modifier = Modifier.size(150.dp).clip(CircleShape)
                                    .background(Color(0xFFF0F0F0)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    val netEmoji = when {
                                        netCalories < -200 -> "🔥"
                                        netCalories < 0 -> "👍"
                                        netCalories == 0 -> "⚖️"
                                        netCalories < 300 -> "📈"
                                        else -> "⚠️"
                                    }
                                    Text(netEmoji, fontSize = 22.sp)
                                    Text(
                                        text = formatNumber(kotlin.math.abs(netCalories)),
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (netCalories <= 0) accentGreen else accentRed
                                    )
                                    Text(
                                        text = if (netCalories <= 0) "thâm hụt" else "dư thừa",
                                        color = textSec,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // ── Stats row ──
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            CalBalanceStat(icon = "🍽️", label = "Nạp vào",
                                value = formatNumber(uiState.todayCaloriesIn), color = accentOrange)
                            Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFFEEEEEE)).align(Alignment.CenterVertically))
                            CalBalanceStat(icon = "🏃", label = "Đốt cháy",
                                value = formatNumber(uiState.todayCaloriesBurned), color = accentGreen)
                            Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFFEEEEEE)).align(Alignment.CenterVertically))
                            CalBalanceStat(icon = "🎯", label = "Mục tiêu",
                                value = formatNumber(uiState.dailyGoal), color = accentBlue)
                        }

                        // ── Progress bar ──
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFF0F0F0))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(inFraction)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Brush.horizontalGradient(listOf(accentGreen, accentOrange))))
                        }

                        // ── Goal reached badge ──
                        AnimatedVisibility(visible = uiState.isGoalReached) {
                            Row(
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accentGreen.copy(alpha = 0.12f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🎯", fontSize = 16.sp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Đạt mục tiêu!",
                                    color = accentGreen,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Bạn đã hoàn thành mục tiêu ${formatNumber(uiState.dailyGoal)} calo hôm nay!",
                                    color = accentGreen.copy(alpha = 0.7f),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Nút thêm
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = accentOrange),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Thêm calo", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                // ─── 4. TODAY'S ENTRIES ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardWhite),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "📋 Hôm nay",
                                color = textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.todayEntries.isNotEmpty()) {
                                Text(
                                    text = "Tổng: ${formatNumber(uiState.todayCaloriesIn)} calo",
                                    color = accentOrange,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (uiState.todayEntries.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🍽️", fontSize = 36.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Chưa có món ăn nào hôm nay", color = textSec, fontSize = 13.sp)
                                    Text("Nhấn \"Thêm calo\" hoặc chọn món yêu thích!", color = textSec.copy(alpha = 0.7f), fontSize = 12.sp)
                                }
                            }
                        } else {
                            uiState.todayEntries.forEach { entry ->                                    CalorieEntryRow(
                                        entry = entry,
                                        mealIcons = mealIcons,
                                        mealLabels = mealLabels,
                                        onEdit = { editTarget = entry },
                                        onDelete = { deleteTarget = entry },
                                        onSavePreset = {
                                            viewModel.saveMealPreset(
                                                name = entry.description,
                                                calories = entry.amountCalories,
                                                mealType = entry.mealType
                                            )
                                        },
                                        textPrimary = textPrimary,
                                        textSec = textSec,
                                        accentOrange = accentOrange
                                    )
                                if (entry != uiState.todayEntries.last()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp), thickness = 0.5.dp, color = Color(0xFFF0F0F0))
                                }
                            }
                        }
                    }
                }

                // ─── 5. WEEKLY CHART ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardWhite),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("📊 7 ngày qua", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))

                        if (uiState.weeklyData.isEmpty()) {
                            Text("Đang tải dữ liệu...", color = textSec, fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 20.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                        } else {
                            val maxVal = uiState.weeklyData.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                            val sortedDays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                            val dataWithToday = mutableMapOf<String, Int>()
                            uiState.weeklyData.forEach { (label, value) ->
                                if (label in sortedDays || label == "Hôm nay" || label == "Hôm qua") {
                                    dataWithToday[label] = value
                                }
                            }
                            sortedDays.forEach { day ->
                                val value = dataWithToday[day] ?: 0
                                val fraction = (value.toFloat() / maxVal).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0.03f, 1f) }
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(day, color = textSec, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(32.dp))
                                    Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF5F5F5))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(4.dp))
                                            .background(if (value >= uiState.dailyGoal) accentGreen else if (value > 0) accentOrange else Color(0xFFE0E0E0)))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (value >= 1000) "${value / 1000}K" else "$value", color = textSec, fontSize = 11.sp,
                                        modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            val avgCal = if (uiState.weeklyData.isNotEmpty()) uiState.weeklyData.values.sum() / uiState.weeklyData.size else 0
                            Text("TB: ${formatNumber(avgCal)} calo/ngày  ·  Mục tiêu: ${formatNumber(uiState.dailyGoal)} calo",
                                color = textSec, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                // ─── 6. TDEE INFO + GOAL ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = accentBlue.copy(alpha = 0.06f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("💡 Thông tin calo", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = buildString {
                                appendLine("• BMR: Calo tiêu thụ khi nghỉ ngơi hoàn toàn")
                                appendLine("• TDEE (${tdeeEstimate}calo): Tổng calo tiêu thụ mỗi ngày")
                                if (netCalories < -200) append("• Bạn đang thâm hụt calo — giảm cân! 🔥")
                                else if (netCalories > 300) append("• Bạn đang dư thừa calo — tăng cân! ⚠️")
                                else append("• Cân bằng calo tốt — duy trì! 👍")
                            },
                            color = textSec, fontSize = 12.sp, lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showGoalDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            border = androidx.compose.foundation.BorderStroke(1.dp, accentBlue)
                        ) {
                            Text("🎯 Đặt mục tiêu calo", color = accentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }

        // Snackbar overlay for confirmation messages
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .padding(horizontal = 16.dp)
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  ADD CALORIE DIALOG (with presets)
    // ════════════════════════════════════════════════════════════════
    if (showAddDialog) {
        AddCalorieDialog(
            mealPresets = uiState.mealPresets,
            mealLabels = mealLabels,
            onDismiss = { showAddDialog = false },
            onConfirm = { calories, description, mealType ->
                viewModel.addCalorieEntry(calories, description, mealType)
                showAddDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = "✅ Đã thêm \"$description\" (${calories} calo)",
                        duration = SnackbarDuration.Short
                    )
                }
            },
            onSavePreset = { calories, description, mealType, emoji ->
                viewModel.saveMealPreset(description, calories, mealType, emoji)
            }
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  GOAL SETTING DIALOG
    // ════════════════════════════════════════════════════════════════
    if (showGoalDialog) {
        GoalCalorieDialog(
            currentGoal = uiState.dailyGoal,
            onDismiss = { showGoalDialog = false },
            onConfirm = { goal -> viewModel.setDailyGoal(goal); showGoalDialog = false }
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  DELETE ENTRY CONFIRMATION
    // ════════════════════════════════════════════════════════════════
    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Xóa món ăn?") },
            text = { Text("Bạn có chắc muốn xóa \"${entry.description}\" (${entry.amountCalories} calo)?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteEntry(entry)
                    val desc = entry.description
                    deleteTarget = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = "🗑️ Đã xóa \"$desc\"",
                            duration = SnackbarDuration.Short
                        )
                    }
                }) { Text("Xóa", color = accentRed) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Hủy") } }
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  EDIT CALORIE DIALOG
    // ════════════════════════════════════════════════════════════════
    editTarget?.let { entry ->
        EditCalorieDialog(
            entry = entry,
            onDismiss = { editTarget = null },
            onConfirm = { calories, description, mealType ->
                viewModel.updateEntry(entry.copy(amountCalories = calories, description = description, mealType = mealType))
                editTarget = null
            }
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  DELETE PRESET CONFIRMATION
    // ════════════════════════════════════════════════════════════════
    deletePresetTarget?.let { preset ->
        AlertDialog(
            onDismissRequest = { deletePresetTarget = null },
            title = { Text("Xóa món yêu thích?") },
            text = { Text("Bạn có chắc muốn xóa \"${preset.name}\" khỏi danh sách yêu thích?") },
            confirmButton = { TextButton(onClick = { viewModel.deleteMealPreset(preset); deletePresetTarget = null }) { Text("Xóa", color = accentRed) } },
            dismissButton = { TextButton(onClick = { deletePresetTarget = null }) { Text("Hủy") } }
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  MANAGE PRESETS BOTTOM SHEET
    // ════════════════════════════════════════════════════════════════
    if (showManagePresets) {
        ManagePresetsSheet(
            presets = uiState.mealPresets,
            mealLabels = mealLabels,
            onDismiss = { showManagePresets = false },
            onDelete = { viewModel.deleteMealPreset(it) },
            onUse = { viewModel.addFromPreset(it) },
            onEmojiChange = { preset, newEmoji -> viewModel.updatePresetEmoji(preset, newEmoji) }
        )
    }

    // ════════════════════════════════════════════════════════════════
    //  HISTORY OVERLAY
    // ════════════════════════════════════════════════════════════════
    AnimatedVisibility(
        visible = showHistory,
        enter = fadeIn(tween(300, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(200, easing = FastOutSlowInEasing))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CalorieHistoryScreen(
                viewModel = viewModel,
                currentUserId = currentUserId,
                onBack = { showHistory = false }
            )
        }
    }
}

// ─── Calorie Balance Stat ───────────────────────────────────────────────
@Composable
private fun CalBalanceStat(icon: String, label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color(0xFF999999), fontSize = 11.sp)
    }
}

// ─── Preset Chip ───────────────────────────────────────────────────────
@Composable
private fun PresetChip(
    preset: MealPreset,
    mealLabels: Map<String, String>,
    onClick: () -> Unit,
    onLongDelete: () -> Unit
) {
    val mealLabel = mealLabels[preset.mealType] ?: ""
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.width(90.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(preset.emoji, fontSize = 22.sp)
            Text(
                text = preset.name,
                color = Color(0xFF333333),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${preset.calories}",
                    color = Color(0xFFFF9800),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
                Text("K", color = Color(0xFFFF9800), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text(mealLabel, color = Color(0xFF999999), fontSize = 9.sp)
        }
    }
}

// ─── Calorie Entry Row (with save preset + edit) ─────────────────────
@Composable
private fun CalorieEntryRow(
    entry: CalorieEntry,
    mealIcons: Map<String, String>,
    mealLabels: Map<String, String>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSavePreset: () -> Unit,
    textPrimary: Color,
    textSec: Color,
    accentOrange: Color
) {
    var showSaved by remember { mutableStateOf(false) }
    val timeStr = remember(entry.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(entry.timestamp))
    }
    val icon = mealIcons[entry.mealType] ?: "🍽️"
    val label = mealLabels[entry.mealType] ?: ""

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFFFF3E0)), contentAlignment = Alignment.Center) {
            Text(icon, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.description.ifEmpty { "Món ăn" },
                    color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, modifier = Modifier.weight(1f)
                )
                Text("+${entry.amountCalories}", color = Color(0xFFFF9800), fontSize = 16.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(2.dp))
            Text("$timeStr · $label", color = textSec, fontSize = 11.sp)
        }
        val scope = rememberCoroutineScope()
        Spacer(Modifier.width(2.dp))
        // Edit
        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Edit, "Sửa", tint = textSec.copy(alpha = 0.5f), modifier = Modifier.size(15.dp))
        }
        // Save as preset
        IconButton(onClick = {
            onSavePreset()
            showSaved = true
            scope.launch {
                delay(1000)
                showSaved = false
            }
        }, modifier = Modifier.size(28.dp)) {
            Icon(
                if (showSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                "Lưu yêu thích",
                tint = if (showSaved) Color(0xFFFF9800) else textSec.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
        }
        // Delete
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Close, "Xóa", tint = textSec.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  ADD CALORIE DIALOG (with presets + save option)
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun AddCalorieDialog(
    mealPresets: List<MealPreset>,
    mealLabels: Map<String, String>,
    onDismiss: () -> Unit,
    onConfirm: (calories: Int, description: String, mealType: String) -> Unit,
    onSavePreset: (calories: Int, description: String, mealType: String, emoji: String) -> Unit
) {
    var caloriesText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedMealType by remember { mutableStateOf("BREAKFAST") }
    var showSavePresetOption by remember { mutableStateOf(false) }
    var selectedEmoji by remember { mutableStateOf("🍽️") }

    val mealOptions = listOf(
        "BREAKFAST" to "🌅 Sáng",
        "LUNCH" to "☀️ Trưa",
        "DINNER" to "🌙 Tối",
        "SNACK" to "🍿 Phụ"
    )

    val isValid = caloriesText.toIntOrNull() != null && caloriesText.toInt() > 0 && description.isNotBlank()
    val amountCal = caloriesText.toIntOrNull() ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("🍽️ Thêm calo", fontWeight = FontWeight.Bold, fontSize = 20.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                // ── Meal type ──
                Text("Bữa ăn", color = Color(0xFF666666), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    mealOptions.forEach { (type, label) ->
                        val isSelected = selectedMealType == type
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color(0xFFFFF3E0) else Color(0xFFF5F5F5))
                                .border(if (isSelected) 1.5.dp else 0.dp, if (isSelected) Color(0xFFFF9800) else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { selectedMealType = type }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color(0xFFFF9800) else Color(0xFF666666))
                        }
                    }
                }

                // ── Preset suggestions ──
                if (mealPresets.isNotEmpty()) {
                    Text("Chọn từ món yêu thích:", color = Color(0xFF999999), fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        mealPresets.forEach { preset ->
                            Box(
                                Modifier.clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFFFF8E1))
                                    .clickable {
                                        description = preset.name
                                        caloriesText = preset.calories.toString()
                                        selectedMealType = preset.mealType
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("${preset.emoji} ${preset.name} (${preset.calories}K)",
                                    color = Color(0xFF333333), fontSize = 12.sp)
                            }
                        }
                    }
                }

                // ── Description ──
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Mô tả món ăn") },
                    placeholder = { Text("VD: Bánh mì ốp la, Phở bò...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFFF9800), cursorColor = Color(0xFFFF9800)),
                    shape = RoundedCornerShape(12.dp)
                )

                // ── Calories ──
                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 5) caloriesText = it },
                    label = { Text("Số calo (kcal)") },
                    placeholder = { Text("VD: 350") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFFF9800), cursorColor = Color(0xFFFF9800)),
                    shape = RoundedCornerShape(12.dp)
                )

                // ── Quick suggestions ──
                Text("Chọn nhanh:", color = Color(0xFF999999), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("100" to "Nhẹ", "250" to "Vừa", "400" to "Nhiều", "600" to "Lớn").forEach { (cal, label) ->
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF3E0))
                                .clickable { caloriesText = cal }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("${cal}K\n$label", color = Color(0xFFFF9800), fontSize = 10.sp,
                                fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, lineHeight = 13.sp)
                        }
                    }
                }

                // ── Save as preset toggle ──
                if (isValid) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF5F5F5)).clickable { showSavePresetOption = !showSavePresetOption }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (showSavePresetOption) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            null,
                            tint = if (showSavePresetOption) Color(0xFFFF9800) else Color(0xFF999999),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (showSavePresetOption) "✓ Sẽ lưu \"$description\" làm món yêu thích"
                            else "☆ Lưu làm món yêu thích",
                            color = if (showSavePresetOption) Color(0xFFFF9800) else Color(0xFF666666),
                            fontSize = 13.sp
                        )
                    }

                    // ── Emoji picker (only when save-preset is toggled on) ──
                    if (showSavePresetOption) {
                        Spacer(Modifier.height(4.dp))
                        EmojiPickerRow(
                            selectedEmoji = selectedEmoji,
                            onEmojiSelected = { selectedEmoji = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    caloriesText.toIntOrNull()?.let { cal ->
                        onConfirm(cal, description.trim(), selectedMealType)
                        if (showSavePresetOption && description.isNotBlank()) {
                            onSavePreset(cal, description.trim(), selectedMealType, selectedEmoji)
                        }
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF9800),
                    disabledContainerColor = Color(0xFFE0E0E0)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Thêm ${caloriesText.ifEmpty { "0" }} calo", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {}
    )
}

// ═════════════════════════════════════════════════════════════════════════
//  EDIT CALORIE DIALOG
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun EditCalorieDialog(
    entry: CalorieEntry,
    onDismiss: () -> Unit,
    onConfirm: (calories: Int, description: String, mealType: String) -> Unit
) {
    var caloriesText by remember { mutableStateOf(entry.amountCalories.toString()) }
    var description by remember { mutableStateOf(entry.description) }
    var selectedMealType by remember { mutableStateOf(entry.mealType) }

    val mealOptions = listOf(
        "BREAKFAST" to "🌅 Sáng",
        "LUNCH" to "☀️ Trưa",
        "DINNER" to "🌙 Tối",
        "SNACK" to "🍿 Phụ"
    )

    val isValid = caloriesText.toIntOrNull() != null && caloriesText.toInt() > 0 && description.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("✏️ Sửa món ăn", fontWeight = FontWeight.Bold, fontSize = 20.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Bữa ăn", color = Color(0xFF666666), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    mealOptions.forEach { (type, label) ->
                        val isSelected = selectedMealType == type
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color(0xFFFFF3E0) else Color(0xFFF5F5F5))
                                .border(if (isSelected) 1.5.dp else 0.dp, if (isSelected) Color(0xFFFF9800) else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { selectedMealType = type }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color(0xFFFF9800) else Color(0xFF666666))
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Mô tả món ăn") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFFF9800), cursorColor = Color(0xFFFF9800)),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 5) caloriesText = it },
                    label = { Text("Số calo (kcal)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFFF9800), cursorColor = Color(0xFFFF9800)),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    caloriesText.toIntOrNull()?.let { cal ->
                        onConfirm(cal, description.trim(), selectedMealType)
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5B8DEF), disabledContainerColor = Color(0xFFE0E0E0)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Lưu thay đổi", fontWeight = FontWeight.Bold, color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = Color(0xFF666666)) } }
    )
}

// ═════════════════════════════════════════════════════════════════════════
//  GOAL CALORIE DIALOG
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun GoalCalorieDialog(currentGoal: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var goalText by remember { mutableStateOf(currentGoal.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("🎯 Mục tiêu calo", fontWeight = FontWeight.Bold, fontSize = 20.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Đặt mục tiêu calo mỗi ngày", color = Color(0xFF666666), fontSize = 13.sp)
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 5) goalText = it },
                    label = { Text("Calo mỗi ngày (kcal)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF5B8DEF), cursorColor = Color(0xFF5B8DEF)),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1500" to "Giảm", "2000" to "Duy trì", "2500" to "Tăng").forEach { (val_, label) ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (goalText == val_) Color(0xFFE3F2FD) else Color(0xFFF5F5F5))
                                .border(if (goalText == val_) 1.5.dp else 0.dp, if (goalText == val_) Color(0xFF5B8DEF) else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { goalText = val_ }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${val_}K", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = if (goalText == val_) Color(0xFF5B8DEF) else Color(0xFF666666))
                                Text(label, fontSize = 10.sp, color = if (goalText == val_) Color(0xFF5B8DEF) else Color(0xFF999999))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { goalText.toIntOrNull()?.let { onConfirm(it) } },
                enabled = goalText.toIntOrNull() != null && goalText.toInt() > 0,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5B8DEF), disabledContainerColor = Color(0xFFE0E0E0)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Lưu mục tiêu", fontWeight = FontWeight.Bold, color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = Color(0xFF666666)) } }
    )
}

// ═════════════════════════════════════════════════════════════════════════
//  EMOJI PICKER ROW
// ═════════════════════════════════════════════════════════════════════════

private val FoodEmojis = listOf(
    "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍈", "🍒", "🍑",
    "🥭", "🍍", "🥥", "🥝", "🍅", "🥑", "🥦", "🥬", "🥒", "🌽", "🥕", "🧄",
    "🧅", "🥔", "🍠", "🥐", "🍞", "🥖", "🥨", "🧀", "🥚", "🍳", "🥓", "🥩",
    "🍗", "🍖", "🌭", "🍔", "🍟", "🍕", "🥪", "🥙", "🧆", "🌮", "🌯", "🥗",
    "🥘", "🍝", "🍜", "🍲", "🍛", "🍣", "🍤", "🥟", "🍱", "🍚", "🍘", "🍥",
    "🥠", "🥮", "🍢", "🍡", "🍧", "🍨", "🍦", "🥧", "🧁", "🍰", "🎂", "🍮",
    "🍭", "🍬", "🍫", "🍿", "🥜", "☕", "🫖", "🧃", "🥤", "🧋", "🍶", "🍺",
    "🍻", "🥂", "🍷", "🥃", "🍸", "🍹", "🧉", "🍵", "🥛", "🧊", "🥄", "🥢"
)

@Composable
private fun EmojiPickerRow(
    selectedEmoji: String,
    onEmojiSelected: (String) -> Unit
) {
    Column {
        Text("Chọn biểu tượng:", color = Color(0xFF999999), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FoodEmojis.forEach { emoji ->
                val isSelected = emoji == selectedEmoji
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) Color(0xFFFFF3E0)
                            else Color(0xFFF5F5F5)
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color(0xFFFF9800) else Color(0xFFE0E0E0),
                            shape = CircleShape
                        )
                        .clickable { onEmojiSelected(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 18.sp)
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  MANAGE PRESETS BOTTOM SHEET (with emoji change)
// ═════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManagePresetsSheet(
    presets: List<MealPreset>,
    mealLabels: Map<String, String>,
    onDismiss: () -> Unit,
    onDelete: (MealPreset) -> Unit,
    onUse: (MealPreset) -> Unit,
    onEmojiChange: (MealPreset, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFE0E0E0)).align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(16.dp))

            Text("⭐ Món ăn yêu thích", color = Color(0xFF333333), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Chạm để thêm, chạm emoji để đổi", color = Color(0xFF999999), fontSize = 12.sp)

            Spacer(Modifier.height(16.dp))

            presets.forEach { preset ->
                var showEmojiPicker by remember { mutableStateOf(false) }
                val label = mealLabels[preset.mealType] ?: ""
                Card(
                    onClick = { onUse(preset); onDismiss() },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(12.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFF3E0))
                                    .clickable { showEmojiPicker = !showEmojiPicker },
                                contentAlignment = Alignment.Center
                            ) { Text(preset.emoji, fontSize = 18.sp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(preset.name, color = Color(0xFF333333), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(label, color = Color(0xFF999999), fontSize = 11.sp)
                            }
                            Text("${preset.calories}K", color = Color(0xFFFF9800), fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(8.dp))
                            IconButton(onClick = { onDelete(preset) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Delete, "Xoá", tint = Color(0xFFF44336), modifier = Modifier.size(20.dp))
                            }
                        }
                        if (showEmojiPicker) {
                            EmojiPickerRow(
                                selectedEmoji = preset.emoji,
                                onEmojiSelected = { newEmoji ->
                                    onEmojiChange(preset, newEmoji)
                                    showEmojiPicker = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Spacer(Modifier.height(8.dp))
        }
    }
}