package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.data.model.CalorieEntry
import com.example.fitlocket.ui.components.SkeletonCard
import com.example.fitlocket.ui.viewmodel.CalorieViewModel
import com.example.fitlocket.util.formatNumber
import java.text.SimpleDateFormat
import java.util.*

// ========================================================================
//  CALORIE HISTORY SCREEN — Day / Week / Month
// ========================================================================

@Composable
fun CalorieHistoryScreen(
    viewModel: CalorieViewModel,
    currentUserId: Int,
    onBack: () -> Unit
) {
    val historyState by viewModel.historyState.collectAsState()

    // ─── Tab state ───
    var selectedTab by remember { mutableStateOf(0) } // 0=Day, 1=Week, 2=Month
    val tabTitles = listOf("📅 Ngày", "📆 Tuần", "🗓 Tháng")

    // ─── Date navigation (Day view) ───
    val todayCal = Calendar.getInstance()
    var viewDayStart by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
    }
    var monthOffset by remember { mutableStateOf(0) }
    val daySdf = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))

    val currentDayStart = viewDayStart
    val currentDayEnd = Calendar.getInstance().apply {
        timeInMillis = currentDayStart
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

    val isToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis == currentDayStart

    // ─── Load data on tab/date/month change ───
    LaunchedEffect(selectedTab, currentDayStart, monthOffset, currentUserId) {
        if (currentUserId <= 0) return@LaunchedEffect
        when (selectedTab) {
            0 -> viewModel.loadHistoryForDay(currentUserId, currentDayStart, currentDayEnd)
            1 -> viewModel.loadHistoryForWeek(currentUserId, currentDayStart)
            2 -> viewModel.loadHistoryForMonth(currentUserId, monthOffset)
        }
    }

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
        "BREAKFAST" to "🌅", "LUNCH" to "☀️",
        "DINNER" to "🌙", "SNACK" to "🍿"
    )
    val mealLabels = mapOf(
        "BREAKFAST" to "Sáng", "LUNCH" to "Trưa",
        "DINNER" to "Tối", "SNACK" to "Phụ"
    )

    // ─── Compute goal from today's state (re-use) ───
    val dailyGoal = viewModel.uiState.collectAsState().value.dailyGoal

    Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ─── TOP BAR ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color.Black)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "📊 Lịch sử calo",
                    color = Color.Black, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(48.dp)) // balance
            }

            // ─── TABS ───
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.White,
                contentColor = accentOrange,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = accentOrange
                    )
                }
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == index) accentOrange else textSec,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }

            // ─── DATE NAVIGATION ───
            when (selectedTab) {
                0 -> DayDateNavigator(
                    currentDayStart = currentDayStart,
                    daySdf = daySdf,
                    onPrev = {
                        val cal = Calendar.getInstance().apply { timeInMillis = viewDayStart }
                        cal.add(Calendar.DAY_OF_YEAR, -1)
                        viewDayStart = cal.timeInMillis
                    },
                    onNext = {
                        if (!isToday) {
                            val cal = Calendar.getInstance().apply { timeInMillis = viewDayStart }
                            cal.add(Calendar.DAY_OF_YEAR, 1)
                            viewDayStart = cal.timeInMillis
                        }
                    },
                    isToday = isToday
                )
                1 -> WeekDateNavigator(
                    currentDayStart = currentDayStart,
                    onPrev = {
                        val cal = Calendar.getInstance().apply { timeInMillis = viewDayStart }
                        cal.add(Calendar.DAY_OF_YEAR, -7)
                        viewDayStart = cal.timeInMillis
                    },
                    onNext = {
                        if (!isToday) {
                            val cal = Calendar.getInstance().apply { timeInMillis = viewDayStart }
                            cal.add(Calendar.DAY_OF_YEAR, 7)
                            viewDayStart = cal.timeInMillis
                        }
                    },
                    isToday = isToday
                )
                2 -> MonthDateNavigator(
                    monthOffset = monthOffset,
                    onPrev = { monthOffset-- },
                    onNext = {
                        if (monthOffset < 0) monthOffset++
                    },
                    isCurrent = monthOffset == 0
                )
            }

            // ─── LOADING ───
            if (historyState.isLoading) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(4) {
                        SkeletonCard()
                    }
                }
                return@Column
            }

            // ─── CONTENT ───
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> DayHistoryContent(
                        entries = historyState.entries,
                        totalCalories = historyState.totalCalories,
                        dailyGoal = dailyGoal,
                        mealIcons = mealIcons,
                        mealLabels = mealLabels,
                        textPrimary = textPrimary,
                        textSec = textSec,
                        accentOrange = accentOrange,
                        accentGreen = accentGreen,
                        accentBlue = accentBlue,
                        onDeleteEntry = { viewModel.deleteEntry(it) }
                    )
                    1 -> WeekHistoryContent(
                        summaries = historyState.dailySummaries,
                        totalCalories = historyState.totalCalories,
                        averageCalories = historyState.averageCalories,
                        dailyGoal = dailyGoal,
                        mealIcons = mealIcons,
                        mealLabels = mealLabels,
                        textPrimary = textPrimary,
                        textSec = textSec,
                        accentOrange = accentOrange,
                        accentGreen = accentGreen,
                        accentBlue = accentBlue
                    )
                    2 -> MonthHistoryContent(
                        summaries = historyState.dailySummaries,
                        totalCalories = historyState.totalCalories,
                        averageCalories = historyState.averageCalories,
                        dailyGoal = dailyGoal,
                        monthOffset = monthOffset,
                        textPrimary = textPrimary,
                        textSec = textSec,
                        accentOrange = accentOrange,
                        accentGreen = accentGreen,
                        accentBlue = accentBlue
                    )
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  DATE NAVIGATORS
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun DayDateNavigator(
    currentDayStart: Long,
    daySdf: SimpleDateFormat,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    isToday: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ChevronLeft, "Trước", tint = Color(0xFF333333))
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = daySdf.format(Date(currentDayStart)).replaceFirstChar { it.uppercase() },
                color = Color(0xFF333333), fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            if (isToday) Text("Hôm nay", color = Color(0xFFFF9800), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(36.dp),
            enabled = !isToday
        ) {
            Icon(
                Icons.Default.ChevronRight, "Sau",
                tint = if (isToday) Color(0xFFDDDDDD) else Color(0xFF333333)
            )
        }
    }
}

