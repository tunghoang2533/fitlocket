package com.example.fitlocket.ui.screen.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.data.model.FastingSession
import com.example.fitlocket.notifications.FastingReceiver
import com.example.fitlocket.ui.viewmodel.FastingViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ============================================================================
//  FASTING DATA MODELS
// ============================================================================

internal data class FastingConfig(
    val modeIndex      : Int     = 0,
    val isFasting      : Boolean = false,
    val startTimeMillis: Long    = 0L,
    val isManualMode   : Boolean = false
)

internal data class FastingViewState(
    val isFasting          : Boolean,
    val elapsedSeconds     : Long,
    val totalSeconds       : Long,
    val progressPercent    : Float,
    val timeDisplay        : String,
    val periodLabel        : String,
    val icon               : String,
    val modeLabel          : String,
    val motivationalMessage: String = ""
)

internal val FastingModes = listOf(
    "16:8" to 16,
    "18:6" to 18,
    "20:4" to 20
)

// ============================================================================
//  FASTING CARD — Compact summary card
// ============================================================================

@Composable
internal fun FastingCard(cardBg: Color, textPrimary: Color, textSec: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs   = remember { context.getSharedPreferences("fasting_prefs", Context.MODE_PRIVATE) }
    val fastingViewModel: FastingViewModel = viewModel()

    var config    by remember { mutableStateOf(loadFastingConfig(prefs)) }
    var showSheet by remember { mutableStateOf(false) }

    // Tick counter để recompose mỗi giây khi đang nhịn
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(config.isFasting, config.startTimeMillis, config.modeIndex) {
        while (config.isFasting) {
            tick += 1
            delay(1000)
        }
    }

    val viewState = remember(config, tick) { computeFastingViewState(config) }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth().clickable { showSheet = true },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Row(
                modifier          = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Nhịn ăn",
                    color      = textPrimary,
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier   = Modifier.weight(1f)
                )
                Text(viewState.modeLabel, color = textSec, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                Text("›", color = textSec, fontSize = 22.sp)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier          = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (viewState.isFasting) {
                        Text(viewState.periodLabel, color = Color(0xFFFF9800), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${viewState.timeDisplay} còn lại", color = textSec, fontSize = 12.sp)
                        if (viewState.motivationalMessage.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                viewState.motivationalMessage,
                                color      = Color(0xFF4CAF50),
                                fontSize   = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines   = 1
                            )
                        }
                    } else {
                        Text("Chào mừng", color = textSec, fontSize = 13.sp)
                        Text("Hãy bắt đầu kế hoạch nhịn\năn của bạn!", color = textSec, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (viewState.isFasting) "🥕\n⏰" else "⏰\n🍒",
                    fontSize   = 34.sp,
                    textAlign  = TextAlign.Center,
                    lineHeight = 40.sp
                )
            }
        }
    }

    // Bottom Sheet
    if (showSheet) {
        FastingBottomSheet(
            config         = config,
            viewState      = viewState,
            context        = context,
            fastingViewModel = fastingViewModel,
            onConfigChange = { newConfig ->
                config = newConfig
                saveFastingConfig(prefs, newConfig)
            },
            onDismiss = { showSheet = false }
        )
    }
}

