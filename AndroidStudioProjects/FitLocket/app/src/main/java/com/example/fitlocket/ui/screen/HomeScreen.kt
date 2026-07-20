package com.example.fitlocket.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.material3.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.FastingSession
import com.example.fitlocket.data.model.User
import com.example.fitlocket.notifications.FastingReceiver
import com.example.fitlocket.data.model.WeightGoal
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.ui.theme.AvatarColors
import com.example.fitlocket.ui.viewmodel.CalorieViewModel
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.WaterViewModel
import android.content.Context
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import java.time.ZoneId
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke

// ========================================================================
//  HOME SCREEN
// ========================================================================

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    viewModel: FitViewModel = viewModel(),
    waterViewModel: WaterViewModel = viewModel(),
    calorieViewModel: CalorieViewModel = viewModel()
) {
    val currentUser    by viewModel.currentUser.observeAsState()
    val allUsers       by viewModel.allUsers.observeAsState(emptyList())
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

    val context     = LocalContext.current
    val showSteps   = com.example.fitlocket.widget.WidgetConfig.isStepsVisible(context)
    val showWater   = com.example.fitlocket.widget.WidgetConfig.isWaterVisible(context)
    val showWeight  = com.example.fitlocket.widget.WidgetConfig.isWeightVisible(context)
    val showCalories = com.example.fitlocket.widget.WidgetConfig.isCaloriesVisible(context)
    val showFasting  = com.example.fitlocket.widget.WidgetConfig.isFastingVisible(context)

    val scrollState = rememberScrollState()

    var showGoals        by remember { mutableStateOf(false) }
    var weightCardBounds by remember { mutableStateOf<Rect?>(null) }
    var showScale        by remember { mutableStateOf(false) }
    var showHistory      by remember { mutableStateOf(false) }
    var showChartDetail  by remember { mutableStateOf(false) }
    var showActivity     by remember { mutableStateOf(false) }
    var showWaterDetail  by remember { mutableStateOf(false) }
    var showUserSwitcher by remember { mutableStateOf(false) }
    var showCalorie by remember { mutableStateOf(false) }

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
                if (showWeight) {
                    AnimatedVisibility(visible = !showScale) {
                        with(sharedScope) {
                            WeightCard(
                                modifier = Modifier
                                    .sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "weight_card"),
                                        animatedVisibilityScope = this@AnimatedVisibility
                                    )
                                    .onGloballyPositioned { coordinates ->
                                        weightCardBounds = coordinates.boundsInRoot()
                                    },
                                scaleData        = scaleData,
                                lastWeight       = currentUser?.lastWeight,
                                memberName       = currentUser?.name ?: "",
                                currentUserId    = currentUser?.id ?: 0,
                                allUsers         = allUsers,
                                onClickMeasure   = { showScale = true },
                                onClickHistory   = { showHistory = true },
                                onSwitchUser     = { showUserSwitcher = true },
                                cardBg           = cardBg,
                                textPrimary      = textPrimary,
                                textSec          = textSec,
                                accentBlue       = accentBlue
                            )
                        }
                    }
                }

                // Nhịn ăn
                if (showFasting) {
                    FastingCard(cardBg = cardBg, textPrimary = textPrimary, textSec = textSec)
                }

                // Biểu đồ cân nặng
                if (showWeight && weightMetrics.size >= 2) {
                    WeightChartCard(
                        metrics     = weightMetrics.sortedBy { it.timestamp },
                        onClickHistory = { showChartDetail = true },
                        cardBg      = cardBg,
                        textPrimary = textPrimary,
                        textSec     = textSec,
                        accentBlue  = accentBlue
                    )
                }

                // Mục tiêu
                if (showWeight) {
                    GoalCard(
                        goals       = weightGoals,
                        currentWeight = currentUser?.lastWeight,
                        onSetGoal   = { showGoals = true },
                        cardBg      = cardBg,
                        textPrimary = textPrimary,
                        textSec     = textSec,
                        accentBlue  = accentBlue
                    )
                }

                // Vận động
                if (showSteps) {
                    ActivityCard(
                        viewModel = viewModel,
                        onOpen = { showActivity = true },
                        cardBg = cardBg,
                        textPrimary = textPrimary,
                        textSec = textSec
                    )
                }

                // Uống nước
                if (showWater) {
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
                }

                // Hồ sơ calo
                if (showCalories) {
                    CalorieCard(
                        viewModel   = viewModel,
                        onOpen      = { showCalorie = true },
                        cardBg      = cardBg,
                        textPrimary = textPrimary,
                        textSec     = textSec
                    )
                }

                Spacer(Modifier.height(4.dp))
            }

            // ── OVERLAYS ────────────────────────────────────────────────

            // Scale overlay
            AnimatedVisibility(
                visible = showScale,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showScale) {
                    showScale = false
                }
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
                        CloseButton(onClick = { showScale = false }, modifier = Modifier.align(Alignment.TopStart))
                    }
                }
            }

            // Water detail overlay (chỉ uống nước)
            AnimatedVisibility(
                visible = showWaterDetail,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showWaterDetail) {
                    showWaterDetail = false
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    WaterOnlyScreen(
                        viewModel = viewModel,
                        waterViewModel = waterViewModel,
                        currentUserId = currentUser?.id
                    )
                    CloseButton(onClick = { showWaterDetail = false }, modifier = Modifier.align(Alignment.TopStart))
                }
            }

            // Activity overlay (chỉ vận động)
            AnimatedVisibility(
                visible = showActivity,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showActivity) {
                    showActivity = false
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    ActivityOnlyScreen(viewModel = viewModel, waterViewModel = waterViewModel)
                    CloseButton(onClick = { showActivity = false }, modifier = Modifier.align(Alignment.TopStart))
                }
            }

            // Goals overlay
            AnimatedVisibility(
                visible = showGoals,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showGoals) {
                    showGoals = false
                }
                GoalsScreen(viewModel = viewModel, currentUser = currentUser, onBack = { showGoals = false })
            }

            // User Switcher Bottom Sheet
            if (showUserSwitcher) {
                UserSwitcherBottomSheet(
                    allUsers      = allUsers,
                    currentUserId = currentUser?.id ?: 0,
                    onSelect      = { user ->
                        viewModel.selectUser(user.id)
                        showUserSwitcher = false
                    },
                    onDismiss = { showUserSwitcher = false }
                )
            }

            // Weight History overlay (Danh sách lịch sử cũ)
            AnimatedVisibility(
                visible = showHistory,
                enter   = fadeIn(tween(250, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showHistory) {
                    showHistory = false
                }
                WeightHistoryScreen(
                    metrics    = weightMetrics,
                    memberName = currentUser?.name ?: "",
                    onBack     = { showHistory = false },
                    onDelete   = { metric -> viewModel.deleteWeightMetric(metric) },
                    viewModel  = viewModel
                )
            }

            // Weight Chart Detail overlay (Biểu đồ chi tiết mới như ảnh)
            AnimatedVisibility(
                visible = showChartDetail,
                enter   = fadeIn(tween(250, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showChartDetail) {
                    showChartDetail = false
                }
                WeightChartDetailScreen(
                    metrics      = weightMetrics,
                    currentUser  = currentUser,
                    weightGoals  = weightGoals,
                    onBack       = { showChartDetail = false },
                    onDelete     = { metric -> viewModel.deleteWeightMetric(metric) },
                    viewModel    = viewModel
                )
            }

            // Calorie Profile overlay
            AnimatedVisibility(
                visible = showCalorie,
                enter   = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(200, easing = FastOutSlowInEasing))
            ) {
                BackHandler(enabled = showCalorie) {
                    showCalorie = false
                }
                val stepsCalories by viewModel.stepsCalories.observeAsState(0)
                Box(modifier = Modifier.fillMaxSize()) {
                    CalorieProfileScreen(
                        viewModel = calorieViewModel,
                        currentUserId = currentUser?.id ?: 0,
                        stepsCalories = stepsCalories,
                        onBack = { showCalorie = false }
                    )
                }
            }

            // ── GAME-STYLE TOUR OVERLAY ──
            val tourVisible by viewModel.showAppTour.observeAsState(false)
            val tourStep by viewModel.tourStep.observeAsState(1)
            GameTourOverlay(
                visible = tourVisible == true && tourStep == 1,
                stepData = TourStepData(
                    stepNumber = 1,
                    totalSteps = 5,
                    emoji = "🏠",
                    title = "Trang chủ & Đo cân nặng",
                    description = "Nhấn vào nút bên dưới để bắt đầu đo chỉ số cơ thể của bạn bằng cân thông minh BLE qua Bluetooth.",
                    actionLabel = "⚖️ Đo ngay!",
                    action = {
                        showScale = true
                    },
                    spotlightArea = SpotlightArea.TOP
                ),
                onNext = { viewModel.nextTourStep() },
                onBack = null,
                onSkip = { viewModel.skipTour() },
                spotlightRect = weightCardBounds
            )
        }
    }
}