@Composable
private fun WeekDateNavigator(
    currentDayStart: Long,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    isToday: Boolean
) {
    val sdf = SimpleDateFormat("dd/MM", Locale.getDefault())
    val weekStartStr = sdf.format(Date(currentDayStart))
    val weekEndCal = Calendar.getInstance().apply {
        timeInMillis = currentDayStart
        add(Calendar.DAY_OF_YEAR, 6)
    }
    val weekEndStr = sdf.format(Date(weekEndCal.timeInMillis))

    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ChevronLeft, "Trước", tint = Color(0xFF333333))
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Tuần $weekStartStr - $weekEndStr",
                color = Color(0xFF333333), fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            if (isToday) Text("Tuần này", color = Color(0xFFFF9800), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(36.dp),
            enabled = !isToday
        ) {
            Icon(
                Icons.Default.ChevronRight, "Sau",
                tint = if (isToday) Color(0xFFDDDDDD) else Color(0xFF333333)
            )
        }
    }
}

@Composable
private fun MonthDateNavigator(
    monthOffset: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    isCurrent: Boolean
) {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("vi-VN"))
    val cal = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset) }
    val monthStr = sdf.format(cal.time).replaceFirstChar { it.uppercase() }

    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ChevronLeft, "Trước", tint = Color(0xFF333333))
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = monthStr,
                color = Color(0xFF333333), fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            if (isCurrent) Text("Tháng này", color = Color(0xFFFF9800), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(36.dp),
            enabled = !isCurrent
        ) {
            Icon(
                Icons.Default.ChevronRight, "Sau",
                tint = if (isCurrent) Color(0xFFDDDDDD) else Color(0xFF333333)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  DAY VIEW
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun DayHistoryContent(
    entries: List<CalorieEntry>,
    totalCalories: Int,
    dailyGoal: Int,
    mealIcons: Map<String, String>,
    mealLabels: Map<String, String>,
    textPrimary: Color,
    textSec: Color,
    accentOrange: Color,
    accentGreen: Color,
    accentBlue: Color,
    onDeleteEntry: (CalorieEntry) -> Unit
) {
    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🍽️", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("Không có dữ liệu", color = textSec, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("Chưa ghi nhận món ăn nào trong ngày này", color = textSec.copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
        return
    }

    val goalPercent = (totalCalories.toFloat() / dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ─── Summary card ───
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📊 Tổng quan", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${entries.size} món", color = textSec, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(totalCalories), color = accentOrange, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Tổng calo", color = textSec, fontSize = 11.sp)
                    }
                    Box(Modifier.width(1.dp).height(50.dp).background(Color(0xFFEEEEEE)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val avg = if (entries.isNotEmpty()) totalCalories / entries.size else 0
                        Text(formatNumber(avg), color = accentBlue, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("TB mỗi món", color = textSec, fontSize = 11.sp)
                    }
                    Box(Modifier.width(1.dp).height(50.dp).background(Color(0xFFEEEEEE)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(dailyGoal), color = textSec, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Mục tiêu", color = textSec, fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(12.dp))
                // Progress bar vs goal
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFF0F0F0))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(goalPercent)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (goalPercent >= 1f) listOf(accentGreen, accentGreen.copy(alpha = 0.7f))
                                else listOf(accentOrange, accentOrange.copy(alpha = 0.7f))
                            )
                        ))
                }

                if (goalPercent >= 1f) {
                    Spacer(Modifier.height(6.dp))
                    Text("✅ Đã đạt mục tiêu!", color = accentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    val remaining = dailyGoal - totalCalories
                    Spacer(Modifier.height(6.dp))
                    Text("Còn ${formatNumber(remaining)} calo để đạt mục tiêu", color = textSec, fontSize = 12.sp)
                }
            }
        }

        // ─── Entry list ───
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("🍽️ Các món ăn", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                // Sort by meal type (Breakfast, Lunch, Dinner, Snack)
                val mealOrder = listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK")
                val sortedEntries = entries.sortedBy { e ->
                    mealOrder.indexOf(e.mealType).let { if (it < 0) 99 else it }
                }

                sortedEntries.forEachIndexed { index, entry ->
                    DayEntryRow(
                        entry = entry,
                        mealIcons = mealIcons,
                        mealLabels = mealLabels,
                        textPrimary = textPrimary,
                        textSec = textSec,
                        accentOrange = accentOrange,
                        onDelete = { onDeleteEntry(entry) }
                    )
                    if (index < sortedEntries.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF0F0F0))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DayEntryRow(
    entry: CalorieEntry,
    mealIcons: Map<String, String>,
    mealLabels: Map<String, String>,
    textPrimary: Color,
    textSec: Color,
    accentOrange: Color,
    onDelete: () -> Unit
) {
    val icon = mealIcons[entry.mealType] ?: "🍽️"
    val label = mealLabels[entry.mealType] ?: ""
    val timeStr = remember(entry.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(entry.timestamp))
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFFFF3E0)), contentAlignment = Alignment.Center) {
            Text(icon, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.description.ifEmpty { "Món ăn" },
                color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text("$timeStr · $label", color = textSec, fontSize = 11.sp)
        }
        Text("+${entry.amountCalories}", color = accentOrange, fontSize = 16.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Close, "Xóa", tint = textSec.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  WEEK VIEW
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun WeekHistoryContent(
    summaries: List<CalorieViewModel.DailySummary>,
    totalCalories: Int,
    averageCalories: Int,
    dailyGoal: Int,
    mealIcons: Map<String, String>,
    mealLabels: Map<String, String>,
    textPrimary: Color,
    textSec: Color,
    accentOrange: Color,
    accentGreen: Color,
    accentBlue: Color
) {
    if (summaries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("📆", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("Không có dữ liệu", color = textSec, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("Chưa ghi nhận món ăn nào trong tuần này", color = textSec.copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
        return
    }

    val maxVal = summaries.maxOfOrNull { it.totalCalories }?.coerceAtLeast(1) ?: 1
    val daysWithData = summaries.count { it.totalCalories > 0 }
    val onTrackDays = summaries.count { it.totalCalories >= dailyGoal }

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ─── Week summary ───
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("📊 Tổng kết tuần", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(totalCalories), color = accentOrange, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Tổng calo", color = textSec, fontSize = 11.sp)
                    }
                    Box(Modifier.width(1.dp).height(50.dp).background(Color(0xFFEEEEEE)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(averageCalories), color = accentBlue, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("TB mỗi ngày", color = textSec, fontSize = 11.sp)
                    }
                    Box(Modifier.width(1.dp).height(50.dp).background(Color(0xFFEEEEEE)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$onTrackDays/7", color = accentGreen, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Đạt mục tiêu", color = textSec, fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("$daysWithData ngày có dữ liệu", color = textSec, fontSize = 12.sp)
            }
        }

        // ─── Weekly bar chart ───
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("📈 Biểu đồ tuần", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))

                summaries.forEach { day ->
                    val fraction = (day.totalCalories.toFloat() / maxVal).coerceIn(0.03f, 1f)
                    val isAboveGoal = day.totalCalories >= dailyGoal
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = day.dateLabel.split(",").first().trim(),
                            color = textSec, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(28.dp)
                        )
                        Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFF5F5F5))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (day.totalCalories == 0) Color(0xFFE0E0E0)
                                    else if (isAboveGoal) accentGreen
                                    else accentOrange
                                ))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (day.totalCalories >= 1000) "${day.totalCalories / 1000}K" else "${day.totalCalories}",
                            color = if (day.totalCalories == 0) textSec.copy(alpha = 0.5f) else textSec,
                            fontSize = 10.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(36.dp), textAlign = TextAlign.End
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(accentGreen))
                    Spacer(Modifier.width(4.dp))
                    Text("Đạt mục tiêu", color = textSec, fontSize = 10.sp)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(accentOrange))
                    Spacer(Modifier.width(4.dp))
                    Text("Dưới mục tiêu", color = textSec, fontSize = 10.sp)
                }
            }
        }

        // ─── Daily breakdown ───
        summaries.filter { it.totalCalories > 0 }.forEach { day ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(day.dateLabel, color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        Text("${formatNumber(day.totalCalories)} calo", color = accentOrange, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                    if (day.entries.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = day.entries.take(4).joinToString(" · ") {
                                "${it.description.ifEmpty { "-" }} (${it.amountCalories}K)"
                            },
                            color = textSec, fontSize = 11.sp, maxLines = 2
                        )
                        if (day.entries.size > 4) {
                            Text("+${day.entries.size - 4} món nữa", color = textSec.copy(alpha = 0.6f), fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  MONTH VIEW
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun MonthHistoryContent(
    summaries: List<CalorieViewModel.DailySummary>,
    totalCalories: Int,
    averageCalories: Int,
    dailyGoal: Int,
    monthOffset: Int,
    textPrimary: Color,
    textSec: Color,
    accentOrange: Color,
    accentGreen: Color,
    accentBlue: Color
) {
    val daysWithData = summaries.count { it.totalCalories > 0 }
    val onTrackDays = summaries.count { it.totalCalories >= dailyGoal }
    val bestDay = summaries.maxByOrNull { it.totalCalories }
    val worstDay = summaries.filter { it.totalCalories > 0 }.minByOrNull { it.totalCalories }

    if (summaries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🗓", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("Không có dữ liệu", color = textSec, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("Chưa ghi nhận món ăn nào trong tháng này", color = textSec.copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ─── Month summary ───
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("📊 Tổng kết tháng", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(totalCalories), color = accentOrange, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Tổng calo", color = textSec, fontSize = 11.sp)
                    }
                    Box(Modifier.width(1.dp).height(50.dp).background(Color(0xFFEEEEEE)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(averageCalories), color = accentBlue, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("TB/ngày có data", color = textSec, fontSize = 11.sp)
                    }
                    Box(Modifier.width(1.dp).height(50.dp).background(Color(0xFFEEEEEE)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$daysWithData", color = accentGreen, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Ngày có data", color = textSec, fontSize = 11.sp)
                    }
                }
            }
        }

        // ─── Best / Worst day ───
        if (bestDay != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("🏆", fontSize = 28.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Ngày ăn nhiều nhất", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(bestDay.dateLabel, color = textSec, fontSize = 11.sp)
                    }
                    Text("${formatNumber(bestDay.totalCalories)} calo", color = accentOrange, fontSize = 16.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        if (worstDay != null && worstDay != bestDay && worstDay.totalCalories > 0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("🥬", fontSize = 28.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Ngày ăn ít nhất", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(worstDay.dateLabel, color = textSec, fontSize = 11.sp)
                    }
                    Text("${formatNumber(worstDay.totalCalories)} calo", color = accentBlue, fontSize = 16.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        // ─── Monthly trend mini-chart ───
        val daysWithEntries = summaries.filter { it.totalCalories > 0 }
        if (daysWithEntries.size >= 2) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("📈 Xu hướng", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    val maxMonthVal = daysWithEntries.maxOfOrNull { it.totalCalories }?.coerceAtLeast(1) ?: 1
                    val displayDays = if (daysWithEntries.size > 30) daysWithEntries.takeLast(30) else daysWithEntries

                    displayDays.forEach { day ->
                        val fraction = (day.totalCalories.toFloat() / maxMonthVal).coerceIn(0.03f, 1f)
                        val isAboveGoal = day.totalCalories >= dailyGoal
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(day.timestamp)),
                                color = textSec, fontSize = 9.sp, modifier = Modifier.width(34.dp)
                            )
                            Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFF5F5F5))) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isAboveGoal) accentGreen else accentOrange
                                    ))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${day.totalCalories}",
                                color = textSec, fontSize = 9.sp,
                                modifier = Modifier.width(30.dp), textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }

        // ─── On-track stats ───
        Card(
            colors = CardDefaults.cardColors(containerColor = accentBlue.copy(alpha = 0.06f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("🎯 Thống kê mục tiêu", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$onTrackDays", color = accentGreen, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text("Đạt mục tiêu", color = textSec, fontSize = 11.sp)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${daysWithData - onTrackDays}", color = accentOrange, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text("Dưới mục tiêu", color = textSec, fontSize = 11.sp)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summaries.size - daysWithData}", color = textSec, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text("Không có data", color = textSec, fontSize = 11.sp)
                    }
                }
                if (daysWithData > 0) {
                    Spacer(Modifier.height(8.dp))
                    val onTrackPercent = (onTrackDays.toFloat() / daysWithData * 100).toInt()
                    Text("Tỉ lệ đạt mục tiêu: $onTrackPercent%", color = textSec, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