// ============================================================================
//  FASTING BOTTOM SHEET
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FastingBottomSheet(
    config        : FastingConfig,
    viewState     : FastingViewState,
    context       : Context,
    fastingViewModel: FastingViewModel,
    onConfigChange: (FastingConfig) -> Unit,
    onDismiss     : () -> Unit
) {
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)
    val scope       = rememberCoroutineScope()
    val haptic      = androidx.compose.ui.platform.LocalHapticFeedback.current

    val sessions by fastingViewModel.sessions.collectAsStateWithLifecycle()
    var selectedPeriod by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedPeriod) {
        val now      = System.currentTimeMillis()
        val cal      = Calendar.getInstance()
        val startTime = if (selectedPeriod == 0) cal.timeInMillis - 7 * 24 * 60 * 60 * 1000L
                        else cal.timeInMillis - 30L * 24 * 60 * 60 * 1000
        fastingViewModel.loadSessionsInRange(startTime, now)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState,
        containerColor   = MaterialTheme.colorScheme.surface,
        shape            = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier            = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Handle bar
            Box(
                Modifier.width(40.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(textSec.copy(alpha = 0.3f))
            )
            Spacer(Modifier.height(20.dp))

            Text("🥕 Nhịn ăn gián đoạn", color = textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Intermittent Fasting", color = textSec, fontSize = 13.sp)

            Spacer(Modifier.height(24.dp))

            // Timer hoặc khuyến khích
            if (viewState.isFasting) {
                Text(
                    viewState.timeDisplay,
                    color         = Color(0xFFFF9800),
                    fontSize      = 50.sp,
                    fontWeight    = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text("còn lại trong khung nhịn", color = textSec, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))

                // Progress bar
                Box(
                    Modifier.fillMaxWidth().height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(viewState.progressPercent)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFFF9800))
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Đã nhịn ${viewState.elapsedSeconds / 3600}h", color = textSec, fontSize = 11.sp)
                    Text("Mục tiêu ${viewState.totalSeconds / 3600}h", color = textSec, fontSize = 11.sp)
                }
                Spacer(Modifier.height(8.dp))
            } else {
                Text("🍽️", fontSize = 52.sp)
                Spacer(Modifier.height(8.dp))
                Text("Bạn đang trong khung ăn", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Hãy ăn uống lành mạnh và đủ chất!", color = textSec, fontSize = 13.sp)
                Spacer(Modifier.height(24.dp))
            }

            Box(Modifier.fillMaxWidth().height(1.dp).padding(vertical = 8.dp).background(textSec.copy(alpha = 0.15f)))

            // Chọn chế độ
            Text("Chế độ nhịn ăn", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FastingModes.forEachIndexed { idx, (label, hours) ->
                    val selected     = config.modeIndex == idx
                    val eatingHours  = 24 - hours
                    Card(
                        colors   = CardDefaults.cardColors(
                            containerColor = if (selected) accentBlue else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape    = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).clickable { onConfigChange(config.copy(modeIndex = idx)) }
                    ) {
                        Column(
                            modifier            = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                label,
                                // Thay Color.White → onPrimary cho Dark Mode
                                color      = if (selected) MaterialTheme.colorScheme.onPrimary else textPrimary,
                                fontSize   = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "nhịn ${hours}h",
                                color    = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else textSec,
                                fontSize = 11.sp
                            )
                            Text(
                                "ăn ${eatingHours}h",
                                color    = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f) else textSec.copy(alpha = 0.7f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Nút Bắt đầu / Kết thúc
            Button(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    if (config.isFasting) {
                        val now          = System.currentTimeMillis()
                        val elapsedSec   = (now - config.startTimeMillis) / 1000
                        val mode         = FastingModes.getOrElse(config.modeIndex) { FastingModes.first() }
                        val totalGoalSec = mode.second * 3600L
                        val completed    = elapsedSec >= totalGoalSec
                        val session = FastingSession(
                            startTime       = config.startTimeMillis,
                            endTime         = now,
                            modeLabel       = mode.first,
                            fastingHours    = mode.second,
                            durationSeconds = elapsedSec,
                            completed       = completed
                        )
                        scope.launch { fastingViewModel.insertSession(session) }
                        FastingReceiver.cancelFastingAlarms(context)
                        onConfigChange(config.copy(isFasting = false, isManualMode = false))
                    } else {
                        val now              = System.currentTimeMillis()
                        val mode             = FastingModes.getOrElse(config.modeIndex) { FastingModes.first() }
                        val totalFastingSec  = mode.second * 3600L
                        val reminderSec      = (totalFastingSec * 0.8).toLong()
                        val reminderTime     = now + reminderSec * 1000
                        val remainingMin     = (totalFastingSec - reminderSec) / 60
                        FastingReceiver.scheduleFastingReminder(context, reminderTime, remainingMin, mode.first)
                        FastingReceiver.scheduleFastingComplete(context, now + totalFastingSec * 1000, mode.second.toLong(), mode.first)
                        onConfigChange(config.copy(isFasting = true, startTimeMillis = now, isManualMode = true))
                    }
                },
                colors   = ButtonDefaults.buttonColors(
                    containerColor = if (config.isFasting) MaterialTheme.colorScheme.error else Color(0xFF4CAF50)
                ),
                shape    = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(
                    if (config.isFasting) "🔴 Kết thúc nhịn ăn" else "🟢 Bắt đầu nhịn ăn",
                    fontSize   = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color      = MaterialTheme.colorScheme.onPrimary
                )
            }

            Spacer(Modifier.height(12.dp))

            val mode = FastingModes.getOrElse(config.modeIndex) { FastingModes.first() }
            Text(
                "Nhịn ${mode.first}: ăn trong ${24 - mode.second}h, nhịn trong ${mode.second}h. Uống đủ nước trong khung nhịn nhé!",
                color     = textSec,
                fontSize  = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(24.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(textSec.copy(alpha = 0.15f)))

            FastingStatsChart(
                sessions       = sessions,
                period         = selectedPeriod,
                onPeriodChange = { selectedPeriod = it },
                textPrimary    = textPrimary,
                textSec        = textSec,
                accentBlue     = accentBlue
            )

            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(textSec.copy(alpha = 0.15f)))

            FastingHistoryList(
                sessions    = sessions.sortedByDescending { it.startTime }.take(20),
                textPrimary = textPrimary,
                textSec     = textSec
            )
        }
    }
}

// ============================================================================
//  FASTING STATS + HISTORY
// ============================================================================

@Composable
private fun FastingStatsChart(
    sessions      : List<FastingSession>,
    period        : Int,
    onPeriodChange: (Int) -> Unit,
    textPrimary   : Color,
    textSec       : Color,
    accentBlue    : Color
) {
    val dailyData = remember(sessions) {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        sessions.groupBy { sdf.format(Date(it.startTime)) }.mapValues { (_, d) ->
            d.sumOf { it.durationSeconds } / 3600.0
        }
    }
    val totalSessions = sessions.size
    val totalHours    = if (sessions.isNotEmpty()) sessions.sumOf { it.durationSeconds } / 3600.0 else 0.0
    val avgHours      = if (totalSessions > 0) totalHours / totalSessions else 0.0

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFFF9800).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Text("📊", fontSize = 16.sp) }
            Spacer(Modifier.width(8.dp))
            Text("Thống kê", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))

            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                listOf("Tuần", "Tháng").forEachIndexed { idx, label ->
                    val isSelected = period == idx
                    Box(
                        Modifier
                            .clickable { onPeriodChange(idx) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .background(
                                if (isSelected) accentBlue else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            // Thay Color.White → onPrimary
                            color      = if (isSelected) MaterialTheme.colorScheme.onPrimary else textSec,
                            fontSize   = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatsMiniCard("Phiên",   "$totalSessions",                          Color(0xFFFF9800), modifier = Modifier.weight(1f))
            StatsMiniCard("Tổng giờ", String.format("%.1f", totalHours),         accentBlue,       modifier = Modifier.weight(1f))
            StatsMiniCard("TB/phiên", String.format("%.1f", avgHours),           Color(0xFF4CAF50), modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        if (dailyData.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📭", fontSize = 32.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Chưa có dữ liệu nhịn ăn", color = textSec, fontSize = 13.sp)
                    Text("Kết thúc phiên nhịn ăn để xem thống kê!", color = textSec.copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        } else {
            FastingBarChart(dailyData = dailyData, textPrimary = textPrimary, textSec = textSec, accentBlue = accentBlue)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatsMiniCard(
    label   : String,
    value   : String,
    color   : Color,
    textSec : Color   = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Card(
        colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape    = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier            = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(label, color = textSec, fontSize = 11.sp)
        }
    }
}

@Composable
private fun FastingBarChart(
    dailyData  : Map<String, Double>,
    textPrimary: Color,
    textSec    : Color,
    accentBlue : Color
) {
    val sdf        = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val displaySdf = SimpleDateFormat("E", Locale.forLanguageTag("vi-VN"))
    val fullSdf    = SimpleDateFormat("dd/MM", Locale.getDefault())

    val sortedDates = remember(dailyData) { dailyData.keys.sorted().takeLast(30) }
    val maxHours    = remember(sortedDates, dailyData) {
        (sortedDates.maxOfOrNull { dailyData[it] ?: 0.0 } ?: 1.0).coerceAtLeast(1.0)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Giờ", color = textSec, fontSize = 10.sp, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(4.dp))

        Box(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val chartW   = size.width
                val chartH   = size.height
                val barCount = sortedDates.size.coerceAtLeast(1)
                val barSpacing = chartW / barCount
                val barWidth   = (barSpacing * 0.65f).coerceAtMost(28f)

                for (i in 0..4) {
                    val y = chartH * i / 4
                    drawLine(textSec.copy(alpha = 0.1f), Offset(0f, y), Offset(chartW, y), strokeWidth = 0.5f)
                }

                sortedDates.forEachIndexed { idx, dateStr ->
                    val hours  = dailyData[dateStr] ?: 0.0
                    val barH   = (hours / maxHours * chartH * 0.85f).toFloat().coerceAtLeast(0f)
                    val x      = barSpacing * idx + (barSpacing - barWidth) / 2
                    val y      = chartH - barH
                    val barColor = if (hours >= 12.0) Color(0xFF4CAF50) else Color(0xFFFF9800)
                    drawRoundRect(barColor, Offset(x, y), Size(barWidth, barH), CornerRadius(4f, 4f))
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val maxLabels = sortedDates.size.coerceAtMost(7)
            val step = (sortedDates.size / maxLabels).coerceAtLeast(1)
            sortedDates.filterIndexed { idx, _ -> idx % step == 0 }.forEach { dateStr ->
                val date    = sdf.parse(dateStr) ?: Date()
                val display = if (sortedDates.size <= 8) displaySdf.format(date) else fullSdf.format(date)
                Text(display, color = textSec, fontSize = if (sortedDates.size <= 8) 11.sp else 9.sp)
            }
        }
    }
}

@Composable
private fun FastingHistoryList(
    sessions   : List<FastingSession>,
    textPrimary: Color,
    textSec    : Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFFF9800).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Text("📋", fontSize = 16.sp) }
            Spacer(Modifier.width(8.dp))
            Text("Lịch sử", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (sessions.isNotEmpty()) {
                Text("${sessions.size} phiên gần nhất", color = textSec, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))

        if (sessions.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text("Chưa có phiên nhịn ăn nào", color = textSec, fontSize = 13.sp)
            }
        } else {
            val dateSdf = SimpleDateFormat("dd/MM", Locale.getDefault())
            val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            sessions.forEach { session ->
                val startDate   = Date(session.startTime)
                val endDate     = Date(session.endTime)
                val durationHrs = session.durationSeconds / 3600.0
                val isCompleted = session.completed
                Card(
                    colors   = CardDefaults.cardColors(
                        containerColor = if (isCompleted) Color(0xFF4CAF50).copy(alpha = 0.12f)
                                         else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    shape    = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier          = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .background(
                                    if (isCompleted) Color(0xFF4CAF50).copy(alpha = 0.15f)
                                    else Color(0xFFFF9800).copy(alpha = 0.15f)
                                ),
                            contentAlignment = Alignment.Center
                        ) { Text(if (isCompleted) "✅" else "⏹️", fontSize = 16.sp) }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(session.modeLabel, color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${String.format("%.1f", durationHrs)}h",
                                    color = if (isCompleted) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "${dateSdf.format(startDate)} ${timeSdf.format(startDate)} — ${timeSdf.format(endDate)}",
                                color = textSec, fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
//  FASTING HELPER FUNCTIONS
// ============================================================================

internal fun computeFastingViewState(config: FastingConfig): FastingViewState {
    val now          = System.currentTimeMillis()
    val mode         = FastingModes.getOrElse(config.modeIndex) { FastingModes.first() }
    val fastingHours = mode.second
    val totalSec     = fastingHours * 3600L

    if (!config.isFasting) {
        return FastingViewState(
            isFasting = false, elapsedSeconds = 0, totalSeconds = totalSec,
            progressPercent = 0f, timeDisplay = "00:00:00",
            periodLabel = "Khung ăn", icon = "🍽️", modeLabel = mode.first
        )
    }

    val elapsedSec  = (now - config.startTimeMillis) / 1000
    val remaining   = (totalSec - elapsedSec).coerceAtLeast(0)
    val rawProgress = if (totalSec > 0) (elapsedSec.toFloat() / totalSec) else 0f
    val progress    = rawProgress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
    val periodLabel = if (elapsedSec < totalSec) "Khung nhịn" else "Khung ăn"
    val icon        = if (elapsedSec < totalSec) "🥕" else "🍽️"
    val h = remaining / 3600; val m = (remaining % 3600) / 60; val s = remaining % 60
    val timeDisplay = String.format("%02d:%02d:%02d", h, m, s)
    val elapsedHours = elapsedSec / 3600
    val motivation = when {
        elapsedHours < 4            -> "🌱 Khởi đầu tốt! Hãy uống nước nhé!"
        elapsedHours < 8            -> "💪 Cố gắng! Cơ thể đang thích nghi!"
        elapsedHours < 12           -> "🔥 Mạnh mẽ! Đốt mỡ thừa hiệu quả!"
        elapsedHours < fastingHours -> "⚡ Sắp về đích! Giữ vững nhé!"
        else                        -> "🎉 Hoàn thành xuất sắc!"
    }

    return FastingViewState(
        isFasting = true, elapsedSeconds = elapsedSec, totalSeconds = totalSec,
        progressPercent = progress, timeDisplay = timeDisplay,
        periodLabel = periodLabel, icon = icon, modeLabel = mode.first,
        motivationalMessage = motivation
    )
}

internal fun loadFastingConfig(prefs: android.content.SharedPreferences): FastingConfig =
    FastingConfig(
        modeIndex       = prefs.getInt("fasting_mode", 0),
        isFasting       = prefs.getBoolean("is_fasting", false),
        startTimeMillis = prefs.getLong("fasting_start_time", 0L),
        isManualMode    = prefs.getBoolean("is_manual_mode", false)
    )

internal fun saveFastingConfig(prefs: android.content.SharedPreferences, config: FastingConfig) {
    prefs.edit().apply {
        putInt("fasting_mode", config.modeIndex)
        putBoolean("is_fasting", config.isFasting)
        putLong("fasting_start_time", config.startTimeMillis)
        putBoolean("is_manual_mode", config.isManualMode)
        apply()
    }
}
