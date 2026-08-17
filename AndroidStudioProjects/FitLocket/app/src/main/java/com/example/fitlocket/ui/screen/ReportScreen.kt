package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.components.SkeletonBlock
import com.example.fitlocket.ui.components.SkeletonCard
import com.example.fitlocket.ui.components.SkeletonWeightCard
import com.example.fitlocket.ui.viewmodel.ReportViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Điểm dữ liệu cho biểu đồ đường. */
private data class ChartPt(val x: Float, val y: Float)

// ========================================================================
//  MONTHLY REPORT SCREEN
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewModel: ReportViewModel = viewModel(),
    onBack: () -> Unit
) {
    val report by viewModel.report.collectAsStateWithLifecycle()
    var showExportMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            TopAppBar(
                title = {
                    Text(
                        text = "📊 Báo cáo tháng",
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
                actions = {
                    IconButton(onClick = { showExportMenu = true }) {
                        Icon(
                            Icons.Default.Share,
                            "Chia sẻ",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )

            if (report.isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SkeletonBlock(height = 48.dp, cornerRadius = 12.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SkeletonCard(modifier = Modifier.weight(1f), height = 80.dp)
                        SkeletonCard(modifier = Modifier.weight(1f), height = 80.dp)
                        SkeletonCard(modifier = Modifier.weight(1f), height = 80.dp)
                    }
                    SkeletonWeightCard()
                    SkeletonCard()
                    SkeletonCard()
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    MonthNavigation(
                        yearMonth = report.yearMonth,
                        monthName = viewModel.getMonthName(report.yearMonth),
                        onPrevious = { viewModel.previousMonth() },
                        onNext = { viewModel.nextMonth() },
                        onReset = { viewModel.resetToCurrentMonth() }
                    )

                    Spacer(Modifier.height(12.dp))
                    SummaryStatsRow(report = report)
                    Spacer(Modifier.height(20.dp))

                    if (report.weightMetrics.isNotEmpty()) {
                        WeightMonthlyChart(weightMetrics = report.weightMetrics)
                        Spacer(Modifier.height(20.dp))
                        WeightDetailCards(report = report)
                        Spacer(Modifier.height(20.dp))
                    }

                    if (report.totalWorkouts > 0) {
                        WorkoutSection(report = report)
                        Spacer(Modifier.height(20.dp))
                    }

                    WaterStepsSection(report = report)
                    Spacer(Modifier.height(20.dp))

                    if (report.dailySteps.isNotEmpty()) {
                        StepsMonthlyChart(report = report)
                        Spacer(Modifier.height(20.dp))
                    }

                    OverallSummary(report = report)
                    Spacer(Modifier.height(40.dp))
                }
            }
        }

        DropdownMenu(
            expanded = showExportMenu,
            onDismissRequest = { showExportMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("📷 Chia sẻ ảnh") },
                onClick = {
                    showExportMenu = false
                    viewModel.exportReportAsImage(context)
                }
            )
            DropdownMenuItem(
                text = { Text("📄 Xuất PDF") },
                onClick = {
                    showExportMenu = false
                    viewModel.exportReportAsPdf(context)
                }
            )
        }
    }
}

// ========================================================================
//  MONTH NAVIGATION
// ========================================================================

@Composable
private fun MonthNavigation(
    yearMonth: java.time.YearMonth,
    monthName: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReset: () -> Unit
) {
    val isCurrentMonth = yearMonth == java.time.YearMonth.now()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    Icons.Default.ChevronLeft,
                    "Tháng trước",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { if (!isCurrentMonth) onReset() }
            ) {
                Text(
                    text = monthName,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!isCurrentMonth) {
                    Text(
                        text = "Quay về tháng này",
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onNext,
                enabled = !isCurrentMonth
            ) {
                Icon(
                    Icons.Default.ChevronRight,
                    "Tháng sau",
                    tint = if (isCurrentMonth)
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    else
                        MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

// ========================================================================
//  SUMMARY STATS
// ========================================================================

@Composable
private fun SummaryStatsRow(report: com.example.fitlocket.ui.viewmodel.MonthlyReportData) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard(
                icon = "⚖️", label = "Cân nặng TB",
                value = report.weightAvg?.let { "$it kg" } ?: "---",
                color = Color(0xFF00BCD4), modifier = Modifier.fillMaxWidth()
            )
            SummaryCard(
                icon = "💧", label = "Nước/ngày",
                value = "${report.avgDailyWaterMl} ml",
                color = Color(0xFF2196F3), modifier = Modifier.fillMaxWidth()
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard(
                icon = "🏋️", label = "Tổng buổi tập",
                value = "${report.totalWorkouts}",
                color = Color(0xFFFF9800), modifier = Modifier.fillMaxWidth()
            )
            SummaryCard(
                icon = "🚶", label = "Bước TB/ngày",
                value = if (report.avgDailySteps > 0) "${report.avgDailySteps}" else "---",
                color = Color(0xFF4CAF50), modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SummaryCard(icon: String, label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Text(icon, fontSize = 20.sp) }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}

// ========================================================================
//  WEIGHT CHART
// ========================================================================

@Composable
private fun WeightMonthlyChart(weightMetrics: List<com.example.fitlocket.data.model.WeightMetric>) {
    if (weightMetrics.size < 2) return

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("📈 Biểu đồ cân nặng", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Xu hướng trong tháng", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))

            val wMin = weightMetrics.minOf { it.weight } - 1.5
            val wMax = weightMetrics.maxOf { it.weight } + 1.5
            val sdf = remember { DateTimeFormatter.ofPattern("dd/MM") }
            val points = remember(weightMetrics) {
                weightMetrics.mapIndexed { idx, m ->
                    val x = idx.toFloat() / (weightMetrics.size - 1).coerceAtLeast(1)
                    val y = ((wMax - m.weight) / (wMax - wMin)).toFloat()
                    ChartPt(x, y)
                }
            }
            val gridColor = MaterialTheme.colorScheme.outlineVariant

            Box(Modifier.fillMaxWidth().height(200.dp)) {
                Canvas(Modifier.fillMaxSize().padding(start = 40.dp, bottom = 28.dp)) {
                    val padLeft = 0f; val padTop = 0f; val chartW = size.width; val chartH = size.height
                    for (i in 0..4) {
                        val y = padTop + chartH * i / 4
                        drawLine(gridColor, Offset(padLeft, y), Offset(size.width, y), strokeWidth = 0.5f)
                    }
                    fun pxX(p: ChartPt) = padLeft + chartW * p.x
                    fun pxY(p: ChartPt) = padTop + chartH * p.y

                    val wPath = Path().apply {
                        points.forEachIndexed { i, p ->
                            val px = pxX(p); val py = pxY(p)
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                    }
                    drawPath(wPath, Color(0xFF00BCD4), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    val fillPath = Path().apply {
                        addPath(wPath)
                        lineTo(pxX(points.last()), padTop + chartH)
                        lineTo(pxX(points.first()), padTop + chartH)
                        close()
                    }
                    drawPath(fillPath, Color(0xFF00BCD4).copy(alpha = 0.1f))
                    points.forEach { p ->
                        val c = Offset(pxX(p), pxY(p))
                        drawCircle(Color(0xFF00BCD4), 5f, c)
                        drawCircle(Color.White, 2.5f, c)
                    }
                }
                Column(Modifier.fillMaxHeight().width(38.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    for (i in 0..4) {
                        Text(String.format("%.1f", wMax - (wMax - wMin) * i / 4),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), fontSize = 9.sp)
                    }
                }
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 40.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val first = sdf.format(java.time.Instant.ofEpochMilli(weightMetrics.first().timestamp).atZone(ZoneId.systemDefault()).toLocalDate())
                    val mid = sdf.format(java.time.Instant.ofEpochMilli(weightMetrics[(weightMetrics.size / 2).coerceIn(0, weightMetrics.lastIndex)].timestamp).atZone(ZoneId.systemDefault()).toLocalDate())
                    val last = sdf.format(java.time.Instant.ofEpochMilli(weightMetrics.last().timestamp).atZone(ZoneId.systemDefault()).toLocalDate())
                    Text(first, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                    Text(mid, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                    Text(last, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                }
            }
        }
    }
}

// ========================================================================
//  WEIGHT DETAIL CARDS
// ========================================================================

@Composable
private fun WeightDetailCards(report: com.example.fitlocket.ui.viewmodel.MonthlyReportData) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        WeightDetailCard("▶️", "Đầu tháng", report.weightStart?.let { "${it} kg" } ?: "---", Color(0xFF00BCD4), Modifier.weight(1f))
        WeightDetailCard("◀️", "Cuối tháng", report.weightCurrent?.let { "${it} kg" } ?: "---", Color(0xFF00BCD4), Modifier.weight(1f))
        WeightDetailCard("📉", "Thấp nhất", report.weightMin?.let { "${it} kg" } ?: "---", Color(0xFF4CAF50), Modifier.weight(1f))
        WeightDetailCard("📈", "Cao nhất", report.weightMax?.let { "${it} kg" } ?: "---", Color(0xFFF44336), Modifier.weight(1f))
    }
}

@Composable
private fun WeightDetailCard(icon: String, label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 16.sp)
            Spacer(Modifier.height(2.dp))
            Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, maxLines = 1)
        }
    }
}

// ========================================================================
//  WORKOUT SECTION
// ========================================================================

@Composable
private fun WorkoutSection(report: com.example.fitlocket.ui.viewmodel.MonthlyReportData) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🏋️ Hoạt động tập luyện", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("${report.totalWorkouts} buổi", color = Color(0xFFFF9800), fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                WorkoutStatCircle("⭐", "${report.totalXp}", "XP kiếm được", Color(0xFF4CAF50))
                WorkoutStatCircle("⏱️", "${report.totalWorkoutMinutes}", "Phút tập", Color(0xFF9C27B0))
                val avgM = if (report.totalWorkouts > 0) report.totalWorkoutMinutes / report.totalWorkouts else 0
                WorkoutStatCircle("📊", "$avgM", "Phút/buổi", Color(0xFFFF9800))
            }
        }
    }
}

