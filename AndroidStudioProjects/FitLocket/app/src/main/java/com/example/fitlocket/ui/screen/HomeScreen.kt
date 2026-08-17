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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.fitlocket.ui.screen.home.ActivityCard
import com.example.fitlocket.ui.screen.home.ActivityOnlyScreen
import com.example.fitlocket.ui.screen.home.CalorieCard
import com.example.fitlocket.ui.screen.home.FastingCard
import com.example.fitlocket.ui.screen.home.GoalCard
import com.example.fitlocket.ui.screen.home.UserSwitcherBottomSheet
import com.example.fitlocket.ui.screen.home.WaterCard
import com.example.fitlocket.ui.screen.home.WaterOnlyScreen
import com.example.fitlocket.ui.util.isTabletOrLandscape
import com.example.fitlocket.ui.screen.home.WeightCard
import com.example.fitlocket.ui.screen.home.WeightChartCard
import com.example.fitlocket.ui.components.SkeletonHomeScreen
import com.example.fitlocket.util.HapticUtils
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
    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()

    val currentUser   = fitUiState.currentUser ?: fitUiState.allUsers.firstOrNull()
    val allUsers      = fitUiState.allUsers
    val scaleData     = fitUiState.currentScaleData
    // ★ BLE FIX: bleStatus KHÔNG còn được observe ở đây.
    // Trước đây: val bleStatus by viewModel.bleStatus.observeAsState()
    // Điều này khiến TOÀN BỘ HomeScreen recompose mỗi khi BLE thay đổi
    // (SCANNING→FOUND→CONNECTING→CONNECTED→MEASURING...).
    // Bây giờ bleStatus chỉ được observe trong ScaleScreen — nơi thực sự cần nó.
    val weightMetrics = fitUiState.weightMetrics
    val tourVisible    = fitUiState.showAppTour
    val tourStep       = fitUiState.tourStep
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

            if (currentUser == null && fitUiState.isLoading) {
                SkeletonHomeScreen()
            } else if (currentUser != null) {
            // ── SCROLLABLE CONTENT ──────────────────────────────────────
            val isTablet = isTabletOrLandscape()

            if (isTablet) {
                // Tablet: 2-column grid layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 24.dp)
                        .padding(top = 14.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Row 1: Weight + Fasting (full width)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (showWeight) {
                            AnimatedVisibility(visible = !showScale, modifier = Modifier.weight(1f)) {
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
                        if (showFasting) {
                            FastingCard(cardBg = cardBg, textPrimary = textPrimary, textSec = textSec, modifier = Modifier.weight(1f))
                        }
                    }

                    // Row 2: Chart + Goal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (showWeight && weightMetrics.size >= 2) {
                            WeightChartCard(
                                metrics     = weightMetrics.sortedBy { it.timestamp },
                                onClickHistory = { showChartDetail = true },
                                cardBg      = cardBg,
                                textPrimary = textPrimary,
                                textSec     = textSec,
                                accentBlue  = accentBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (showWeight) {
                            GoalCard(
                                goals       = weightGoals,
                                currentWeight = currentUser?.lastWeight,
                                onSetGoal   = { showGoals = true },
                                cardBg      = cardBg,
                                textPrimary = textPrimary,
                                textSec     = textSec,
                                accentBlue  = accentBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Row 3: Activity + Water
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (showSteps) {
                            ActivityCard(
                                viewModel = viewModel,
                                onOpen = { showActivity = true },
                                cardBg = cardBg,
                                textPrimary = textPrimary,
                                textSec = textSec,
                                modifier = Modifier.weight(1f)
                            )
                        }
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
                                accentBlue  = accentBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Row 4: Calorie (full width)
                    if (showCalories) {
                        CalorieCard(
                            viewModel   = viewModel,
                            onOpen      = { showCalorie = true },
                            cardBg      = cardBg,
                            textPrimary = textPrimary,
                            textSec     = textSec
                        )
                    }
                }
            } else {
                // Phone: single column layout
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
            }

            } // end isLoading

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
                        ScaleScreen(
                            viewModel = viewModel,
                            onClose = {
                                showScale = false
                                if (tourVisible == true && tourStep == 1) {
                                    viewModel.nextTourStep()
                                }
                            }
                        )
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
                val stepsCalories = fitUiState.stepsCalories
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
            GameTourOverlay(
                visible = tourVisible == true && tourStep == 1 && !showScale,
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


// ========================================================================
//  WEIGHT HISTORY SCREEN
// ========================================================================
// ── Nút đóng overlay dùng chung ─────────────────────────────────────────────────
@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick  = onClick,
        modifier = modifier.padding(8.dp).statusBarsPadding().size(40.dp)
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Quảy lại",
            tint = MaterialTheme.colorScheme.onBackground
        )
    }
}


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
                        contentDescription = "Quảy lại",
                        tint = MaterialTheme.colorScheme.onSurface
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
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Sync/Refresh icon
                IconButton(onClick = {
                    viewModel?.loadStepsData()
                    android.widget.Toast.makeText(context, "Đã cập nhật dữ liệu", android.widget.Toast.LENGTH_SHORT).show()
                }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Cập nhật dữ liệu",
                        tint = MaterialTheme.colorScheme.onSurface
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
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Khoảng thời gian trước",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Date Label
                Text(
                    text = dateRangeStr,
                    color = MaterialTheme.colorScheme.onSurface,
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
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Khoảng thời gian sau",
                            tint = MaterialTheme.colorScheme.onSurface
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Lightbulb icon
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Icon(
                                imageVector = Icons.Default.Info,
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
                                // Capture colors before entering DrawScope (cannot call @Composable inside Canvas)
                                val surfaceColor = MaterialTheme.colorScheme.surface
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
                                                                color = surfaceColor,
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
                                                    .background(surfaceColor.copy(alpha = 0.85f))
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                    color = MaterialTheme.colorScheme.onSurface,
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
                                        color = if (changeVal == 0.0) MaterialTheme.colorScheme.onSurface else arrowColor,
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
                                    color = MaterialTheme.colorScheme.onSurface,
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
                                    color = MaterialTheme.colorScheme.onSurface,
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
                color = MaterialTheme.colorScheme.surface,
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
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Chọn tháng",
                            tint = textPrimary
                        )
                    }
                    // Delete icon
                    IconButton(onClick = { /* TODO: batch delete */ }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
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
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Cài đặt",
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
                                    contentDescription = if (isExpanded) "Thu gọn tháng $month" else "Mở rộng tháng $month",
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
