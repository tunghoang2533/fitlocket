package com.example.fitlocket.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.data.model.WeightGoal
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.WaterViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// ========================================================================
//  HOME SCREEN
// ========================================================================

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    viewModel: FitViewModel = viewModel(),
    waterViewModel: WaterViewModel = viewModel()
) {
    val currentUser    by viewModel.currentUser.observeAsState()
    val scaleData      by viewModel.currentScaleData.observeAsState()
    val bleStatus      by viewModel.bleStatus.observeAsState()
    val weightMetrics  by viewModel.weightMetrics.observeAsState(emptyList())
    var weightGoals by remember { mutableStateOf<List<WeightGoal>>(emptyList()) }
    LaunchedEffect(currentUser?.id) {
        currentUser?.id?.let { uid ->
            viewModel.getWeightGoals(uid) { goals -> weightGoals = goals }
            waterViewModel.loadTodayData(uid)
            viewModel.loadStepsData()
        }
    }

    val bgColor     = MaterialTheme.colorScheme.background
    val cardBg      = MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)

    val scrollState = rememberScrollState()

    var showGoals       by remember { mutableStateOf(false) }
    var showScale       by remember { mutableStateOf(false) }
    var showActivity    by remember { mutableStateOf(false) }
    var showWaterDetail by remember { mutableStateOf(false) }

    SharedTransitionLayout {
        val sharedScope = this

        Box(modifier = Modifier.fillMaxSize().background(bgColor)) {

            // ── SCROLLABLE CONTENT ──────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 14.dp)
                    .padding(top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cân nặng
                AnimatedVisibility(visible = !showScale) {
                    with(sharedScope) {
                        WeightCard(
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "weight_card"),
                                animatedVisibilityScope = this@AnimatedVisibility
                            ),
                            scaleData      = scaleData,
                            lastWeight     = currentUser?.lastWeight,
                            memberName     = currentUser?.name ?: "",
                            onClickMeasure = { showScale = true },
                            onClickHistory = { showScale = true },
                            cardBg         = cardBg,
                            textPrimary    = textPrimary,
                            textSec        = textSec,
                            accentBlue     = accentBlue
                        )
                    }
                }

                // Nhịn ăn
                FastingCard(cardBg = cardBg, textPrimary = textPrimary, textSec = textSec)

                // Biểu đồ cân nặng
                if (weightMetrics.size >= 2) {
                    WeightChartCard(
                        metrics     = weightMetrics.sortedBy { it.timestamp },
                        cardBg      = cardBg,
                        textPrimary = textPrimary,
                        textSec     = textSec,
                        accentBlue  = accentBlue
                    )
                }

                // Mục tiêu
                GoalCard(
                    goals       = weightGoals,
                    currentWeight = currentUser?.lastWeight,
                    onSetGoal   = { showGoals = true },
                    cardBg      = cardBg,
                    textPrimary = textPrimary,
                    textSec     = textSec,
                    accentBlue  = accentBlue
                )

                // Uống nước
                WaterCard(
                    waterViewModel = waterViewModel,
                    currentUserId   = currentUser?.id,
                    onAddWater  = { ml ->
                        currentUser?.id?.let { uid -> waterViewModel.addWater(ml, uid) }
                    },
                    onOpenDetail = { showWaterDetail = true },
                    cardBg      = cardBg,
                    textPrimary = textPrimary,
                    textSec     = textSec,
                    accentBlue  = accentBlue
                )

                // Hồ sơ calo
                CalorieCard(
                    viewModel   = viewModel,
                    onOpen      = { showActivity = true },
                    cardBg      = cardBg,
                    textPrimary = textPrimary,
                    textSec     = textSec
                )

                Spacer(Modifier.height(4.dp))
            }

            // ── OVERLAYS ────────────────────────────────────────────────

            // Scale overlay
            AnimatedVisibility(
                visible = showScale,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                with(sharedScope) {
                    Box(
                        modifier = Modifier
                            .sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "weight_card"),
                                animatedVisibilityScope = this@AnimatedVisibility
                            )
                            .fillMaxSize()
                    ) {
                        ScaleScreen(viewModel = viewModel)
                        CloseButton(onClick = { showScale = false }, modifier = Modifier.align(Alignment.TopEnd))
                    }
                }
            }

            // Water detail overlay (chỉ uống nước)
            AnimatedVisibility(
                visible = showWaterDetail,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    WaterOnlyScreen(viewModel = viewModel, waterViewModel = waterViewModel)
                    CloseButton(onClick = { showWaterDetail = false }, modifier = Modifier.align(Alignment.TopEnd))
                }
            }

            // Activity overlay (chỉ vận động)
            AnimatedVisibility(
                visible = showActivity,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ActivityOnlyScreen(viewModel = viewModel, waterViewModel = waterViewModel)
                    CloseButton(onClick = { showActivity = false }, modifier = Modifier.align(Alignment.TopEnd))
                }
            }

            // Goals overlay
            AnimatedVisibility(
                visible = showGoals,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                GoalsScreen(viewModel = viewModel, currentUser = currentUser, onBack = { showGoals = false })
            }
        }
    }
}