// ── Nút đóng overlay dùng chung ─────────────────────────────────────────
@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick  = onClick,
        modifier = modifier.padding(8.dp).statusBarsPadding().size(40.dp)
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = MaterialTheme.colorScheme.onBackground)
    }
}

// ── User Switcher Bottom Sheet ─────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserSwitcherBottomSheet(
    allUsers      : List<User>,
    currentUserId : Int,
    onSelect      : (User) -> Unit,
    onDismiss     : () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)

    // Phân loại: user chính và các thành viên gia đình
    val mainUser     = allUsers.firstOrNull()
    val familyMembers = if (allUsers.size > 1) allUsers.drop(1) else emptyList()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState,
        containerColor   = MaterialTheme.colorScheme.surface,
        shape            = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            // Handle bar
            Box(
                modifier = Modifier
                    .width(40.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(textSec.copy(alpha = 0.3f))
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(8.dp))

            // Main user (first item)
            if (mainUser != null) {
                UserSwitcherItem(
                    user          = mainUser,
                    isSelected    = mainUser.id == currentUserId,
                    textPrimary   = textPrimary,
                    textSec       = textSec,
                    accentBlue    = accentBlue,
                    onClick       = { onSelect(mainUser) }
                )
            }

            // Section: Thành viên gia đình
            if (familyMembers.isNotEmpty()) {
                Text(
                    text     = "Thành viên gia đình",
                    color    = textSec,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                familyMembers.forEach { user ->
                    UserSwitcherItem(
                        user          = user,
                        isSelected    = user.id == currentUserId,
                        textPrimary   = textPrimary,
                        textSec       = textSec,
                        accentBlue    = accentBlue,
                        onClick       = { onSelect(user) }
                    )
                }
            }

            // Guest account
            HorizontalDivider(
                modifier  = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                thickness = 0.5.dp,
                color     = textSec.copy(alpha = 0.2f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { /* Guest mode - không có action */ }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF5B8DEF)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👤", fontSize = 24.sp)
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text       = "Tài khoản khách",
                    color      = textPrimary,
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.Normal,
                    modifier   = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, textSec.copy(alpha = 0.4f), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun UserSwitcherItem(
    user        : User,
    isSelected  : Boolean,
    textPrimary : Color,
    textSec     : Color,
    accentBlue  : Color,
    onClick     : () -> Unit
) {
    val colorIndex = (user.id - 1).coerceIn(0, AvatarColors.lastIndex)
    val avatarBg   = AvatarColors[colorIndex]

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .background(
                if (isSelected) accentBlue.copy(alpha = 0.06f) else Color.Transparent
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            if (user.avatar != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(File(user.avatar))
                        .crossfade(true)
                        .build(),
                    contentDescription = user.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text       = user.name.first().uppercase(),
                    fontSize   = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color      = Color.White
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text       = user.name,
            color      = textPrimary,
            fontSize   = 16.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier   = Modifier.weight(1f)
        )
        // Checkmark nếu đang được chọn
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accentBlue),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, textSec.copy(alpha = 0.4f), CircleShape)
            )
        }
    }
}

