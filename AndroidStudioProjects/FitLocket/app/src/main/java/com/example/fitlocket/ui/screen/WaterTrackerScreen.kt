package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.ui.theme.FitLocketTheme
import com.example.fitlocket.ui.viewmodel.WaterUiState
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun WaterTrackerContent(
    uiState: WaterUiState,
    onAddWater: (Int) -> Unit,
    onDeleteEntry: (com.example.fitlocket.data.model.WaterEntry) -> Unit,
    onSetGoal: (Int) -> Unit  // (goalMl) — userId được xử lý bởi caller
) {
    val colors = FitLocketTheme.colors
    val isDark = FitLocketTheme.colors.isDark

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 56.dp)
    ) {
        // ─── HEADER ───
        Text(
            text = "💧 Nước uống",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Theo dõi lượng nước mỗi ngày",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(20.dp))

        // ─── PROGRESS CARD ───
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark)
                    Color(0xFF0D2137)
                else
                    Color(0xFFE3F2FD)
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Circular progress
                val progress = uiState.progressPercent
                val animatedProgress by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = tween(1000, easing = FastOutSlowInEasing),
                    label = "waterProgress"
                )

                Box(
                    modifier = Modifier.size(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Background circle
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val canvasSize = size.minDimension
                        drawCircle(
                            color = Color(0xFF0288D1).copy(alpha = 0.15f),
                            radius = canvasSize / 2
                        )
                        // Progress arc
                        val sweepAngle = animatedProgress * 360f
                        drawArc(
                            color = Color(0xFF0288D1),
                            startAngle = -90f,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 14f,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(7f, 7f),
                            size = androidx.compose.ui.geometry.Size(
                                canvasSize - 14f,
                                canvasSize - 14f
                            )
                        )
                    }

                    // Center text
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${uiState.todayTotalMl}",
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0288D1)
                        )
                        Text(
                            text = "/ ${uiState.dailyGoalMl} ml",
                            color = Color(0xFF0288D1).copy(alpha = 0.6f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Goal reached message with celebration animation
                AnimatedVisibility(
                    visible = uiState.isGoalReached,
                    enter = scaleIn(animationSpec = spring(dampingRatio = 0.5f, stiffness = 300f)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    // Bounce scale animation for celebration
                    val infiniteTransition = rememberInfiniteTransition(label = "celeb")
                    val celebScale by infiniteTransition.animateFloat(
                        initialValue = 1.0f, targetValue = 1.05f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(800, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "celebScale"
                    )
                    
                    Surface(
                        color = Color(0xFF00E676).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .graphicsLayer(scaleX = celebScale, scaleY = celebScale),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("💧", fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Xuất sắc!",
                                    color = Color(0xFF00E676),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "Bạn uống đủ nước hôm nay!",
                                    color = Color(0xFF00E676).copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Quick-add buttons
                Text(
                    text = "Thêm nước nhanh",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100, 200, 300, 500).forEach { ml ->
                        Button(
                            onClick = { onAddWater(ml) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0288D1).copy(alpha = 0.8f),
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "${ml}ml",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Custom amount
                var showCustomInput by remember { mutableStateOf(false) }
                var customAmount by remember { mutableStateOf("") }

                if (showCustomInput) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = customAmount,
                            onValueChange = { if (it.all { c -> c.isDigit() }) customAmount = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Nhập ml", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF0288D1),
                                cursorColor = Color(0xFF0288D1),
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                customAmount.toIntOrNull()?.let { onAddWater(it) }
                                customAmount = ""
                                showCustomInput = false
                            },
                            enabled = customAmount.toIntOrNull() != null,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFF0288D1)
                            )
                        ) {
                            Icon(Icons.Default.Add, "Thêm", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showCustomInput = false }) {
                        Text("Huỷ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                } else {
                    TextButton(
                        onClick = { showCustomInput = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nhập số ml khác", color = Color(0xFF0288D1), fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // ─── LỊCH SỬ HÔM NAY ───
        Text(
            text = "Lịch sử uống hôm nay",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))

        if (uiState.todayEntries.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Chưa có lần uống nào hôm nay",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val sdf = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
            uiState.todayEntries.forEach { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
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
                                .background(Color(0xFF0288D1).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.WaterDrop,
                                contentDescription = null,
                                tint = Color(0xFF0288D1),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "${entry.amountMl} ml",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = sdf.format(Date(entry.timestamp)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = { onDeleteEntry(entry) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Xoá",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // ─── ĐIỀU CHỈNH MỤC TIÊU ───
        var showGoalEditor by remember { mutableStateOf(false) }
        var goalText by remember(uiState.dailyGoalMl) { mutableStateOf(uiState.dailyGoalMl.toString()) }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = Color(0xFF0288D1),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mục tiêu hàng ngày",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${uiState.dailyGoalMl} ml",
                        color = Color(0xFF0288D1),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { showGoalEditor = !showGoalEditor },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Text("✏️", fontSize = 12.sp)
                    }
                }

                AnimatedVisibility(visible = showGoalEditor) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = goalText,
                            onValueChange = { if (it.all { c -> c.isDigit() }) goalText = it },
                            label = { Text("Mục tiêu (ml)") },
                            suffix = { Text("ml") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF0288D1),
                                cursorColor = Color(0xFF0288D1),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                goalText.toIntOrNull()?.let { onSetGoal(it) }
                                showGoalEditor = false
                            },
                            enabled = goalText.toIntOrNull() != null,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cập nhật", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(40.dp))
    }
}