// ── Nút đóng overlay dùng chung ─────────────────────────────────────────
@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledIconButton(
        onClick  = onClick,
        modifier = modifier.padding(16.dp).statusBarsPadding().size(40.dp),
        shape    = CircleShape,
        colors   = IconButtonDefaults.filledIconButtonColors(
            containerColor = Color(0xFF333333).copy(alpha = 0.8f),
            contentColor   = Color.White
        )
    ) {
        Icon(Icons.Default.Close, contentDescription = "Đóng", modifier = Modifier.size(18.dp))
    }
}

// ========================================================================
//  THẺ CÂN NẶNG
// ========================================================================

@Composable
private fun WeightCard(
    modifier    : Modifier = Modifier,
    scaleData   : com.example.fitlocket.ble.ScaleData?,
    lastWeight  : Double?,
    memberName  : String,
    onClickMeasure: () -> Unit,
    onClickHistory: () -> Unit,
    cardBg      : Color,
    textPrimary : Color,
    textSec     : Color,
    accentBlue  : Color
) {
    val displayWeight = scaleData?.weight?.let { String.format("%.2f", it) }
        ?: lastWeight?.let { String.format("%.2f", it) }
        ?: "0.00"
    val bmi         = scaleData?.bmi ?: 0.0
    val bmiCategory = getBmiCategory(bmi)
    val isBmiValid  = bmi > 0
    val diff        = if (scaleData != null && (lastWeight ?: 0.0) > 0)
                          scaleData.weight - lastWeight!! else null

    val dateStr = remember { SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(Date()) }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {

            // ── Header ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(memberName.ifEmpty { "Cân Bluetooth" }, color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(dateStr, color = textSec, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick          = onClickHistory,
                    shape            = RoundedCornerShape(20.dp),
                    contentPadding   = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier         = Modifier.height(30.dp),
                    border           = androidx.compose.foundation.BorderStroke(1.dp, accentBlue)
                ) { Text("Lịch sử", fontSize = 12.sp, color = accentBlue) }
            }

            Spacer(Modifier.height(16.dp))

            // ── Số cân lớn ──
            Row(verticalAlignment = Alignment.Bottom) {
                Text("👁️", fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
                Spacer(Modifier.width(8.dp))
                Text(displayWeight, color = textPrimary, fontSize = 54.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Spacer(Modifier.width(6.dp))
                Text("Kg", color = textSec, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
            }

            Spacer(Modifier.height(10.dp))

            // ── BMI bar + badge ──
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF2196F3)))
                    Spacer(Modifier.width(2.dp))
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF4CAF50)))
                    Spacer(Modifier.width(2.dp))
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFFFF9800)))
                    Spacer(Modifier.width(2.dp))
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFFF44336)))
                }
                if (isBmiValid) {
                    Spacer(Modifier.width(10.dp))
                    val badgeColor = when {
                        bmi >= 30   -> Color(0xFFF44336)
                        bmi >= 25   -> Color(0xFFFF9800)
                        bmi >= 18.5 -> Color(0xFF4CAF50)
                        else        -> Color(0xFF2196F3)
                    }
                    Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(badgeColor)) {
                        Text(
                            bmiCategory, color = Color.White, fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.2f)))
            Spacer(Modifier.height(16.dp))

            // ── Stats ──
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    val diffColor = if ((diff ?: 0.0) > 0) Color(0xFFF44336) else if ((diff ?: 0.0) < 0) Color(0xFF4CAF50) else textSec
                    val diffStr   = diff?.let { if (it >= 0) "+${String.format("%.1f", it)}" else String.format("%.1f", it) } ?: "---"
                    Text(diffStr, color = diffColor, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("So với Lần trước", color = textSec, fontSize = 11.sp)
                }
                Box(Modifier.width(0.5.dp).height(44.dp).background(textSec.copy(alpha = 0.2f)).align(Alignment.CenterVertically))
                Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(lastWeight?.let { String.format("%.2f", it) } ?: "---", color = textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("Tốt nhất trong vòng 30 ngày", color = textSec, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.2f)))
            Spacer(Modifier.height(16.dp))

            // ── Nút đo ──
            Button(
                onClick = onClickMeasure,
                colors  = ButtonDefaults.buttonColors(containerColor = accentBlue),
                shape   = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (scaleData != null) "Cân lại" else "Bắt đầu cân", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

// ========================================================================
//  THẺ NHỊN ĂN
// ========================================================================

private data class FastingState(
    val isFasting      : Boolean,
    val elapsedSeconds : Long,
    val totalSeconds   : Long,
    val progressPercent: Float,
    val timeDisplay    : String,
    val periodLabel    : String,
    val icon           : String
)

@Composable
private fun FastingCard(cardBg: Color, textPrimary: Color, textSec: Color) {
    var state by remember { mutableStateOf(computeFastingState()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); state = computeFastingState() } }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(min = 88.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nhịn ăn", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("›", color = textSec, fontSize = 22.sp)
                }
                Spacer(Modifier.height(6.dp))
                if (state.isFasting) {
                    Text(state.periodLabel, color = Color(0xFFFF9800), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${state.timeDisplay} còn lại", color = textSec, fontSize = 12.sp)
                } else {
                    Text("Chào mừng", color = textSec, fontSize = 13.sp)
                    Text("Hãy bắt đầu kế hoạch nhịn\năn của bạn!", color = textSec, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text      = if (state.isFasting) "🥕\n⏰" else "⏰\n🍒",
                fontSize  = 34.sp,
                textAlign = TextAlign.Center,
                lineHeight = 40.sp
            )
        }
    }
}

