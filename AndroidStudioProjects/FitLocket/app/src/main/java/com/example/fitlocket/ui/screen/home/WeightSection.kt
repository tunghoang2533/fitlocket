package com.example.fitlocket.ui.screen.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WeightGoal
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.ui.theme.AvatarColors
import com.example.fitlocket.util.HapticUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
//  WEIGHT CARD — Card cân nặng tóm tắt với BMI bar
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightCard(
    modifier       : Modifier = Modifier,
    scaleData      : ScaleData?,
    lastWeight     : Double?,
    memberName     : String,
    currentUserId  : Int = 0,
    allUsers       : List<User> = emptyList(),
    onClickMeasure : () -> Unit,
    onClickHistory : () -> Unit,
    onSwitchUser   : () -> Unit = {},
    cardBg         : Color,
    textPrimary    : Color,
    textSec        : Color,
    accentBlue     : Color
) {
    val haptic  = LocalHapticFeedback.current
    val context = LocalContext.current

    val displayWeight    = scaleData?.weight?.let { String.format("%.2f", it) }
        ?: lastWeight?.let { String.format("%.2f", it) }
        ?: "0.00"
    val displayWeightVal = scaleData?.weight ?: lastWeight ?: 0.0
    val currentUserObj   = allUsers.find { it.id == currentUserId }

    val bmi = if (scaleData != null && scaleData.bmi > 0) {
        scaleData.bmi
    } else {
        val heightCm = currentUserObj?.height ?: 0.0
        if (heightCm > 0 && displayWeightVal > 0) {
            val heightM = heightCm / 100.0
            displayWeightVal / (heightM * heightM)
        } else {
            0.0
        }
    }

    val bmiCategory = getBmiCategory(bmi)
    val isBmiValid  = bmi > 0

    val bmiFraction = if (isBmiValid) {
        when {
            bmi < 18.5 -> {
                val p = ((bmi - 15.0) / (18.5 - 15.0)).coerceIn(0.0, 1.0)
                0.0f + 0.25f * p.toFloat()
            }
            bmi < 25.0 -> {
                val p = (bmi - 18.5) / (25.0 - 18.5)
                0.25f + 0.25f * p.toFloat()
            }
            bmi < 30.0 -> {
                val p = (bmi - 25.0) / (30.0 - 25.0)
                0.50f + 0.25f * p.toFloat()
            }
            else -> {
                val p = ((bmi - 30.0) / (35.0 - 30.0)).coerceIn(0.0, 1.0)
                0.75f + 0.25f * p.toFloat()
            }
        }
    } else {
        -1f
    }

    val diff = if (scaleData != null && lastWeight != null && lastWeight > 0)
        scaleData.weight - lastWeight else null

    val dateStr = remember {
        SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(Date())
    }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {

            // ── Header ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Avatar button — chuyển user
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentBlue.copy(alpha = 0.12f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwitchUser()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val colorIndex  = (currentUserId - 1).coerceIn(0, AvatarColors.lastIndex)
                    val avatarBg    = AvatarColors[colorIndex]
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(avatarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (currentUserObj?.avatar != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(File(currentUserObj.avatar))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Ảnh đại diện của ${currentUserObj.name}",
                                modifier     = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text       = if (memberName.isNotEmpty()) memberName.first().uppercase() else "?",
                                fontSize   = 13.sp,
                                fontWeight = FontWeight.Bold,
                                // Thay Color.White → onPrimary để hỗ trợ Dark Mode
                                color      = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier          = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwitchUser()
                        }
                    ) {
                        Text(
                            text       = memberName.ifEmpty { "Cân Bluetooth" },
                            color      = textPrimary,
                            fontSize   = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector        = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Chuyển người dùng — nhấn để chọn thành viên khác",
                            tint               = textSec,
                            modifier           = Modifier.size(16.dp)
                        )
                    }
                    Text(dateStr, color = textSec, fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick          = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClickHistory()
                    },
                    shape          = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier       = Modifier.height(30.dp),
                    border         = androidx.compose.foundation.BorderStroke(1.dp, accentBlue)
                ) {
                    Text("Lịch sử", fontSize = 12.sp, color = accentBlue)
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── Số cân lớn ──
            Row(verticalAlignment = Alignment.Bottom) {
                Text("👁️", fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    displayWeight,
                    color         = textPrimary,
                    fontSize      = 54.sp,
                    fontWeight    = FontWeight.Black,
                    letterSpacing = (-1).sp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Kg",
                    color      = textSec,
                    fontSize   = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier   = Modifier.padding(bottom = 10.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            // ── BMI bar + badge ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier          = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier         = Modifier.weight(1f).height(18.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF2196F3)))
                        Spacer(Modifier.width(2.dp))
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF4CAF50)))
                        Spacer(Modifier.width(2.dp))
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFFFF9800)))
                        Spacer(Modifier.width(2.dp))
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFFF44336)))
                    }

                    if (isBmiValid && bmiFraction >= 0f) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val pointerOffset = maxWidth * bmiFraction
                            Box(
                                modifier = Modifier
                                    .offset(x = pointerOffset - 2.dp)
                                    .width(4.dp)
                                    .height(14.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surface,
                                        RoundedCornerShape(2.dp)
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }
                }

                if (isBmiValid) {
                    Spacer(Modifier.width(10.dp))
                    val badgeColor = when {
                        bmi >= 30   -> Color(0xFFF44336)
                        bmi >= 25   -> Color(0xFFFF9800)
                        bmi >= 18.5 -> Color(0xFF4CAF50)
                        else        -> Color(0xFF2196F3)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeColor)
                    ) {
                        Text(
                            bmiCategory,
                            color      = MaterialTheme.colorScheme.onPrimary,
                            fontSize   = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier   = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.2f))
            )
            Spacer(Modifier.height(16.dp))

            // ── Stats ──
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    val diffColor = if ((diff ?: 0.0) > 0) Color(0xFFF44336)
                        else if ((diff ?: 0.0) < 0) Color(0xFF4CAF50)
                        else textSec
                    val diffStr = diff?.let {
                        if (it >= 0) "+${String.format("%.1f", it)}" else String.format("%.1f", it)
                    } ?: "---"
                    Text(diffStr, color = diffColor, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("So với Lần trước", color = textSec, fontSize = 11.sp)
                }
                Box(
                    Modifier.width(0.5.dp).height(44.dp)
                        .background(textSec.copy(alpha = 0.2f))
                        .align(Alignment.CenterVertically)
                )
                Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(
                        lastWeight?.let { String.format("%.2f", it) } ?: "---",
                        color      = textPrimary,
                        fontSize   = 22.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text("Tốt nhất trong vòng 30 ngày", color = textSec, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.2f))
            )
            Spacer(Modifier.height(16.dp))

            // ── Nút đo — Haptic khi nhấn ──
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClickMeasure()
                },
                colors   = ButtonDefaults.buttonColors(containerColor = accentBlue),
                shape    = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(
                    if (scaleData != null) "Cân lại" else "Bắt đầu cân",
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color      = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

// ============================================================================
//  WEIGHT CHART CARD — Mini line chart card
// ============================================================================

@Composable
internal fun WeightChartCard(
    metrics       : List<WeightMetric>,
    onClickHistory: () -> Unit = {},
    cardBg        : Color,
    textPrimary   : Color,
    textSec       : Color,
    accentBlue    : Color,
    modifier      : Modifier = Modifier
) {
    val recent      = metrics.takeLast(7)
    val weightDelta = if (recent.size >= 2) recent.last().weight - recent.first().weight else null
    val sdf         = remember { SimpleDateFormat("MM/dd", Locale.getDefault()) }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth().clickable { onClickHistory() },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("📈", fontSize = 18.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "Biểu đồ",
                    color      = textPrimary,
                    fontSize   = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier   = Modifier.weight(1f)
                )
                Text(
                    "›",
                    color      = accentBlue,
                    fontSize   = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier   = Modifier.clickable { onClickHistory() }
                )
            }

            Spacer(Modifier.height(12.dp))

            // Metric + mini chart
            Row(
                modifier          = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val dStr = weightDelta?.let {
                        if (it >= 0) "+${String.format("%.1f", it)}" else String.format("%.1f", it)
                    } ?: "--"
                    val dClr = if ((weightDelta ?: 0.0) <= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(dStr, color = dClr, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Kg",
                            color    = textSec,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Text("Những thay đổi gần đây", color = textSec, fontSize = 11.sp)
                }

                // Mini line chart
                if (recent.size >= 2) {
                    Column(
                        modifier            = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Box(Modifier.height(64.dp).fillMaxWidth()) {
                            Canvas(Modifier.fillMaxSize()) {
                                val wMin = recent.minOf { it.weight }.toFloat() - 0.3f
                                val wMax = recent.maxOf { it.weight }.toFloat() + 0.3f
                                val pts  = recent.mapIndexed { i, m ->
                                    Offset(
                                        size.width * i.toFloat() / (recent.size - 1).coerceAtLeast(1),
                                        size.height * (wMax - m.weight.toFloat()) / (wMax - wMin)
                                    )
                                }
                                val path = Path().apply {
                                    pts.forEachIndexed { i, p ->
                                        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                    }
                                }
                                drawPath(path, accentBlue, style = Stroke(2.5f, cap = StrokeCap.Round))
                                pts.forEach {
                                    drawCircle(accentBlue, 3.5f, it)
                                    // Thay Color.White → surface color
                                    drawCircle(Color.White, 1.5f, it)
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(sdf.format(Date(recent.first().timestamp)), color = textSec, fontSize = 9.sp)
                            Text(sdf.format(Date(recent.last().timestamp)), color = textSec, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
//  GOAL CARD — Card mục tiêu cân nặng với semicircle progress
// ============================================================================

@Composable
internal fun GoalCard(
    goals        : List<WeightGoal>,
    currentWeight: Double?,
    onSetGoal    : () -> Unit,
    cardBg       : Color,
    textPrimary  : Color,
    textSec      : Color,
    accentBlue   : Color,
    modifier     : Modifier = Modifier
) {
    val activeGoal  = goals.firstOrNull { it.isActive }
    val progress    = if (activeGoal != null && currentWeight != null) {
        val total   = activeGoal.targetWeight - activeGoal.startWeight
        val current = currentWeight - activeGoal.startWeight
        if (total != 0.0) (current / total).coerceIn(0.0, 1.0).toFloat() else 0f
    } else 0f
    val progressPct = (progress * 100).toInt()
    val delta       = if (activeGoal != null && currentWeight != null)
        currentWeight - activeGoal.startWeight else null

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth().clickable { onSetGoal() },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🎯", fontSize = 18.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "Mục tiêu",
                    color      = textPrimary,
                    fontSize   = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier   = Modifier.weight(1f)
                )
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier          = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (activeGoal != null) {
                        val dStr = delta?.let {
                            if (it >= 0) "+${String.format("%.1f", it)}" else String.format("%.1f", it)
                        } ?: "--"
                        val dClr = if ((delta ?: 0.0) <= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(dStr, color = dClr, fontSize = 30.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Kg",
                                color    = textSec,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text("Sự thay đổi theo thời gian", color = textSec, fontSize = 11.sp)
                    } else {
                        Text(
                            "Thiết lập mục tiêu",
                            color      = accentBlue,
                            fontSize   = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Chưa có mục tiêu. Thiết lập ngay!",
                            color    = textSec,
                            fontSize = 12.sp
                        )
                    }
                }

                // Semicircle progress
                Box(Modifier.size(88.dp), contentAlignment = Alignment.BottomCenter) {
                    val animProg by animateFloatAsState(
                        targetValue  = progress,
                        animationSpec = tween(1000, easing = FastOutSlowInEasing),
                        label        = "goal_progress"
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 9f
                        val arcSz  = size.minDimension - stroke
                        val tl     = Offset(stroke / 2, stroke / 2)
                        val sz     = Size(arcSz, arcSz)
                        drawArc(
                            accentBlue.copy(alpha = 0.15f), 180f, 180f, false,
                            style   = Stroke(stroke, cap = StrokeCap.Round),
                            topLeft = tl, size = sz
                        )
                        drawArc(
                            accentBlue, 180f, 180f * animProg, false,
                            style   = Stroke(stroke, cap = StrokeCap.Round),
                            topLeft = tl, size = sz
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(10.dp).clip(CircleShape).background(accentBlue)
                        )
                        Text(
                            "$progressPct%",
                            color      = textPrimary,
                            fontSize   = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
//  UTILITY — Phân loại BMI
// ============================================================================

internal fun getBmiCategory(bmi: Double): String = when {
    bmi >= 30.0 -> "Béo phì"
    bmi >= 25.0 -> "Thừa cân"
    bmi >= 23.0 -> "Tiền béo phì"
    bmi >= 18.5 -> "Bình thường"
    else        -> "Thiếu cân"
}