@Composable
private fun WorkoutStatCircle(icon: String, value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { Text(icon, fontSize = 24.sp) }
        Spacer(Modifier.height(4.dp))
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    }
}

// ========================================================================
//  WATER + STEPS
// ========================================================================

@Composable
private fun WaterStepsSection(report: com.example.fitlocket.ui.viewmodel.MonthlyReportData) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val waterGoal = (report.user?.dailyWaterGoalMl ?: 2000).coerceAtLeast(1)
        val stepGoal = (report.user?.dailyStepGoal ?: 10000).coerceAtLeast(1)
        val waterProg = (report.avgDailyWaterMl.toFloat() / waterGoal).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
        val stepProg = (report.avgDailySteps.toFloat() / stepGoal).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
        WaterStatsCard("💧", if (report.totalWaterMl > 1000) "${report.totalWaterMl / 1000}L" else "${report.totalWaterMl}ml", "Tổng nước", "TB ${report.avgDailyWaterMl}ml/ngày", Color(0xFF2196F3), waterProg, modifier = Modifier.weight(1f))
        WaterStatsCard("🚶", if (report.totalSteps > 1000) "${report.totalSteps / 1000}K" else "${report.totalSteps}", "Tổng bước", "TB ${report.avgDailySteps}/ngày", Color(0xFF4CAF50), stepProg, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun WaterStatsCard(icon: String, value: String, title: String, subtitle: String, color: Color, progress: Float, modifier: Modifier = Modifier) {
    val safeProgress = progress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { Text(icon, fontSize = 24.sp) }
            Spacer(Modifier.height(6.dp))
            Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(safeProgress).clip(RoundedCornerShape(3.dp)).background(color))
            }
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}