// ========================================================================
//  WEIGHT HISTORY SCREEN
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightChartDetailScreen(
    metrics      : List<com.example.fitlocket.data.model.WeightMetric>,
    currentUser  : User?,
    weightGoals  : List<com.example.fitlocket.data.model.WeightGoal>,
    onBack       : () -> Unit,
    onDelete     : (com.example.fitlocket.data.model.WeightMetric) -> Unit = {},
    viewModel    : FitViewModel? = null
) {
    val context = LocalContext.current

    // Tab periods: 0 = Ngày, 1 = Tuần, 2 = Tháng, 3 = Tùy Chỉnh
    var selectedPeriod by remember { mutableStateOf(1) } // Default is Tuần (Week) as shown in the first screenshot

    // Anchor date
    var currentDate by remember { mutableStateOf(LocalDate.now()) }

    // Selected indicator tab: 0 = Cân nặng, 1 = BMI, 2 = Tỷ lệ mỡ, 3 = Lượng cơ, 4 = Lượng nước, 5 = Lượng mỡ nội tạng, 6 = lượng xương
    var selectedMetricIndex by remember { mutableStateOf(0) }

    val metricLabels = listOf(
        "Cân nặng" to "Kg",
        "BMI" to "",
        "Tỷ lệ mỡ" to "%",
        "Lượng cơ" to "%",
        "Lượng nước" to "%",
        "Lượng mỡ nội tạng" to "",
        "lượng xương" to "Kg"
    )

    val (metricLabel, unit) = metricLabels[selectedMetricIndex]

    // Calculate dates based on current selected period
    val (startMillis, endMillis) = remember(currentDate, selectedPeriod) {
        val zone = ZoneId.systemDefault()
        when (selectedPeriod) {
            0 -> { // Ngày
                val start = currentDate.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = currentDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                Pair(start, end)
            }
            1 -> { // Tuần
                val monday = currentDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sunday = monday.plusDays(6)
                val start = monday.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = sunday.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                Pair(start, end)
            }
            2 -> { // Tháng
                val firstDay = currentDate.withDayOfMonth(1)
                val lastDay = currentDate.withDayOfMonth(currentDate.lengthOfMonth())
                val start = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = lastDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                Pair(start, end)
            }
            else -> { // Tùy Chỉnh (Default to last 30 days)
                val start = currentDate.minusDays(30).atStartOfDay(zone).toInstant().toEpochMilli()
                val end = currentDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                Pair(start, end)
            }
        }
    }

    // Filter metrics
    val periodMetrics = remember(metrics, startMillis, endMillis) {
        metrics.filter { it.timestamp in startMillis..endMillis }.sortedBy { it.timestamp }
    }

    // Date range text to display in header selector
    val dateRangeStr = remember(currentDate, selectedPeriod) {
        val mmDdFormatter = DateTimeFormatter.ofPattern("MM/dd", Locale.getDefault())
        val yyyyMmFormatter = DateTimeFormatter.ofPattern("MM/yyyy", Locale.getDefault())
        when (selectedPeriod) {
            0 -> currentDate.format(DateTimeFormatter.ofPattern("MM/dd", Locale.getDefault()))
            1 -> {
                val monday = currentDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sunday = monday.plusDays(6)
                "${monday.format(mmDdFormatter)} - ${sunday.format(mmDdFormatter)}"
            }
            2 -> currentDate.format(yyyyMmFormatter)
            else -> {
                val start = currentDate.minusDays(30)
                "${start.format(mmDdFormatter)} - ${currentDate.format(mmDdFormatter)}"
            }
        }
    }

    // Date picker dialog
    val datePickerDialog = remember(currentDate) {
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                currentDate = LocalDate.of(year, month + 1, dayOfMonth)
            },
            currentDate.year,
            currentDate.monthValue - 1,
            currentDate.dayOfMonth
        )
    }

    // Helper for metric value extraction
    fun getMetricVal(m: com.example.fitlocket.data.model.WeightMetric): Double {
        return when (selectedMetricIndex) {
            0 -> m.weight
            1 -> m.bmi
            2 -> m.fatPercentage
            3 -> m.musclePercentage
            4 -> m.waterPercentage
            5 -> m.visceralFat
            6 -> m.boneMass
            else -> m.weight
        }
    }

    // Check if the current range contains today (to hide the next button)
    val isCurrentPeriod = remember(currentDate, selectedPeriod) {
        val today = LocalDate.now()
        when (selectedPeriod) {
            0 -> currentDate >= today
            1 -> {
                val monday = currentDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sunday = monday.plusDays(6)
                !today.isBefore(monday) && !today.isAfter(sunday) || currentDate.isAfter(today)
            }
            2 -> currentDate.year > today.year || (currentDate.year == today.year && currentDate.monthValue >= today.monthValue)
            else -> true
        }
    }

    // Stats calculations
    val avgVal = remember(periodMetrics, selectedMetricIndex) {
        if (periodMetrics.isNotEmpty()) {
            periodMetrics.map { getMetricVal(it) }.average()
        } else 0.0
    }

    val changeVal = remember(periodMetrics, selectedMetricIndex) {
        if (periodMetrics.size >= 2) {
            getMetricVal(periodMetrics.last()) - getMetricVal(periodMetrics.first())
        } else 0.0
    }

    val maxMetric = remember(periodMetrics, selectedMetricIndex) {
        if (periodMetrics.isNotEmpty()) periodMetrics.maxByOrNull { getMetricVal(it) } else null
    }
    val maxVal = maxMetric?.let { getMetricVal(it) } ?: 0.0
    val maxTimeStr = remember(maxMetric, selectedPeriod) {
        maxMetric?.let { m ->
            if (selectedPeriod == 0) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.timestamp))
            } else {
                SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(m.timestamp))
            }
        } ?: ""
    }

    val minMetric = remember(periodMetrics, selectedMetricIndex) {
        if (periodMetrics.isNotEmpty()) periodMetrics.minByOrNull { getMetricVal(it) } else null
    }
    val minVal = minMetric?.let { getMetricVal(it) } ?: 0.0
    val minTimeStr = remember(minMetric, selectedPeriod) {
        minMetric?.let { m ->
            if (selectedPeriod == 0) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.timestamp))
            } else {
                SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(m.timestamp))
            }
        } ?: ""
    }

    // Display labels for Stats Card
    val statsPeriodLabel = when (selectedPeriod) {
        0 -> "Ngày"
        1 -> "Trong 7 ngày"
        2 -> "Trong tháng"
        else -> "Tùy chỉnh"
    }

    val statsPeriodDateLabel = remember(currentDate, selectedPeriod) {
        val yyyyMmDd = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.getDefault())
        when (selectedPeriod) {
            0 -> currentDate.format(yyyyMmDd)
            1 -> {
                val monday = currentDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sunday = monday.plusDays(6)
                "${monday.format(yyyyMmDd)} ~ ${sunday.format(yyyyMmDd)}"
            }
            2 -> {
                val firstDay = currentDate.withDayOfMonth(1)
                val lastDay = currentDate.withDayOfMonth(currentDate.lengthOfMonth())
                "${firstDay.format(yyyyMmDd)} ~ ${lastDay.format(yyyyMmDd)}"
            }
            else -> {
                val start = currentDate.minusDays(30)
                "${start.format(yyyyMmDd)} ~ ${currentDate.format(yyyyMmDd)}"
            }
        }
    }

    // Colors
    val chartThemeColor = Color(0xFF4A90E2)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F8FA)) // Clean light grey background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ─── TOP APP BAR ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back Button
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Quay lại",
                        tint = Color.Black
                    )
                }

                Spacer(Modifier.weight(1f))

                // Avatar in the center
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE3F2FD)),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentUser?.avatar != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(File(currentUser.avatar))
                                .crossfade(true)
                                .build(),
                            contentDescription = currentUser.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        // Default profile silhouette icon
                        Text(
                            text = currentUser?.name?.firstOrNull()?.uppercase() ?: "U",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E88E5)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // Calendar icon
                IconButton(onClick = { datePickerDialog.show() }) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "Chọn ngày",
                        tint = Color.Black
                    )
                }

                // Sync/Refresh icon
                IconButton(onClick = {
                    viewModel?.loadStepsData()
                    android.widget.Toast.makeText(context, "Đã cập nhật dữ liệu", android.widget.Toast.LENGTH_SHORT).show()
                }) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Refresh,
                        contentDescription = "Cập nhật",
                        tint = Color.Black
                    )
                }
            }

            // ─── SEGMENTED PERIOD TABS ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(Color(0xFFECEFF1), RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val periods = listOf("Ngày", "Tuần", "Tháng", "Tùy Chỉnh")
                periods.forEachIndexed { index, label ->
                    val isSelected = selectedPeriod == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .clickable { selectedPeriod = index }
                            .then(
                                if (isSelected) Modifier.graphicsLayer {
                                    shadowElevation = 1.dp.toPx()
                                    shape = RoundedCornerShape(8.dp)
                                    clip = true
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color.Gray,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // ─── DATE NAVIGATION ROW ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Arrow
                IconButton(
                    onClick = {
                        currentDate = when (selectedPeriod) {
                            0 -> currentDate.minusDays(1)
                            1 -> currentDate.minusWeeks(1)
                            2 -> currentDate.minusMonths(1)
                            else -> currentDate.minusDays(30)
                        }
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.KeyboardArrowLeft,
                        contentDescription = "Trước",
                        tint = Color.Black
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Date Label
                Text(
                    text = dateRangeStr,
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.width(8.dp))

                // Right Arrow
                if (!isCurrentPeriod) {
                    IconButton(
                        onClick = {
                            currentDate = when (selectedPeriod) {
                                0 -> currentDate.plusDays(1)
                                1 -> currentDate.plusWeeks(1)
                                2 -> currentDate.plusMonths(1)
                                else -> currentDate.plusDays(30)
                            }
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.KeyboardArrowRight,
                            contentDescription = "Sau",
                            tint = Color.Black
                        )
                    }
                } else {
                    Spacer(Modifier.size(24.dp))
                }
            }

            // ─── SCROLLABLE CARDS CONTAINER ───
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // ─── CHART CARD ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Lightbulb icon
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Info,
                                contentDescription = "Tips",
                                tint = Color.LightGray,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                                    .clickable {
                                        android.widget.Toast.makeText(context, "Thông tin xu hướng chỉ số", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                            )
                        }

                        // Chart view
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .padding(top = 8.dp)
                        ) {
                            if (periodMetrics.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Không có dữ liệu trong khoảng thời gian này", color = Color.Gray, fontSize = 13.sp)
                                }
                            } else {
                                val values = periodMetrics.map { getMetricVal(it) }
                                val rawMin = values.minOrNull() ?: 0.0
                                val rawMax = values.maxOrNull() ?: 100.0
                                val diff = rawMax - rawMin
                                val margin = if (diff == 0.0) 2.0 else diff * 0.15
                                var yMin = rawMin - margin
                                var yMax = rawMax + margin

                                val targetWeight = if (selectedMetricIndex == 0) {
                                    weightGoals.firstOrNull { it.isActive }?.targetWeight
                                } else {
                                    null
                                }
                                if (targetWeight != null) {
                                    yMin = minOf(yMin, targetWeight - 1.5)
                                    yMax = maxOf(yMax, targetWeight + 1.5)
                                }

                                val finalYmin = yMin.toFloat()
                                val finalYmax = yMax.toFloat()
                                val steps = 4
                                val range = finalYmax - finalYmin

                                Row(modifier = Modifier.fillMaxSize()) {
                                    // Y-axis labels
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(42.dp)
                                            .padding(bottom = 24.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        for (i in 0..steps) {
                                            val labelVal = finalYmax - (range * i / steps)
                                            Text(
                                                text = String.format(Locale.getDefault(), "%.1f", labelVal),
                                                color = Color.Gray.copy(alpha = 0.8f),
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    // Canvas area
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    ) {
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(bottom = 24.dp)
                                        ) {
                                            val width = size.width
                                            val height = size.height

                                            // Draw horizontal grid lines
                                            for (i in 0..steps) {
                                                val y = height * i / steps
                                                drawLine(
                                                    color = Color.LightGray.copy(alpha = 0.5f),
                                                    start = Offset(0f, y),
                                                    end = Offset(width, y),
                                                    strokeWidth = 0.5.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(
                                                        floatArrayOf(8f, 8f), 0f
                                                    )
                                                )
                                            }

                                            // Draw target line
                                            if (targetWeight != null) {
                                                val yTarget = height * (finalYmax - targetWeight.toFloat()) / range
                                                drawLine(
                                                    color = Color(0xFF4A90E2).copy(alpha = 0.4f),
                                                    start = Offset(0f, yTarget),
                                                    end = Offset(width, yTarget),
                                                    strokeWidth = 1.5.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(
                                                        floatArrayOf(4f, 4f), 0f
                                                    )
                                                )
                                            }

                                            // Point coordinates
                                            val points = periodMetrics.mapIndexed { idx, m ->
                                                val x = if (periodMetrics.size > 1) {
                                                    width * idx.toFloat() / (periodMetrics.size - 1)
                                                } else {
                                                    width / 2f
                                                }
                                                val y = height * (finalYmax - getMetricVal(m).toFloat()) / range
                                                Offset(x, y)
                                            }

                                            // Draw area gradient
                                            if (points.size >= 2) {
                                                val fillPath = Path().apply {
                                                    moveTo(points.first().x, points.first().y)
                                                    for (i in 1 until points.size) {
                                                        lineTo(points[i].x, points[i].y)
                                                    }
                                                    lineTo(points.last().x, height)
                                                    lineTo(points.first().x, height)
                                                    close()
                                                }
                                                drawPath(
                                                    path = fillPath,
                                                    brush = Brush.verticalGradient(
                                                        colors = listOf(
                                                            chartThemeColor.copy(alpha = 0.15f),
                                                            chartThemeColor.copy(alpha = 0.01f)
                                                        )
                                                    )
                                                )
                                            }

                                            // Draw line path
                                            if (points.size >= 2) {
                                                val linePath = Path().apply {
                                                    moveTo(points.first().x, points.first().y)
                                                    for (i in 1 until points.size) {
                                                        lineTo(points[i].x, points[i].y)
                                                    }
                                                }
                                                drawPath(
                                                    path = linePath,
                                                    color = chartThemeColor,
                                                    style = Stroke(
                                                        width = 2.5.dp.toPx(),
                                                        cap = StrokeCap.Round,
                                                        join = StrokeJoin.Round
                                                    )
                                                )
                                            }

                                            // Draw points + values above them
                                            points.forEachIndexed { idx, offset ->
                                                drawCircle(
                                                    color = chartThemeColor,
                                                    radius = 4.dp.toPx(),
                                                    center = offset
                                                )
                                                drawCircle(
                                                    color = Color.White,
                                                    radius = 1.5.dp.toPx(),
                                                    center = offset
                                                )

                                                // Draw label text
                                                val mVal = getMetricVal(periodMetrics[idx])
                                                val label = String.format(Locale.getDefault(), "%.1f", mVal)
                                                val textPaint = android.graphics.Paint().apply {
                                                    color = android.graphics.Color.parseColor("#757575")
                                                    textSize = 28f
                                                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                                                    textAlign = android.graphics.Paint.Align.CENTER
                                                }
                                                drawContext.canvas.nativeCanvas.drawText(
                                                    label,
                                                    offset.x,
                                                    offset.y - 18f,
                                                    textPaint
                                                )
                                            }
                                        }

                                        // Draw target label on top of Canvas
                                        if (targetWeight != null) {
                                            val yTargetDp = (yMax - targetWeight).toFloat() / range
                                            Box(
                                                modifier = Modifier
                                                    .offset(y = (220.dp - 24.dp) * yTargetDp - 8.dp)
                                                    .background(Color.White.copy(alpha = 0.85f))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "⌖ ${String.format(Locale.getDefault(), "%.1f", targetWeight)}",
                                                    color = chartThemeColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        // X-axis labels at bottom of Canvas
                                        val xAxisSdf = remember(selectedPeriod) {
                                            when (selectedPeriod) {
                                                0 -> SimpleDateFormat("HH:mm", Locale.getDefault())
                                                else -> SimpleDateFormat("MM/dd", Locale.getDefault())
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .height(20.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            if (periodMetrics.size >= 2) {
                                                periodMetrics.forEachIndexed { idx, m ->
                                                    val showLabel = periodMetrics.size <= 5 || idx == 0 || idx == periodMetrics.lastIndex || idx == periodMetrics.size / 2
                                                    if (showLabel) {
                                                        Text(
                                                            text = xAxisSdf.format(Date(m.timestamp)),
                                                            color = Color.Gray,
                                                            fontSize = 10.sp,
                                                            modifier = Modifier.weight(1f),
                                                            textAlign = when (idx) {
                                                                0 -> TextAlign.Start
                                                                periodMetrics.lastIndex -> TextAlign.End
                                                                else -> TextAlign.Center
                                                            }
                                                        )
                                                    } else {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            } else if (periodMetrics.size == 1) {
                                                Text(
                                                    text = xAxisSdf.format(Date(periodMetrics.first().timestamp)),
                                                    color = Color.Gray,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ─── STATISTICS CARD ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        // Header row of statistics card
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statsPeriodLabel,
                                color = Color.Gray,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = statsPeriodDateLabel,
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        // Row 1: Average + Change
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Average Column
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%.1f", avgVal),
                                    color = Color.Black,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "$metricLabel trung bình${if (unit.isNotEmpty()) "($unit)" else ""}",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                            }

                            // Change Column
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    val isGoodChange = remember(selectedMetricIndex, changeVal) {
                                        if (selectedMetricIndex in listOf(0, 1, 2, 5)) {
                                            changeVal <= 0
                                        } else {
                                            changeVal >= 0
                                        }
                                    }
                                    val arrowColor = if (changeVal == 0.0) Color.Gray else if (isGoodChange) Color(0xFF4CAF50) else Color(0xFFE57373)
                                    val arrowChar = if (changeVal > 0) "↑" else if (changeVal < 0) "↓" else ""

                                    if (arrowChar.isNotEmpty()) {
                                        Text(
                                            text = arrowChar,
                                            color = arrowColor,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }

                                    Text(
                                        text = String.format(Locale.getDefault(), "%.1f", Math.abs(changeVal)),
                                        color = if (changeVal == 0.0) Color.Black else arrowColor,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Thay Đổi",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEEEEEE)))
                        Spacer(Modifier.height(20.dp))

                        // Row 2: Max + Min
                        Row(modifier = Modifier.fillMaxWidth()) {
                            // Max Column
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%.1f", maxVal),
                                    color = Color.Black,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tối Đa",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                                if (maxTimeStr.isNotEmpty()) {
                                    Text(
                                        text = maxTimeStr,
                                        color = Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            // Min Column
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%.1f", minVal),
                                    color = Color.Black,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tối Thiểu",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                                if (minTimeStr.isNotEmpty()) {
                                    Text(
                                        text = minTimeStr,
                                        color = Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ─── BOTTOM HORIZONTAL SCROLL TABS ───
            Surface(
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) {
                    itemsIndexed(metricLabels) { index, (label, _) ->
                        val isSelected = selectedMetricIndex == index
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { selectedMetricIndex = index }
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color(0xFF4A90E2) else Color.Gray,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height(3.dp)
                                    .background(
                                        if (isSelected) Color(0xFF4A90E2) else Color.Transparent,
                                        RoundedCornerShape(1.5.dp)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

// ========================================================================
//  ORIGINAL WEIGHT HISTORY SCREEN (LIST VIEW WITH DELETION)
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun WeightHistoryScreen(
    metrics    : List<com.example.fitlocket.data.model.WeightMetric>,
    memberName : String,
    onBack     : () -> Unit,
    onDelete   : (com.example.fitlocket.data.model.WeightMetric) -> Unit = {},
    viewModel  : FitViewModel? = null
) {
    val bgColor     = MaterialTheme.colorScheme.background
    val surfaceColor= MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)
    val orange      = Color(0xFFFF9800)

    // Filter state: 0=Tất cả, 1=Buổi sáng (5-11), 2=Buổi chiều (11-17), 3=Buổi tối (17-24+)
    var filterIndex by remember { mutableStateOf(0) }
    val filterLabels = listOf("Tất cả", "Buổi sáng", "Buổi chiều", "Buổi tối")

    val cal = remember { java.util.Calendar.getInstance() }
    val filteredMetrics = remember(metrics, filterIndex) {
        val sorted = metrics.sortedByDescending { it.timestamp }
        if (filterIndex == 0) sorted
        else sorted.filter { m ->
            cal.timeInMillis = m.timestamp
            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
            when (filterIndex) {
                1 -> hour in 5..10   // Buổi sáng 5h-10h59
                2 -> hour in 11..16  // Buổi chiều 11h-16h59
                3 -> hour >= 17 || hour < 5  // Buổi tối/đêm
                else -> true
            }
        }
    }

    // Nhóm theo tháng "yyyy/MM"
    val monthSdf  = remember { java.text.SimpleDateFormat("yyyy/MM", java.util.Locale.getDefault()) }
    val timeSdf   = remember { java.text.SimpleDateFormat("MM/dd\nHH:mm", java.util.Locale.getDefault()) }

    val groupedByMonth = remember(filteredMetrics) {
        filteredMetrics.groupBy { monthSdf.format(java.util.Date(it.timestamp)) }
            .entries.sortedByDescending { it.key }
    }

    // Expanded state per month group
    val expandedMonths = remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(groupedByMonth) {
        // Auto expand first month
        expandedMonths.value = groupedByMonth.firstOrNull()?.key?.let { setOf(it) } ?: emptySet()
    }

    // Delete confirm
    var deleteTarget by remember { mutableStateOf<com.example.fitlocket.data.model.WeightMetric?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── TOP APP BAR ──────────────────────────────────────────────
            Surface(
                color = surfaceColor,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back button
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = textPrimary
                        )
                    }
                    // Title
                    Text(
                        text = if (memberName.isNotEmpty()) "$memberName - Lịch sử" else "Lịch sử cân",
                        color = textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    // Calendar icon
                    IconButton(onClick = { /* TODO: date picker */ }) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.DateRange,
                            contentDescription = "Chọn tháng",
                            tint = textPrimary
                        )
                    }
                    // Delete icon
                    IconButton(onClick = { /* TODO: batch delete */ }) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Delete,
                            contentDescription = "Xóa",
                            tint = textSec
                        )
                    }
                }
            }

            // ── FILTER TABS ──────────────────────────────────────────────
            Surface(color = surfaceColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filterLabels.forEachIndexed { idx, label ->
                        val selected = filterIndex == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .border(
                                    width  = 1.dp,
                                    color  = if (selected) accentBlue else textSec.copy(alpha = 0.3f),
                                    shape  = RoundedCornerShape(20.dp)
                                )
                                .background(if (selected) accentBlue.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { filterIndex = idx }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text     = label,
                                color    = if (selected) accentBlue else textSec,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // ── TABLE HEADER ─────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Thời gian",    color = textSec, fontSize = 12.sp, modifier = Modifier.width(70.dp))
                Text("Cân nặng(Kg)", color = textSec, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("Tỷ lệ mỡ",    color = textSec, fontSize = 12.sp, modifier = Modifier.weight(1f))
                // Settings icon placeholder
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Settings,
                    contentDescription = null,
                    tint = textSec,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.15f)))

            // ── LIST ─────────────────────────────────────────────────────
            if (filteredMetrics.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📭", fontSize = 40.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("Chưa có dữ liệu cân", color = textSec, fontSize = 15.sp)
                    }
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.weight(1f)
                ) {
                    groupedByMonth.forEach { (month, monthMetrics) ->
                        // ── Month header ──
                        val isExpanded = expandedMonths.value.contains(month)

                        // Tính tổng thay đổi trong tháng
                        val sortedGroup = monthMetrics.sortedBy { it.timestamp }
                        val weightChange = if (sortedGroup.size >= 2)
                            sortedGroup.last().weight - sortedGroup.first().weight else 0.0
                        val fatChange = if (sortedGroup.size >= 2)
                            sortedGroup.last().fatPercentage - sortedGroup.first().fatPercentage else 0.0

                        item(key = "header_$month") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedMonths.value =
                                            if (isExpanded) expandedMonths.value - month
                                            else expandedMonths.value + month
                                    }
                                    .background(bgColor)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Orange vertical bar
                                Box(
                                    modifier = Modifier
                                        .width(3.dp).height(18.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(orange)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = month,
                                    color = orange,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(70.dp)
                                )
                                // Weight change
                                val wSign = if (weightChange > 0) "+" else ""
                                Text(
                                    text = "$wSign${String.format("%.1f", weightChange)}",
                                    color = orange,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                // Fat change
                                val fSign = if (fatChange > 0) "+" else ""
                                Text(
                                    text = "$fSign${String.format("%.1f", fatChange)}",
                                    color = orange,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                // Chevron
                                Icon(
                                    imageVector = if (isExpanded)
                                        androidx.compose.material.icons.Icons.Default.KeyboardArrowUp
                                    else
                                        Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = orange,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.1f)))
                        }

                        // ── Month rows ──
                        if (isExpanded) {
                            items(
                                monthMetrics.sortedByDescending { it.timestamp },
                                key = { it.id }
                            ) { metric ->
                                val prev = monthMetrics.sortedBy { it.timestamp }
                                    .lastOrNull { it.timestamp < metric.timestamp }

                                val dW = prev?.let { metric.weight - it.weight }
                                val dF = prev?.let { metric.fatPercentage - it.fatPercentage }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { /* expand detail */ },
                                            onLongClick = { deleteTarget = metric }
                                        )
                                        .background(surfaceColor)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Time (MM/dd\nHH:mm)
                                    Text(
                                        text  = timeSdf.format(java.util.Date(metric.timestamp)),
                                        color = textSec,
                                        fontSize = 12.sp,
                                        modifier  = Modifier.width(70.dp),
                                        lineHeight = 16.sp
                                    )
                                    // Weight + delta
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = String.format("%.1f", metric.weight),
                                            color = textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (dW != null) {
                                            Spacer(Modifier.width(3.dp))
                                            val dSign = if (dW > 0) "+" else ""
                                            Text(
                                                text = "$dSign${String.format("%.1f", dW)}",
                                                color = if (dW > 0.01) Color(0xFFF44336)
                                                        else if (dW < -0.01) Color(0xFF4CAF50)
                                                        else textSec,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(bottom = 1.dp)
                                            )
                                        }
                                    }
                                    // Fat % + delta
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = String.format("%.1f", metric.fatPercentage),
                                            color = textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (dF != null) {
                                            Spacer(Modifier.width(3.dp))
                                            val dSign = if (dF > 0) "+" else ""
                                            Text(
                                                text = "$dSign${String.format("%.1f", dF)}",
                                                color = if (dF > 0.01) Color(0xFFF44336)
                                                        else if (dF < -0.01) Color(0xFF4CAF50)
                                                        else textSec,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(bottom = 1.dp)
                                            )
                                        }
                                    }
                                    // Empty last column (settings icon column)
                                    Spacer(Modifier.size(16.dp))
                                }
                                Box(Modifier.fillMaxWidth().height(0.5.dp).background(textSec.copy(alpha = 0.07f)))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }

            // ── BOTTOM ACTION BUTTONS ────────────────────────────────────
            Surface(
                color = surfaceColor,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { /* TODO: compare */ },
                        colors  = ButtonDefaults.buttonColors(containerColor = accentBlue),
                        shape   = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("So sánh", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    Button(
                        onClick = { viewModel?.exportWeightHistory() },
                        colors  = ButtonDefaults.buttonColors(containerColor = accentBlue),
                        shape   = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Xuất dữ liệu", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }

        // Delete confirmation dialog
        deleteTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = { Text("Xóa bản ghi?") },
                text  = { Text("Bạn có chắc muốn xóa bản ghi cân ${String.format("%.1f", target.weight)} kg này?") },
                confirmButton = {
                    TextButton(onClick = {
                        onDelete(target)
                        deleteTarget = null
                    }) { Text("Xóa", color = Color(0xFFF44336)) }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) { Text("Hủy") }
                }
            )
        }
    }
}

//  THẺ CÂN NẶNG
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightCard(
    modifier      : Modifier = Modifier,
    scaleData     : com.example.fitlocket.ble.ScaleData?,
    lastWeight    : Double?,
    memberName    : String,
    currentUserId : Int = 0,
    allUsers      : List<User> = emptyList(),
    onClickMeasure: () -> Unit,
    onClickHistory: () -> Unit,
    onSwitchUser  : () -> Unit = {},
    cardBg        : Color,
    textPrimary   : Color,
    textSec       : Color,
    accentBlue    : Color
) {
    val displayWeight = scaleData?.weight?.let { String.format("%.2f", it) }
        ?: lastWeight?.let { String.format("%.2f", it) }
        ?: "0.00"
    val bmi         = scaleData?.bmi ?: 0.0
    val bmiCategory = getBmiCategory(bmi)
    val isBmiValid  = bmi > 0
    val localLastWeight = lastWeight
    val diff        = if (scaleData != null && localLastWeight != null && localLastWeight > 0)
                          scaleData.weight - localLastWeight else null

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
                // Nút chuyển người dùng
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentBlue.copy(alpha = 0.12f))
                        .clickable { onSwitchUser() },
                    contentAlignment = Alignment.Center
                ) {
                    // Hiển thị avatar thu nhỏ của user hiện tại
                    val colorIndex = (currentUserId - 1).coerceIn(0, AvatarColors.lastIndex)
                    val avatarBg = AvatarColors[colorIndex]
                    val currentUserObj = allUsers.find { it.id == currentUserId }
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
                                contentDescription = currentUserObj.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = if (memberName.isNotEmpty()) memberName.first().uppercase() else "?",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    // Tên thành viên + mũi tên chỉ xuống gợi ý có thể click
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onSwitchUser() }
                    ) {
                        Text(
                            text = memberName.ifEmpty { "Cân Bluetooth" },
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Chuyển người dùng",
                            tint = textSec,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
//  THẺ NHỊN ĂN (có tương tác)
// ========================================================================

private data class FastingConfig(
    val modeIndex: Int = 0,       // 0=16:8, 1=18:6, 2=20:4
    val isFasting: Boolean = false,
    val startTimeMillis: Long = 0L,
    val isManualMode: Boolean = false
)

private data class FastingViewState(
    val isFasting      : Boolean,
    val elapsedSeconds : Long,
    val totalSeconds   : Long,
    val progressPercent: Float,
    val timeDisplay    : String,
    val periodLabel    : String,
    val icon           : String,
    val modeLabel      : String
)

private val FastingModes = listOf(
    "16:8" to 16,
    "18:6" to 18,
    "20:4" to 20
)

@Composable
private fun FastingCard(cardBg: Color, textPrimary: Color, textSec: Color) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("fasting_prefs", Context.MODE_PRIVATE) }

    var config by remember { mutableStateOf(loadFastingConfig(prefs)) }
    var showSheet by remember { mutableStateOf(false) }

    // Tick counter để trigger recomposition mỗi giây
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(config.isFasting, config.startTimeMillis, config.modeIndex) {
        while (config.isFasting) {
            tick = tick + 1
            delay(1000)
        }
    }

    val viewState = remember(config, tick) { computeFastingViewState(config) }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth().clickable { showSheet = true },
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Nhịn ăn", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(viewState.modeLabel, color = textSec, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                Text("›", color = textSec, fontSize = 22.sp)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (viewState.isFasting) {
                        Text(viewState.periodLabel, color = Color(0xFFFF9800), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${viewState.timeDisplay} còn lại", color = textSec, fontSize = 12.sp)
                    } else {
                        Text("Chào mừng", color = textSec, fontSize = 13.sp)
                        Text("Hãy bắt đầu kế hoạch nhịn\năn của bạn!", color = textSec, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text      = if (viewState.isFasting) "🥕\n⏰" else "⏰\n🍒",
                    fontSize  = 34.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 40.sp
                )
            }
        }
    }

    // ── Bottom Sheet ──
    if (showSheet) {
        FastingBottomSheet(
            config      = config,
            viewState   = viewState,
            context     = context,
            onConfigChange = { newConfig ->
                config = newConfig
                saveFastingConfig(prefs, newConfig)
            },
            onDismiss   = { showSheet = false }
        )
    }
}

// ── Bottom Sheet ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FastingBottomSheet(
    config      : FastingConfig,
    viewState   : FastingViewState,
    context     : Context,
    onConfigChange: (FastingConfig) -> Unit,
    onDismiss   : () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)
    val dao = remember { AppDatabase.getDatabase(context).fitDao() }
    val scope = rememberCoroutineScope()

    // Load fasting sessions cho thống kê
    var sessions by remember { mutableStateOf<List<FastingSession>>(emptyList()) }
    var selectedPeriod by remember { mutableIntStateOf(0) } // 0 = Tuần, 1 = Tháng

    LaunchedEffect(selectedPeriod) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val startTime = if (selectedPeriod == 0) {
            // 7 ngày trước
            cal.timeInMillis - 7 * 24 * 60 * 60 * 1000L
        } else {
            // 30 ngày trước
            cal.timeInMillis - 30L * 24 * 60 * 60 * 1000
        }
        dao.getFastingSessionsInRange(startTime, now).collect { s ->
            sessions = s
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Handle bar
            Box(
                modifier = Modifier
                    .width(40.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(textSec.copy(alpha = 0.3f))
            )
            Spacer(Modifier.height(20.dp))

            // Title
            Text("🥕 Nhịn ăn gián đoạn", color = textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Intermittent Fasting", color = textSec, fontSize = 13.sp)

            Spacer(Modifier.height(24.dp))

            // ── Timer lớn ──
            if (viewState.isFasting) {
                Text(
                    text = viewState.timeDisplay,
                    color = Color(0xFFFF9800),
                    fontSize = 50.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text("còn lại trong khung nhịn", color = textSec, fontSize = 14.sp)

                Spacer(Modifier.height(16.dp))

                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth().height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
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
                // Không nhịn — khuyến khích
                Text("🍽️", fontSize = 52.sp)
                Spacer(Modifier.height(8.dp))
                Text("Bạn đang trong khung ăn", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Hãy ăn uống lành mạnh và đủ chất!", color = textSec, fontSize = 13.sp)
                Spacer(Modifier.height(24.dp))
            }

            Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(vertical = 8.dp).background(textSec.copy(alpha = 0.15f)))

            // ── Chọn chế độ ──
            Text(
                text = "Chế độ nhịn ăn",
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FastingModes.forEachIndexed { idx, (label, hours) ->
                    val selected = config.modeIndex == idx
                    val eatingHours = 24 - hours
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) accentBlue else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onConfigChange(config.copy(modeIndex = idx)) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "nhịn ${hours}h",
                                color = if (selected) Color.White.copy(alpha = 0.8f) else textSec,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "ăn ${eatingHours}h",
                                color = if (selected) Color.White.copy(alpha = 0.6f) else textSec.copy(alpha = 0.7f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // ── Nút Bắt đầu / Kết thúc ──
            Button(
                onClick = {
                    if (config.isFasting) {
                        // Lưu session vào DB trước khi kết thúc
                        val now = System.currentTimeMillis()
                        val elapsedSec = (now - config.startTimeMillis) / 1000
                        val mode = FastingModes[config.modeIndex]
                        val totalGoalSec = mode.second * 3600L
                        val completed = elapsedSec >= totalGoalSec
                        val session = FastingSession(
                            startTime = config.startTimeMillis,
                            endTime = now,
                            modeLabel = mode.first,
                            fastingHours = mode.second,
                            durationSeconds = elapsedSec,
                            completed = completed
                        )
                        scope.launch {
                            dao.insertFastingSession(session)
                        }
                        // Huỷ alarm đã lên lịch
                        FastingReceiver.cancelFastingAlarms(context)
                        onConfigChange(config.copy(isFasting = false, isManualMode = false))
                    } else {
                        // Bắt đầu nhịn ăn — schedule notification
                        val now = System.currentTimeMillis()
                        val mode = FastingModes[config.modeIndex]
                        val totalFastingSec = mode.second * 3600L

                        // Reminder at 80% progress (sắp kết thúc)
                        val reminderSec = (totalFastingSec * 0.8).toLong()
                        val reminderTime = now + reminderSec * 1000
                        val remainingMin = (totalFastingSec - reminderSec) / 60
                        FastingReceiver.scheduleFastingReminder(
                            context, reminderTime, remainingMin, mode.first
                        )

                        // Complete notification at 100%
                        val completeTime = now + totalFastingSec * 1000
                        FastingReceiver.scheduleFastingComplete(
                            context, completeTime, mode.second.toLong(), mode.first
                        )

                        onConfigChange(config.copy(
                            isFasting = true,
                            startTimeMillis = now,
                            isManualMode = true
                        ))
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (config.isFasting) MaterialTheme.colorScheme.error else Color(0xFF4CAF50)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(
                    text = if (config.isFasting) "🔴 Kết thúc nhịn ăn" else "🟢 Bắt đầu nhịn ăn",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(Modifier.height(12.dp))

            // ── Thông tin thêm ──
            val mode = FastingModes[config.modeIndex]
            Text(
                text = "Nhịn ${mode.first}: ăn trong ${24-mode.second}h, nhịn trong ${mode.second}h. " +
                        "Uống đủ nước trong khung nhịn nhé!",
                color = textSec,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            // ── Dòng phân cách cho phần thống kê ──
            Spacer(Modifier.height(24.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(vertical = 4.dp).background(textSec.copy(alpha = 0.15f)))

            // ── BIỂU ĐỒ THỐNG KÊ ──
            FastingStatsChart(
                sessions  = sessions,
                period    = selectedPeriod,
                onPeriodChange = { selectedPeriod = it },
                textPrimary = textPrimary,
                textSec     = textSec,
                accentBlue  = accentBlue
            )

            // ── LỊCH SỬ CHI TIẾT ──
            Spacer(Modifier.height(16.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(vertical = 4.dp).background(textSec.copy(alpha = 0.15f)))

            FastingHistoryList(
                sessions  = sessions.sortedByDescending { it.startTime }.take(20),
                textPrimary = textPrimary,
                textSec     = textSec
            )
        }
    }
}

// ── Biểu đồ thống kê nhịn ăn ─────────────────────────────────────────────

@Composable
private fun FastingStatsChart(
    sessions  : List<FastingSession>,
    period    : Int, // 0=Tuần, 1=Tháng
    onPeriodChange: (Int) -> Unit,
    textPrimary: Color,
    textSec    : Color,
    accentBlue : Color
) {
    // Tổng hợp sessions theo ngày
    val dailyData = remember(sessions) {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        sessions.groupBy { sdf.format(Date(it.startTime)) }.mapValues { (_, daySessions) ->
            daySessions.sumOf { it.durationSeconds } / 3600.0 // tổng giờ nhịn trong ngày
        }
    }

    val totalSessions = sessions.size
    val totalHours = if (sessions.isNotEmpty()) sessions.sumOf { it.durationSeconds } / 3600.0 else 0.0
    val avgHours = if (totalSessions > 0) totalHours / totalSessions else 0.0

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))

        // Header thống kê
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFFF9800).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Text("📊", fontSize = 16.sp) }
            Spacer(Modifier.width(8.dp))
            Text("Thống kê", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))

            // Toggle Tuần / Tháng
            Row(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                listOf("Tuần", "Tháng").forEachIndexed { idx, label ->
                    val isSelected = period == idx
                    Box(
                        modifier = Modifier
                            .clickable { onPeriodChange(idx) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .background(
                                if (isSelected) accentBlue else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else textSec,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Summary cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatsMiniCard("Phiên", "$totalSessions", Color(0xFFFF9800), modifier = Modifier.weight(1f))
            StatsMiniCard("Tổng giờ", String.format("%.1f", totalHours), accentBlue, modifier = Modifier.weight(1f))
            StatsMiniCard("TB/phiên", String.format("%.1f", avgHours), Color(0xFF4CAF50), modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        // Bar chart
        if (dailyData.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📭", fontSize = 32.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Chưa có dữ liệu nhịn ăn", color = textSec, fontSize = 13.sp)
                    Text("Kết thúc phiên nhịn ăn để xem thống kê!", color = textSec.copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        } else {
            FastingBarChart(
                dailyData = dailyData,
                textPrimary = textPrimary,
                textSec = textSec,
                accentBlue = accentBlue
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatsMiniCard(
    label    : String,
    value    : String,
    color    : Color,
    textSec  : Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier : Modifier = Modifier
) {
    Card(
        colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape    = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier             = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment  = Alignment.CenterHorizontally
        ) {
            Text(
                text       = value,
                color      = color,
                fontSize   = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text     = label,
                color    = textSec,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun FastingBarChart(
    dailyData : Map<String, Double>,
    textPrimary: Color,
    textSec    : Color,
    accentBlue : Color
) {
    val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val displaySdf = SimpleDateFormat("E", Locale("vi", "VN")) // Th 2, Th 3...
    val fullSdf = SimpleDateFormat("dd/MM", Locale.getDefault())

    // Sắp xếp ngày tăng dần, lấy tối đa 7 hoặc 30 ngày
    val sortedDates = remember(dailyData) {
        dailyData.keys.sorted().takeLast(30)
    }

    val maxHours = remember(sortedDates, dailyData) {
        (sortedDates.maxOfOrNull { dailyData[it] ?: 0.0 } ?: 1.0).coerceAtLeast(1.0)
    }


    Column(modifier = Modifier.fillMaxWidth()) {
        // Y-axis label
        Text("Giờ", color = textSec, fontSize = 10.sp, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(4.dp))

        Box(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val chartW = size.width
                val chartH = size.height
                val barCount = sortedDates.size.coerceAtLeast(1)
                val barSpacing = chartW / barCount
                val barWidth = (barSpacing * 0.65f).coerceAtMost(28f)

                // Grid lines
                for (i in 0..4) {
                    val y = chartH * i / 4
                    drawLine(
                        textSec.copy(alpha = 0.1f),
                        Offset(0f, y),
                        Offset(chartW, y),
                        strokeWidth = 0.5f
                    )
                }

                // Bars
                sortedDates.forEachIndexed { idx, dateStr ->
                    val hours = dailyData[dateStr] ?: 0.0
                    val barH = (hours / maxHours * chartH * 0.85f).toFloat().coerceAtLeast(0f)
                    val x = barSpacing * idx + (barSpacing - barWidth) / 2
                    val y = chartH - barH

                    val barColor = if (hours >= 12.0) Color(0xFF4CAF50) else Color(0xFFFF9800)
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                    )

                    // (Text label on bar removed - shown via X-axis labels below)
                }
            }
        }

        // X-axis date labels
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val maxLabels = sortedDates.size.coerceAtMost(7)
            val step = (sortedDates.size / maxLabels).coerceAtLeast(1)
            sortedDates.filterIndexed { idx, _ -> idx % step == 0 }.forEach { dateStr ->
                val date = sdf.parse(dateStr) ?: Date()
                val display = if (sortedDates.size <= 8) displaySdf.format(date) else fullSdf.format(date)
                Text(
                    text = display,
                    color = textSec,
                    fontSize = if (sortedDates.size <= 8) 11.sp else 9.sp
                )
            }
        }
    }
}

// ── Danh sách lịch sử phiên nhịn ăn ──────────────────────────────────────

@Composable
private fun FastingHistoryList(
    sessions  : List<FastingSession>,
    textPrimary: Color,
    textSec    : Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Header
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
            Box(
                modifier = Modifier.fillMaxWidth().height(80.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Chưa có phiên nhịn ăn nào", color = textSec, fontSize = 13.sp)
            }
        } else {
            val dateSdf = SimpleDateFormat("dd/MM", Locale.getDefault())
            val timeSdf = SimpleDateFormat("HH:mm", Locale.getDefault())

            sessions.forEach { session ->
                val startDate = Date(session.startTime)
                val endDate = Date(session.endTime)
                val durationHours = session.durationSeconds / 3600.0
                val isCompleted = session.completed

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCompleted)
                            Color(0xFF4CAF50).copy(alpha = 0.12f)
                        else
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Icon
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isCompleted) Color(0xFF4CAF50).copy(alpha = 0.15f) else Color(0xFFFF9800).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (isCompleted) "✅" else "⏹️", fontSize = 16.sp)
                        }

                        Spacer(Modifier.width(12.dp))

                        // Info
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = session.modeLabel,
                                    color = textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${String.format("%.1f", durationHours)}h",
                                    color = if (isCompleted) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${dateSdf.format(startDate)} ${timeSdf.format(startDate)} — ${timeSdf.format(endDate)}",
                                color = textSec,
                                fontSize = 11.sp
                            )
                        }


                    }
                }
            }
        }
    }
}

// ── Helper functions ─────────────────────────────────────────────────────

private fun computeFastingViewState(config: FastingConfig): FastingViewState {
    val now = System.currentTimeMillis()
    val fastingHours = FastingModes[config.modeIndex].second
    val totalSec = fastingHours * 3600L

    if (!config.isFasting) {
        return FastingViewState(
            isFasting = false, elapsedSeconds = 0, totalSeconds = totalSec,
            progressPercent = 0f, timeDisplay = "00:00:00",
            periodLabel = "Khung ăn", icon = "🍽️",
            modeLabel = FastingModes[config.modeIndex].first
        )
    }

    val elapsedSec = (now - config.startTimeMillis) / 1000
    val remaining  = (totalSec - elapsedSec).coerceAtLeast(0)
    val progress   = (elapsedSec.toFloat() / totalSec).coerceIn(0f, 1f)

    val isFastingPeriod = elapsedSec < totalSec
    val periodLabel = if (isFastingPeriod) "Khung nhịn" else "Khung ăn"
    val icon = if (isFastingPeriod) "🥕" else "🍽️"

    val h = remaining / 3600; val m = (remaining % 3600) / 60; val s = remaining % 60
    val timeDisplay = String.format("%02d:%02d:%02d", h, m, s)

    return FastingViewState(
        isFasting = true, elapsedSeconds = elapsedSec, totalSeconds = totalSec,
        progressPercent = progress.coerceIn(0f, 1f),
        timeDisplay = timeDisplay, periodLabel = periodLabel, icon = icon,
        modeLabel = FastingModes[config.modeIndex].first
    )
}

private fun loadFastingConfig(prefs: android.content.SharedPreferences): FastingConfig {
    return FastingConfig(
        modeIndex = prefs.getInt("fasting_mode", 0),
        isFasting = prefs.getBoolean("is_fasting", false),
        startTimeMillis = prefs.getLong("fasting_start_time", 0L),
        isManualMode = prefs.getBoolean("is_manual_mode", false)
    )
}

private fun saveFastingConfig(prefs: android.content.SharedPreferences, config: FastingConfig) {
    prefs.edit().apply {
        putInt("fasting_mode", config.modeIndex)
        putBoolean("is_fasting", config.isFasting)
        putLong("fasting_start_time", config.startTimeMillis)
        putBoolean("is_manual_mode", config.isManualMode)
        apply()
    }
}

// ========================================================================
//  BIỂU ĐỒ CÂN NẶNG
// ========================================================================

@Composable
private fun WeightChartCard(
    metrics    : List<WeightMetric>,
    onClickHistory: () -> Unit = {},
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
        modifier  = Modifier.fillMaxWidth().clickable { onClickHistory() },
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
                Text("Biểu đồ", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("›", color = accentBlue, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClickHistory() })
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

    var showAddDialog by remember { mutableStateOf(false) }
    var inputAmount by remember { mutableStateOf("") }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth().clickable { onOpenDetail() },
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
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Uống nước", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("›", color = textSec, fontSize = 22.sp)
                }

                Spacer(Modifier.height(4.dp))

                Column(modifier = Modifier.fillMaxWidth(0.68f)) {
                    // Số lớn
                    Text(
                        text         = "${waterState.todayTotalMl}ml",
                        color        = textPrimary,
                        fontSize     = 38.sp,
                        fontWeight   = FontWeight.Black,
                        letterSpacing = (-0.5).sp
                    )

                    Text("$progressPct% · Còn lại ${remaining}ml", color = textSec, fontSize = 12.sp)
                }

                Spacer(Modifier.height(14.dp))

                // Quick add buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    // + circle
                    Box(
                        modifier         = Modifier.size(44.dp).clip(CircleShape).background(accentBlue).clickable { showAddDialog = true },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }

                    // 250ml
                    WaterQuickBtn(emoji = "☕", ml = 250, onClick = { onAddWater(250) }, accentBlue = accentBlue, textSec = textSec)

                    // 450ml
                    WaterQuickBtn(emoji = "🥤", ml = 450, onClick = { onAddWater(450) }, accentBlue = accentBlue, textSec = textSec)

                    // 700ml
                    WaterQuickBtn(emoji = "🥛", ml = 700, onClick = { onAddWater(700) }, accentBlue = accentBlue, textSec = textSec)
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                inputAmount = ""
            },
            title = { Text("Thêm nước uống", color = textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Nhập lượng nước (ml) bạn muốn thêm:", color = textSec, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = inputAmount,
                        onValueChange = { newValue ->
                            if (newValue.all { it.isDigit() }) {
                                inputAmount = newValue
                            }
                        },
                        label = { Text("Lượng nước (ml)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = inputAmount.toIntOrNull()
                        if (amount != null && amount > 0) {
                            onAddWater(amount)
                        }
                        showAddDialog = false
                        inputAmount = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentBlue)
                ) {
                    Text("Thêm", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        inputAmount = ""
                    }
                ) {
                    Text("Hủy", color = textSec)
                }
            }
        )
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
//  HOẠT ĐỘNG
// ========================================================================

@Composable
private fun ActivityCard(
    viewModel: FitViewModel,
    onOpen: () -> Unit,
    cardBg: Color,
    textPrimary: Color,
    textSec: Color,
    accentGreen: Color = Color(0xFF4CAF50)
) {
    val todaySteps by viewModel.todaySteps.observeAsState(0L)
    val stepsCalories by viewModel.stepsCalories.observeAsState(0)
    val stepsDistance by viewModel.stepsDistance.observeAsState(0.0)
    val currentUser by viewModel.currentUser.observeAsState()
    val dailyStepGoal = currentUser?.dailyStepGoal ?: 10000

    val progress = (todaySteps.toFloat() / dailyStepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth().clickable { onOpen() },
        elevation = CardDefaults.cardElevation(defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🚶 Hoạt động hôm nay", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text         = com.example.fitlocket.util.formatNumber(todaySteps),
                    color        = accentGreen,
                    fontSize     = 36.sp,
                    fontWeight   = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                Text("/ ${com.example.fitlocket.util.formatNumber(dailyStepGoal.toLong())} bước", color = textSec, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 5.dp, start = 4.dp))
            }

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accentGreen.copy(alpha = 0.15f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accentGreen)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔥", fontSize = 14.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$stepsCalories Cal",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📍", fontSize = 14.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$stepsDistance km",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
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


