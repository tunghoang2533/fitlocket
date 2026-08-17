package com.example.fitlocket.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WeightGoal
import com.example.fitlocket.ui.viewmodel.FitViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

// ========================================================================
//  GOALS SCREEN
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(
    viewModel: FitViewModel,
    currentUser: User?,
    onBack: () -> Unit
) {
    val user = currentUser ?: return

    var stepGoal by remember(user) { mutableStateOf(user.dailyStepGoal.toString()) }
    var waterGoal by remember(user) { mutableStateOf(user.dailyWaterGoalMl.toString()) }
    var targetWeight by remember(user) { mutableStateOf(user.lastWeight?.toString() ?: "") }
    var targetWeightDate by remember { mutableStateOf("") }
    var activeWeightGoal by remember { mutableStateOf<WeightGoal?>(null) }
    var isLoadingGoal by remember { mutableStateOf(true) }

    // Load active weight goal
    LaunchedEffect(user.id) {
        viewModel.getActiveWeightGoal(user.id) { goal ->
            activeWeightGoal = goal
            isLoadingGoal = false
            if (goal != null) {
                targetWeight = goal.targetWeight.toString()
                if (goal.targetDate != null) {
                    val date = java.time.Instant.ofEpochMilli(goal.targetDate)
                        .atZone(ZoneId.systemDefault()).toLocalDate()
                    targetWeightDate = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                }
            }
        }
    }

    var savedMessage by remember { mutableStateOf<String?>(null) }
    var isEditing by remember { mutableStateOf(false) }

    // Auto-enter editing mode if no active goal is set yet (only check after load finishes)
    var initialLoadCompleted by remember { mutableStateOf(false) }
    LaunchedEffect(isLoadingGoal, activeWeightGoal) {
        if (!isLoadingGoal && !initialLoadCompleted) {
            initialLoadCompleted = true
            if (activeWeightGoal == null) {
                isEditing = true
            }
        }
    }

    val startWeight = activeWeightGoal?.startWeight ?: user.lastWeight ?: 0.0
    val targetWeightVal = activeWeightGoal?.targetWeight ?: 0.0
    val currentWeight = user.lastWeight ?: startWeight

    val progress = remember(startWeight, targetWeightVal, currentWeight) {
        val total = Math.abs(targetWeightVal - startWeight)
        val achieved = if (targetWeightVal < startWeight) {
            (startWeight - currentWeight).coerceAtLeast(0.0)
        } else {
            (currentWeight - startWeight).coerceAtLeast(0.0)
        }
        if (total > 0.0) (achieved / total).coerceIn(0.0, 1.0).toFloat() else 0f
    }

    val startDateStr = remember(activeWeightGoal) {
        val date = java.util.Date(activeWeightGoal?.startDate ?: System.currentTimeMillis())
        java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.getDefault()).format(date)
    }

    val changeWeight = currentWeight - startWeight
    val changeWeightStr = if (changeWeight > 0) {
        "+${String.format("%.1f", changeWeight)}Kg"
    } else {
        "${String.format("%.1f", changeWeight)}Kg"
    }

    val remainingWeight = targetWeightVal - currentWeight
    val remainingWeightStr = if (remainingWeight > 0) {
        "+${String.format("%.1f", remainingWeight)}Kg"
    } else {
        "${String.format("%.1f", remainingWeight)}Kg"
    }

    val textPrimary = Color(0xFF333333)
    val textSec     = Color(0xFF666666)
    val accentBlue  = Color(0xFF5B8DEF)
    val circleBg    = accentBlue.copy(alpha = 0.12f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F8FA)) // Clean light grey background
    ) {
        // ─── TOP APP BAR ───
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (isEditing && activeWeightGoal != null) {
                    isEditing = false
                } else {
                    onBack()
                }
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.Black
                )
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = if (isEditing) "Sửa mục tiêu" else user.name,
                color = Color.Black,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.weight(1f))

            if (!isEditing) {
                // Refresh icon
                IconButton(onClick = {
                    viewModel.loadStepsData()
                    savedMessage = "Đã cập nhật dữ liệu"
                }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Cập nhật",
                        tint = Color.Black
                    )
                }


            } else {
                Spacer(Modifier.width(96.dp)) // Maintain alignment symmetry
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // ─── THÔNG BÁO ───
            savedMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = Color(0xFF1B5E20).copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = Color(0xFF4CAF50),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                LaunchedEffect(msg) {
                    delay(2500)
                    savedMessage = null
                }
            }

            if (!isEditing) {
                Spacer(Modifier.height(8.dp))

                // ─── 1. CARD: TIẾN TRÌNH MỤC TIÊU ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Tiến trình mục tiêu",
                            color = textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start
                        )

                        Spacer(Modifier.height(16.dp))

                        // Semicircular progress arc
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 14.dp.toPx()
                                val arcSize = size.minDimension - strokeWidth
                                val topLeft = Offset(
                                    (size.width - arcSize) / 2,
                                    (size.height - arcSize) / 2 + 10.dp.toPx()
                                )
                                // Draw base grey arc
                                drawArc(
                                    color = Color(0xFFEEEEEE),
                                    startAngle = 180f,
                                    sweepAngle = 180f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(arcSize, arcSize),
                                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                                )
                                // Draw progress arc
                                drawArc(
                                    color = Color(0xFF5B8DEF),
                                    startAngle = 180f,
                                    sweepAngle = 180f * progress,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(arcSize, arcSize),
                                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                                )
                            }

                            // Center content inside arc
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(top = 28.dp)
                            ) {
                                Text("🎯", fontSize = 24.sp)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${(progress * 100).toInt()}",
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.Black,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = "%",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textSec,
                                        modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                                    )
                                }
                            }
                        }

                        // Left/Right weight labels under progress arc
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${String.format("%.1f", startWeight)}Kg",
                                color = textSec,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${String.format("%.1f", targetWeightVal)}Kg",
                                color = textSec,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ─── 2. CARD: GOAL DETAIL INFO ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        // Cân nặng ban đầu
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("»", color = accentBlue, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "Cân nặng ban đầu",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${String.format("%.1f", startWeight)}Kg",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = Color(0xFFF0F0F0), thickness = 0.5.dp)

                        // Mục tiêu
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("🎯", fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "Mục tiêu",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${String.format("%.1f", targetWeightVal)}Kg",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = Color(0xFFF0F0F0), thickness = 0.5.dp)

                        // Ngày bắt đầu
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("📅", fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "Ngày bắt đầu",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                startDateStr,
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // ── Còn X kg nữa ──
                        if (targetWeightVal > 0 && currentWeight != targetWeightVal) {
                            HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                            val remainingAbs = Math.abs(targetWeightVal - currentWeight)
                            val isGaining = targetWeightVal > currentWeight
                            val remainingText = if (isGaining) {
                                "Còn ${String.format("%.1f", remainingAbs)}Kg nữa"
                            } else {
                                "Còn ${String.format("%.1f", remainingAbs)}Kg nữa"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF9800).copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(if (isGaining) "⬆️" else "⬇️", fontSize = 18.sp)
                                }
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    "Còn lại để đạt mục tiêu",
                                    color = textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    remainingText,
                                    color = Color(0xFFFF9800),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // ── Dự kiến đạt ngày ──
                        if (targetWeightDate.isNotBlank()) {
                            HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4CAF50).copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("🎯", fontSize = 18.sp)
                                }
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    "Dự kiến đạt ngày",
                                    color = textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    targetWeightDate,
                                    color = Color(0xFF4CAF50),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ─── 3. CARD: LATEST STATUS ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        // Trọng lượng mới nhất
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⚖️", fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "Trọng lượng mới nhất",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${String.format("%.1f", currentWeight)}Kg",
                                    color = textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "›",
                                    color = textSec,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = Color(0xFFF0F0F0), thickness = 0.5.dp)

                        // Sự thay đổi theo thời gian
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF9800).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("📈", fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "Sự thay đổi theo thời gian",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                changeWeightStr,
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = Color(0xFFF0F0F0), thickness = 0.5.dp)

                        // Mục tiêu còn lại
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4CAF50).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⬇️", fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "Mục tiêu",
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                remainingWeightStr,
                                color = textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(32.dp))

                // Bottom button "Sửa Mục Tiêu"
                Button(
                    onClick = { isEditing = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF5F7FA), // Light grey
                        contentColor = accentBlue
                    ),
                    shape = RoundedCornerShape(28.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, accentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "Sửa Mục Tiêu",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(40.dp))

            } else {
                // ─── EDIT MODE (ORIGINAL FORM) ───
                Spacer(Modifier.height(12.dp))

                // ─── CARD: MỤC TIÊU BƯỚC CHÂN ───
                GoalCard(
                    icon = "🚶",
                    title = "Mục tiêu bước chân",
                    subtitle = "Hàng ngày",
                    value = stepGoal,
                    suffix = "bước",
                    color = Color(0xFF4CAF50),
                    onValueChange = { if (it.all { c -> c.isDigit() }) stepGoal = it },
                    onSave = {
                        stepGoal.toIntOrNull()?.let { s ->
                            viewModel.setDailyStepGoal(user.id, s)
                            savedMessage = "✅ Đã lưu mục tiêu bước chân"
                        }
                    },
                )

                Spacer(Modifier.height(16.dp))

                // ─── CARD: MỤC TIÊU NƯỚC UỐNG ───
                GoalCard(
                    icon = "💧",
                    title = "Mục tiêu nước uống",
                    subtitle = "Hàng ngày",
                    value = waterGoal,
                    suffix = "ml",
                    color = Color(0xFF2196F3),
                    onValueChange = { if (it.all { c -> c.isDigit() }) waterGoal = it },
                    onSave = {
                        waterGoal.toIntOrNull()?.let { w ->
                            viewModel.setDailyWaterGoal(user.id, w)
                            savedMessage = "✅ Đã lưu mục tiêu nước uống"
                        }
                    }
                )

                Spacer(Modifier.height(16.dp))

                // ─── CARD: MỤC TIÊU CÂN NẶNG ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00BCD4).copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) { Text("⚖️", fontSize = 22.sp) }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Mục tiêu cân nặng",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Cân nặng bạn muốn đạt được",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        // Target weight input
                        OutlinedTextField(
                            value = targetWeight,
                            onValueChange = {
                                if (it.all { c -> c.isDigit() || c == '.' }) targetWeight = it
                            },
                            label = { Text("Cân nặng mục tiêu (kg)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            suffix = { Text("kg") },
                            colors = goalFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(8.dp))

                        // Target date input (optional)
                        OutlinedTextField(
                            value = targetWeightDate,
                            onValueChange = { targetWeightDate = it },
                            label = { Text("Ngày hoàn thành (không bắt buộc)") },
                            placeholder = { Text("dd/MM/yyyy", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            singleLine = true,
                            colors = goalFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = {
                                val target = targetWeight.toDoubleOrNull() ?: return@Button
                                val startW = user.lastWeight ?: target
                                val dateMillis = try {
                                    val parts = targetWeightDate.split("/")
                                    if (parts.size == 3) {
                                        val day = parts[0].toIntOrNull() ?: 0
                                        val month = parts[1].toIntOrNull() ?: 0
                                        val year = parts[2].toIntOrNull() ?: 0
                                        if (day in 1..31 && month in 1..12 && year >= 2020) {
                                            java.time.LocalDate.of(year, month, day)
                                                .atStartOfDay(ZoneId.systemDefault())
                                                .toInstant().toEpochMilli()
                                        } else null
                                    } else null
                                } catch (_: java.time.DateTimeException) { null }

                                viewModel.setWeightGoal(
                                    userId = user.id,
                                    targetWeight = target,
                                    startWeight = startW,
                                    note = "Mục tiêu cá nhân",
                                    targetDate = dateMillis
                                )
                                savedMessage = "✅ Đã lưu mục tiêu cân nặng"
                                isEditing = false
                            },
                            enabled = targetWeight.toDoubleOrNull() != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00BCD4),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("LƯU MỤC TIÊU", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // ─── TIPS ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text("💡", fontSize = 24.sp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Mẹo đặt mục tiêu",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "• Bước chân: 10.000 bước/ngày là mục tiêu phổ biến\n" +
                                        "• Nước uống: Uống 2L/ngày giúp cơ thể khoẻ mạnh\n" +
                                        "• Cân nặng: Giảm 0.5-1kg mỗi tuần là tốt nhất\n" +
                                        "• Hãy đặt mục tiêu thực tế và tăng dần theo thời gian",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

// ========================================================================
//  GOAL CARD
// ========================================================================

@Composable
private fun GoalCard(
    icon: String,
    title: String,
    subtitle: String,
    value: String,
    suffix: String,
    color: Color,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) { Text(icon, fontSize = 22.sp) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Mục tiêu") },
                    suffix = { Text(suffix) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = goalFieldColors(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.width(12.dp))
                FilledIconButton(
                    onClick = onSave,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = color,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Save, "Lưu", modifier = Modifier.size(22.dp))
                }
            }

            // Quick presets
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = when (suffix) {
                    "bước" -> listOf("5000", "8000", "10000", "15000")
                    "ml" -> listOf("1000", "1500", "2000", "3000")
                    else -> emptyList()
                }
                presets.forEach { p ->
                    AssistChip(
                        onClick = { onValueChange(p) },
                        label = { Text(p, fontSize = 11.sp) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = color.copy(alpha = 0.1f),
                            labelColor = color
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun goalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
)
