package com.example.fitlocket.ui.screen

import androidx.compose.foundation.background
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
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WeightGoal
import com.example.fitlocket.ui.viewmodel.FitViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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

    // Load active weight goal
    LaunchedEffect(user.id) {
        viewModel.getActiveWeightGoal(user.id) { goal ->
            activeWeightGoal = goal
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ─── TOP APP BAR ───
        TopAppBar(
            title = {
                Text(
                    text = "🎯 Mục tiêu cá nhân",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        "Quay lại",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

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
            }

            Spacer(Modifier.height(4.dp))

            // ─── GIỚI THIỆU ───
            Text(
                text = "Đặt mục tiêu hàng ngày và theo dõi tiến độ của bạn",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(20.dp))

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

                    // Current weight display
                    if (user.lastWeight != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "Hiện tại",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                                Text(
                                    "${String.format("%.1f", user.lastWeight)} kg",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "Mục tiêu",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                                Text(
                                    if (targetWeight.isNotBlank()) "${targetWeight} kg" else "---",
                                    color = Color(0xFF00BCD4),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (user.lastWeight != null && targetWeight.toDoubleOrNull() != null) {
                                val diff = targetWeight.toDouble() - user.lastWeight!!
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "Chênh",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "${if (diff > 0) "+" else ""}${String.format("%.1f", diff)} kg",
                                        color = if (diff < 0) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    // Progress if active goal exists
                    if (activeWeightGoal != null && user.lastWeight != null) {
                        val start = activeWeightGoal!!.startWeight
                        val target = activeWeightGoal!!.targetWeight
                        val current = user.lastWeight!!
                        val totalChange = target - start
                        val currentChange = current - start
                        val progress = if (totalChange != 0.0) {
                            (currentChange / totalChange).coerceIn(0.0, 1.0).toFloat()
                        } else 0f

                        if (totalChange != 0.0) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${String.format("%.1f", start)} kg",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        "${(progress * 100).toInt()}%",
                                        color = Color(0xFF00BCD4),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${String.format("%.1f", target)} kg",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(progress)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF00BCD4), Color(0xFF4CAF50))
                                                )
                                            )
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }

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
                            } catch (_: Exception) { null }

                            viewModel.setWeightGoal(
                                userId = user.id,
                                targetWeight = target,
                                startWeight = startW,
                                note = "Mục tiêu cá nhân",
                                targetDate = dateMillis
                            )
                            savedMessage = "✅ Đã lưu mục tiêu cân nặng"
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