private fun computeFastingState(): FastingState {
    val cal  = Calendar.getInstance()
    val now  = cal.timeInMillis
    val hour = cal.get(Calendar.HOUR_OF_DAY)

    fun calAt(h: Int, d: Int = 0) = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0);      set(Calendar.MILLISECOND, 0)
        if (d != 0) add(Calendar.DAY_OF_YEAR, d)
    }

    val today10 = calAt(10); val today18 = calAt(18)
    val isFasting: Boolean; val elapsedSec: Long; val totalSec: Long
    val icon: String; val label: String

    when {
        hour in 10..17 -> { isFasting = false; icon = "🍽️"; label = "Khung ăn";   elapsedSec = (now - today10.timeInMillis) / 1000; totalSec = 8 * 3600L }
        hour < 10      -> { isFasting = true;  icon = "🥕";  label = "Khung nhịn"; elapsedSec = (now - calAt(18, -1).timeInMillis) / 1000; totalSec = 16 * 3600L }
        else           -> { isFasting = true;  icon = "🥕";  label = "Khung nhịn"; elapsedSec = (now - today18.timeInMillis) / 1000; totalSec = 16 * 3600L }
    }

    val remaining = (totalSec - elapsedSec).coerceAtLeast(0)
    val progress  = (elapsedSec.toFloat() / totalSec).coerceIn(0f, 1f)
    val h = remaining / 3600; val m = (remaining % 3600) / 60; val s = remaining % 60

    return FastingState(isFasting, elapsedSec, totalSec, progress, String.format("%02d:%02d:%02d", h, m, s), label, icon)
}