// ========================================================================
//  STEPS CHART
// ========================================================================

@Composable
private fun StepsMonthlyChart(report: com.example.fitlocket.ui.viewmodel.MonthlyReportData) {
    val sortedDays = remember(report) { report.dailySteps.keys.sorted() }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🚶 Bước chân theo ngày", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("${sortedDays.size}/${report.yearMonth.lengthOfMonth()} ngày", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Spacer(Modifier.height(16.dp))
            val maxSteps = sortedDays.maxOfOrNull { report.dailySteps[it] ?: 0L }?.toFloat()?.coerceAtLeast(1f) ?: 1f
            sortedDays.take(31).forEach { date ->
                val steps = report.dailySteps[date] ?: 0L
                val fraction = (steps.toFloat() / maxSteps).let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0.05f, 1f) }
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(date.format(DateTimeFormatter.ofPattern("dd")), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.width(24.dp))
                    Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(3.dp)).background(Color(0xFF4CAF50)))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("${steps / 1000}K", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

// ========================================================================
//  OVERALL SUMMARY
// ========================================================================

@Composable
private fun OverallSummary(report: com.example.fitlocket.ui.viewmodel.MonthlyReportData) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { Text("📋", fontSize = 18.sp) }
                Spacer(Modifier.width(10.dp))
                Text("Tổng kết tháng", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            val tw = report.totalWorkouts; val tm = report.totalWorkoutMinutes; val tx = report.totalXp
            val twm = report.totalWaterMl; val awm = report.avgDailyWaterMl; val ts = report.totalSteps; val ads = report.avgDailySteps
            val summaryText = remember(report) {
                buildString {
                    appendLine("📊 Tổng kết tháng ${report.yearMonth.monthValue}/${report.yearMonth.year}")
                    appendLine()
                    if (report.weightStart != null && report.weightCurrent != null) {
                        val diff = report.weightCurrent - report.weightStart
                        val dir = if (diff < 0) "giảm" else if (diff > 0) "tăng" else "giữ nguyên"
                        val emoji = if (diff < 0) "✅" else if (diff > 0) "📈" else "➖"
                        appendLine("$emoji Cân nặng: $dir ${String.format("%.1f", kotlin.math.abs(diff))} kg")
                        appendLine("  (${report.weightStart} → ${report.weightCurrent} kg)")
                        appendLine()
                    }
                    if (report.bmiAvg != null) {
                        val cat = when { report.bmiAvg < 18.5 -> "Thiếu cân"; report.bmiAvg < 25.0 -> "Bình thường"; report.bmiAvg < 30.0 -> "Thừa cân"; else -> "Béo phì" }
                        appendLine("⚖️ BMI trung bình: ${report.bmiAvg} ($cat)")
                        appendLine()
                    }
                    if (report.fatAvg != null) { appendLine("💪 Mỡ cơ thể TB: ${report.fatAvg}%"); appendLine() }
                    appendLine("🏋️ Tập luyện: $tw buổi, $tm phút")
                    appendLine("⭐ XP kiếm được: $tx")
                    appendLine()
                    appendLine("💧 Nước uống: ${twm / 1000}L (TB ${awm}ml/ngày)")
                    appendLine()
                    if (ts > 0) {
                        appendLine("🚶 Bước chân: $ts bước (TB $ads/ngày)")
                        appendLine(if (ads >= 10000) "🔥 Xuất sắc! Bạn đạt mục tiêu 10.000 bước mỗi ngày!" else if (ads >= 7000) "💪 Khá tốt!" else "👣 Hãy vận động nhiều hơn!")
                    }
                }
            }
            Text(summaryText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}