// ========================================================================
//  BIỂU ĐỒ CÂN NẶNG
// ========================================================================

@Composable
private fun WeightChartCard(
    metrics    : List<WeightMetric>,
    cardBg     : Color,
    textPrimary: Color,
    textSec    : Color,
    accentBlue : Color
) {
    val recent      = metrics.takeLast(7)
    val weightDelta = if (recent.size >= 2) recent.last().weight - recent.first().weight else null
    val sdf         = remember { SimpleDateFormat("MM/dd", Locale.getDefault()) }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(accentBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) { Text("📈", fontSize = 18.sp) }
                Spacer(Modifier.width(8.dp))
                Text("Cân nặng/Biểu đồ", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(12.dp))

            // Metric + chart row
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    val dStr  = weightDelta?.let { if (it >= 0) "+${String.format("%.1f", it)}" else String.format("%.1f", it) } ?: "--"
                    val dClr  = if ((weightDelta ?: 0.0) <= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(dStr, color = dClr, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.width(4.dp))
                        Text("Kg", color = textSec, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Text("Những thay đổi gần đây", color = textSec, fontSize = 11.sp)
                }

                // Mini line chart
                if (recent.size >= 2) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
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
                                val path = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
                                drawPath(path, accentBlue, style = Stroke(2.5f, cap = StrokeCap.Round))
                                pts.forEach { drawCircle(accentBlue, 3.5f, it); drawCircle(Color.White, 1.5f, it) }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(sdf.format(Date(recent.first().timestamp)), color = textSec, fontSize = 9.sp)
                            Text(sdf.format(Date(recent.last().timestamp)),  color = textSec, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

// ========================================================================
//  MỤC TIÊU
// ========================================================================

@Composable
private fun GoalCard(
    goals        : List<WeightGoal>,
    currentWeight: Double?,
    onSetGoal    : () -> Unit,
    cardBg       : Color,
    textPrimary  : Color,
    textSec      : Color,
    accentBlue   : Color
) {
    val activeGoal = goals.firstOrNull { it.isActive }
    val progress   = if (activeGoal != null && currentWeight != null) {
        val total   = activeGoal.targetWeight - activeGoal.startWeight
        val current = currentWeight - activeGoal.startWeight
        if (total != 0.0) (current / total).coerceIn(0.0, 1.0).toFloat() else 0f
    } else 0f
    val progressPct = (progress * 100).toInt()
    val delta       = if (activeGoal != null && currentWeight != null) currentWeight - activeGoal.startWeight else null

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth().clickable { onSetGoal() },
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(accentBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) { Text("🎯", fontSize = 18.sp) }
                Spacer(Modifier.width(8.dp))
                Text("Mục tiêu", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(12.dp))

            // Content: metric left, semicircle right
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (activeGoal != null) {
                        val dStr  = delta?.let { if (it >= 0) "+${String.format("%.1f", it)}" else String.format("%.1f", it) } ?: "--"
                        val dClr  = if ((delta ?: 0.0) <= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(dStr, color = dClr, fontSize = 30.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(4.dp))
                            Text("Kg", color = textSec, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Text("Sự thay đổi theo thời gian", color = textSec, fontSize = 11.sp)
                    } else {
                        Text("Thiết lập mục tiêu", color = accentBlue, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Chưa có mục tiêu. Thiết lập ngay!", color = textSec, fontSize = 12.sp)
                    }
                }

                // Semicircle progress
                Box(Modifier.size(88.dp), contentAlignment = Alignment.BottomCenter) {
                    val animProg by animateFloatAsState(targetValue = progress, animationSpec = tween(1000, easing = FastOutSlowInEasing), label = "goal")
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke  = 9f
                        val arcSz   = size.minDimension - stroke
                        val tl      = Offset(stroke / 2, stroke / 2)
                        val sz      = Size(arcSz, arcSz)
                        drawArc(accentBlue.copy(alpha = 0.15f), 180f, 180f, false, style = Stroke(stroke, cap = StrokeCap.Round), topLeft = tl, size = sz)
                        drawArc(accentBlue, 180f, 180f * animProg, false, style = Stroke(stroke, cap = StrokeCap.Round), topLeft = tl, size = sz)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(accentBlue))
                        Text("$progressPct%", color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ========================================================================
//  UỐNG NƯỚC
// ========================================================================

@Composable
private fun WaterCard(
    waterViewModel: WaterViewModel,
    currentUserId  : Int?,
    onAddWater  : (Int) -> Unit,
    onOpenDetail: () -> Unit,
    cardBg      : Color,
    textPrimary : Color,
    textSec     : Color,
    accentBlue  : Color
) {
    val waterState by waterViewModel.uiState.collectAsState()
    val remaining    = (waterState.dailyGoalMl - waterState.todayTotalMl).coerceAtLeast(0)
    val progressPct  = (waterState.progressPercent * 100).toInt()

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Water drop background
            Text(
                text     = "💧",
                fontSize = 80.sp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .graphicsLayer(alpha = 0.18f)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .padding(16.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Uống nước", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("›", color = textSec, fontSize = 22.sp, modifier = Modifier.clickable { onOpenDetail() })
                }

                Spacer(Modifier.height(4.dp))

                // Số lớn
                Text(
                    text         = "${waterState.todayTotalMl}ml",
                    color        = textPrimary,
                    fontSize     = 38.sp,
                    fontWeight   = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )

                Text("$progressPct% · Còn lại ${remaining}ml", color = textSec, fontSize = 12.sp)

                Spacer(Modifier.height(14.dp))

                // Quick add buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    // + circle
                    Box(
                        modifier         = Modifier.size(44.dp).clip(CircleShape).background(accentBlue).clickable { onAddWater(250) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }

                    // 250ml
                    WaterQuickBtn(emoji = "☕", ml = 250, onClick = { onAddWater(250) }, accentBlue = accentBlue, textSec = textSec)

                    // 450ml
                    WaterQuickBtn(emoji = "🥤", ml = 450, onClick = { onAddWater(450) }, accentBlue = accentBlue, textSec = textSec)
                }
            }
        }
    }
}

@Composable
private fun WaterQuickBtn(emoji: String, ml: Int, onClick: () -> Unit, accentBlue: Color, textSec: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier            = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier         = Modifier.size(44.dp).clip(CircleShape).background(accentBlue.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 20.sp) }
        Text("$ml", color = textSec, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

// ========================================================================
//  HỒ SƠ CALO
// ========================================================================

@Composable
private fun CalorieCard(
    viewModel  : FitViewModel,
    onOpen     : () -> Unit,
    cardBg     : Color,
    textPrimary: Color,
    textSec    : Color
) {
    val stepsCalories by viewModel.stepsCalories.observeAsState(0)
    val dailyGoal = 2200
    val remaining = (dailyGoal - stepsCalories).coerceAtLeast(0)

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth().clickable { onOpen() },
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hồ sơ calo", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(4.dp))

            // Số lớn
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text         = "$remaining",
                    color        = textPrimary,
                    fontSize     = 38.sp,
                    fontWeight   = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                Text("Cal", color = textSec, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 5.dp, start = 3.dp))
            }
            Text("Còn lại/Mục tiêu ${dailyGoal}Cal", color = textSec, fontSize = 12.sp)

            Spacer(Modifier.height(14.dp))

            // Food icons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("🍞", "🍽️", "🍱", "🥚").forEach { emoji ->
                    Box(
                        modifier         = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF4CAF50).copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) { Text(emoji, fontSize = 22.sp) }
                }
            }
        }
    }
}

// ========================================================================
//  UTILITY
// ========================================================================

private fun getBmiCategory(bmi: Double): String = when {
    bmi >= 30.0 -> "Béo phì"
    bmi >= 25.0 -> "Thừa cân"
    bmi >= 23.0 -> "Tiền béo phì"
    bmi >= 18.5 -> "Bình thường"
    else        -> "Thiếu cân"
}


