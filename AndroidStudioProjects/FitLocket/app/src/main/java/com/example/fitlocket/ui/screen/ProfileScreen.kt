package com.example.fitlocket.ui.screen

import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WorkoutSession
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.notifications.ReminderScheduler
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.theme.AvatarColors
import com.example.fitlocket.widget.WidgetConfig
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale



/** Các màn hình con trong Hồ sơ. */
private enum class ProfileTab { MAIN, FAMILY, EDIT_INFO, HEATMAP, HEALTH_CONNECT, REPORT, GOALS, WIDGET }

// ========================================================================
//  PROFILE SCREEN — Container chính
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(viewModel: FitViewModel = viewModel()) {
    val currentUser by viewModel.currentUser.observeAsState()
    val allUsers by viewModel.allUsers.observeAsState(emptyList())
    val adminUser = remember(currentUser, allUsers) {
        currentUser ?: allUsers.firstOrNull()
    }

    var currentTab by remember { mutableStateOf(ProfileTab.MAIN) }

    // Shared states cho dialogs
    var showAvatarPickerDialog by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var showMemberSheet by remember { mutableStateOf(false) }
    var memberMenuUser by remember { mutableStateOf<User?>(null) }
    var userToDelete by remember { mutableStateOf<User?>(null) }
    var avatarPath by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current

    // ─── Workout Reminder State ───
    var showReminderDialog by remember { mutableStateOf(false) }
    var reminderEnabled by remember { mutableStateOf(ReminderScheduler.isReminderEnabled(context)) }
    var reminderHour by remember { mutableIntStateOf(20) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    // Khởi tạo giá trị giờ đã lưu
    LaunchedEffect(Unit) {
        val (h, m) = ReminderScheduler.getReminderTime(context)
        reminderHour = h
        reminderMinute = m
    }

    // Gallery + Camera launchers
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { avatarPath = saveAvatarToStorage(context, it) }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && cameraUri != null) {
            avatarPath = saveAvatarToStorage(context, cameraUri!!)
        }
    }

    // ─── DIALOG CHỌN ẢNH ───
    if (showAvatarPickerDialog) {
        AlertDialog(
            onDismissRequest = { showAvatarPickerDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Chọn ảnh đại diện", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            showAvatarPickerDialog = false
                            val photoFile = File(context.cacheDir, "camera_avatars/avatar_${System.currentTimeMillis()}.jpg")
                            photoFile.parentFile?.mkdirs()
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                            cameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("📷 Chụp ảnh", color = Color.White, fontSize = 16.sp) }
                    TextButton(
                        onClick = {
                            showAvatarPickerDialog = false
                            galleryLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("🖼️ Chọn từ thư viện", color = Color.White, fontSize = 16.sp) }
                }
            },
            confirmButton = {}
        )
    }

    // ─── DIALOG MENU THÀNH VIÊN ───
    memberMenuUser?.let { user ->
        AlertDialog(
            onDismissRequest = { memberMenuUser = null },
            containerColor = Color(0xFF1E1E1E),
            title = { Text(user.name, color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Bạn muốn thực hiện hành động nào?", color = Color.Gray) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.selectUser(user.id)
                    memberMenuUser = null
                    currentTab = ProfileTab.EDIT_INFO
                }) { Text("✏️ Chỉnh sửa", color = Color(0xFF0288D1), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    memberMenuUser = null
                    userToDelete = user
                }) { Text("🗑️ Xoá", color = Color(0xFFF44336), fontWeight = FontWeight.Bold) }
            }
        )
    }

    // ─── DIALOG XÁC NHẬN XOÁ ───
    userToDelete?.let { user ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Xoá tài khoản?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Tất cả dữ liệu cân và ảnh của \"${user.name}\" sẽ bị xoá vĩnh viễn.", color = Color.Gray) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteUser(user)
                    userToDelete = null
                }) { Text("Xoá", color = Color(0xFFF44336), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) { Text("Giữ lại", color = Color.White) }
            }
        )
    }

    // ─── BOTTOM SHEET THÊM THÀNH VIÊN ───
    if (showMemberSheet) {
        AddMemberBottomSheet(
            onDismiss = { showMemberSheet = false },
            onSave = { name, height, age, gender, goal, avatar, neckCm, waistCm, hipCm ->
                viewModel.addNewMember(name, height, age, gender, goal, avatar, neckCm, waistCm, hipCm)
                showMemberSheet = false
            }
        )
    }

    // ─── DIALOG CÀI ĐẶT NHẮC NHỞ ───
    if (showReminderDialog) {
        ReminderSettingsDialog(
            enabled = reminderEnabled,
            hour = reminderHour,
            minute = reminderMinute,
            onToggle = { enabled ->
                reminderEnabled = enabled
                if (enabled) {
                    NotificationHelper.createNotificationChannel(context)
                    ReminderScheduler.scheduleDailyReminder(context, reminderHour, reminderMinute)
                } else {
                    ReminderScheduler.cancelDailyReminder(context)
                }
            },
            onTimeChange = { h, m ->
                reminderHour = h
                reminderMinute = m
                if (reminderEnabled) {
                    ReminderScheduler.scheduleDailyReminder(context, h, m)
                }
            },
            onDismiss = { showReminderDialog = false }
        )
    }

    // ─── Health Connect Permission Launcher ───
    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = viewModel.healthSyncManager.getPermissionIntentContract()
    ) { _ ->
        viewModel.onHealthPermissionsResult()
    }

    // ─── NỘI DUNG CHÍNH ───
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (currentTab) {
            ProfileTab.MAIN -> ProfileMainScreen(
                adminUser = adminUser,
                allUsers = allUsers,
                onEditInfoClick = { currentTab = ProfileTab.EDIT_INFO },
                onFamilyClick = { currentTab = ProfileTab.FAMILY },
                onNotificationClick = { showReminderDialog = true },
                onHeatmapClick = { currentTab = ProfileTab.HEATMAP },
                onHealthConnectClick = { currentTab = ProfileTab.HEALTH_CONNECT },
                onGoalsClick = { currentTab = ProfileTab.GOALS },
                onWidgetClick = { currentTab = ProfileTab.WIDGET },
                onReportClick = { currentTab = ProfileTab.REPORT },
                viewModel = viewModel
            )

            ProfileTab.FAMILY -> FamilyMembersScreen(
                members = allUsers.filter { it.id != adminUser?.id },  // Không hiển thị Admin
                onBack = { currentTab = ProfileTab.MAIN },
                onAddMember = { showMemberSheet = true },
                onEditMember = { user ->
                    viewModel.selectUser(user.id)
                    currentTab = ProfileTab.EDIT_INFO
                },
                onDeleteRequest = { memberMenuUser = it }
            )

            ProfileTab.EDIT_INFO -> EditInfoScreen(
                user = adminUser,
                onBack = { currentTab = ProfileTab.MAIN },
                onAvatarClick = { showAvatarPickerDialog = true },
                avatarPath = avatarPath,
                onAvatarPathChange = { avatarPath = it },
                viewModel = viewModel
            )

            ProfileTab.HEATMAP -> WorkoutHeatmapScreen(
                sessions = viewModel.workoutSessions.observeAsState(emptyList()).value,
                adminUser = adminUser,
                onBack = { currentTab = ProfileTab.MAIN }
            )

            ProfileTab.HEALTH_CONNECT -> HealthConnectSettingsScreen(
                viewModel = viewModel,
                onBack = { currentTab = ProfileTab.MAIN },
                onRequestPermissions = {
                    healthPermissionLauncher.launch(viewModel.getHealthPermissionsToRequest())
                }
            )

            ProfileTab.GOALS -> GoalsScreen(
                viewModel = viewModel,
                currentUser = adminUser,
                onBack = { currentTab = ProfileTab.MAIN }
            )

            ProfileTab.WIDGET -> WidgetConfigScreen(
                context = context,
                onBack = { currentTab = ProfileTab.MAIN }
            )

            ProfileTab.REPORT -> ReportScreen(
                onBack = { currentTab = ProfileTab.MAIN }
            )
        }
    }
}

// ========================================================================
//  MÀN HÌNH 1: HỒ SƠ CHÍNH (ProfileMainScreen)
// ========================================================================

@Composable
private fun ProfileMainScreen(
    adminUser: User?,
    allUsers: List<User>,
    onEditInfoClick: () -> Unit,
    onFamilyClick: () -> Unit,
    onNotificationClick: () -> Unit,
    onHeatmapClick: () -> Unit = {},            onGoalsClick: () -> Unit = {},
            onWidgetClick: () -> Unit = {},
            onReportClick: () -> Unit = {},
    onHealthConnectClick: () -> Unit = {},
    viewModel: FitViewModel? = null
) {
    val context = LocalContext.current
    val daysSinceRegistration = remember(adminUser) {
        adminUser?.let {
            val days = ((System.currentTimeMillis() / 86400000) - (it.id * 7L)).coerceAtLeast(1)
            "$days ngày"
        } ?: "0 ngày"
    }

    // ─── Workout Reminder ───
    var hasWorkedOutToday by remember { mutableStateOf(true) }
    var reminderLoaded by remember { mutableStateOf(false) }
    val vm = viewModel
    LaunchedEffect(adminUser?.id) {
        if (vm != null) {
            vm.checkWorkoutToday { done ->
                hasWorkedOutToday = done
                reminderLoaded = true
            }
        } else {
            reminderLoaded = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
    ) {
        // ===== PHẦN HEADER =====
        ProfileHeader(
            userName = adminUser?.name ?: "Bạn",
            daysLabel = daysSinceRegistration,
            userId = adminUser?.id ?: 0,
            avatarPath = adminUser?.avatar,
            avatarBgColor = if (adminUser != null) {
                AvatarColors[(adminUser.id - 1).coerceIn(0, AvatarColors.lastIndex)]
            } else Color(0xFF0288D1),
            onAvatarClick = {}
        )

        Spacer(Modifier.height(24.dp))

        // ===== WORKOUT REMINDER BANNER =====
        if (reminderLoaded && !hasWorkedOutToday) {
            WorkoutReminderBanner(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp)
            )
            Spacer(Modifier.height(12.dp))
        }

        // ===== DANH SÁCH MENU =====
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column {
                MenuItemRow(
                    icon = Icons.Default.Person,
                    title = "Thông tin của tôi",
                    subtitle = adminUser?.let { "${it.actualAge} tuổi · ${it.height.toInt()} cm" } ?: "",
                    onClick = onEditInfoClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.Groups,
                    title = "Thành viên gia đình",
                    subtitle = "${allUsers.count { it.id != adminUser?.id }} thành viên",
                    onClick = onFamilyClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.Notifications,
                    title = "Nhắc nhở thông báo",
                    subtitle = "",
                    onClick = onNotificationClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.BarChart,
                    title = "Biểu đồ chăm chỉ tập",
                    subtitle = "",
                    onClick = onHeatmapClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.Favorite,
                    title = "Đồng bộ sức khoẻ",
                    subtitle = "Kết nối Samsung Health, Google Fit",
                    onClick = onHealthConnectClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.TrackChanges,
                    title = "Mục tiêu cá nhân",
                    subtitle = "Đặt mục tiêu bước chân, nước uống, cân nặng",
                    onClick = onGoalsClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.Assessment,
                    title = "Báo cáo tháng",
                    subtitle = "Biểu đồ và thống kê sức khoẻ hàng tháng",
                    onClick = onReportClick
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = Color(0xFFF0F0F0)
                )
                MenuItemRow(
                    icon = Icons.Default.Widgets,
                    title = "Widget màn hình chính",
                    subtitle = "Tuỳ chỉnh chỉ số hiển thị trên widget",
                    onClick = onWidgetClick
                )
            }
        }

        // ===== STATS CARDS =====
        if (adminUser != null) {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    icon = "⚖️",
                    label = "Cân nặng",
                    value = adminUser.lastWeight?.let { "${String.format("%.1f", it)} kg" } ?: "---",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = "🎯",
                    label = "Mục tiêu",
                    value = adminUser.goal.take(20),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

// ========================================================================
//  WORKOUT HEATMAP — Biểu đồ chăm chỉ tập
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutHeatmapScreen(
    sessions: List<WorkoutSession>,
    adminUser: User?,
    onBack: () -> Unit
) {
    // ─── Tính dữ liệu heatmap ───
    val today = remember { LocalDate.now() }
    val startDate = remember { today.minusDays(167) } // ~24 tuần = 168 ngày
    val weeksCount = remember { 24 } // hiển thị 24 tuần

    // Map ngày -> số buổi tập
    val workoutDayCount = remember(sessions, adminUser) {
        val map = mutableMapOf<LocalDate, Int>()
        val adminId = adminUser?.id ?: return@remember map
        sessions
            .filter { it.userId == adminId }
            .forEach { session ->
                val date = Instant.ofEpochMilli(session.timestamp)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                map[date] = (map[date] ?: 0) + 1
            }
        map
    }

    // Stats
    val totalWorkouts = remember(sessions, adminUser) {
        sessions.count { it.userId == adminUser?.id }
    }
    val totalXp = remember(sessions, adminUser) {
        sessions.filter { it.userId == adminUser?.id }.sumOf { it.xpEarned }
    }
    val totalMinutes = remember(sessions, adminUser) {
        sessions.filter { it.userId == adminUser?.id }.sumOf { it.durationSeconds } / 60
    }
    val currentStreak = remember(workoutDayCount, today) {
        var streak = 0
        var day = today
        while (workoutDayCount[day] != null && workoutDayCount[day]!! > 0) {
            streak++
            day = day.minusDays(1)
        }
        streak
    }
    val bestStreak = remember(workoutDayCount) {
        if (workoutDayCount.isEmpty()) 0
        else {
            val sortedDates = workoutDayCount.keys.sorted()
            var best = 0
            var current = 1
            for (i in 1 until sortedDates.size) {
                if (sortedDates[i].minusDays(1) == sortedDates[i - 1]) {
                    current++
                } else {
                    best = maxOf(best, current)
                    current = 1
                }
            }
            maxOf(best, current)
        }
    }

    // ─── Tuần hiện tại bắt đầu từ thứ 2 ───
    val mondayOfThisWeek = remember(today) {
        today.with(java.time.DayOfWeek.MONDAY)
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5))) {
        // ─── TOP APP BAR ───
        TopAppBar(
            title = { Text("Biểu đồ chăm chỉ tập", fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color(0xFF1A1A1A))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // ─── STATS CARDS ───
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeatmapStatCard(
                    icon = "🏋️",
                    label = "Tổng buổi",
                    value = "$totalWorkouts",
                    color = Color(0xFF0288D1),
                    modifier = Modifier.weight(1f)
                )
                // Streak card — hiện tại + tốt nhất
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🔥", fontSize = 18.sp)
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "$currentStreak",
                            color = Color(0xFFFF9800),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hiện tại",
                            color = Color(0xFF999999),
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            color = Color(0xFFF0F0F0)
                        )
                        Text(
                            text = "🏆 $bestStreak",
                            color = Color(0xFFFF9800),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tốt nhất",
                            color = Color(0xFF999999),
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                    }
                }
                HeatmapStatCard(
                    icon = "⭐",
                    label = "XP",
                    value = "$totalXp",
                    color = Color(0xFF4CAF50),
                    modifier = Modifier.weight(1f)
                )
                HeatmapStatCard(
                    icon = "⏱️",
                    label = "Tổng TG",
                    value = "${totalMinutes}p",
                    color = Color(0xFF9C27B0),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(20.dp))

            // ─── HEATMAP GRID ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Lịch sử tập luyện",
                        color = Color(0xFF1A1A1A),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${startDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))} - ${today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}",
                        color = Color(0xFF999999),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(16.dp))

                    // Heatmap grid
                    val dayNames = listOf("T2", "T4", "T6", "CN")

                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Day labels column
                        Column(
                            modifier = Modifier.width(26.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            dayNames.forEachIndexed { _, name ->
                                Text(
                                    text = name,
                                    color = Color(0xFF999999),
                                    fontSize = 9.sp,
                                    modifier = Modifier.height(12.dp).padding(top = 1.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        // Grid columns (weeks)
                        Column(modifier = Modifier.weight(1f)) {
                            // Month labels row
                            Row(
                                modifier = Modifier.fillMaxWidth().height(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                var lastMonth = ""
                                // Estimate cell width: 7 columns per week, 12dp each + 2dp gap
                                for (week in 0 until weeksCount) {
                                    val weekStart = mondayOfThisWeek.minusWeeks((weeksCount - 1 - week).toLong())
                                    val monthName = weekStart.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale("vi"))
                                    if (monthName != lastMonth) {
                                        Text(
                                            text = monthName.take(3),
                                            color = Color(0xFF999999),
                                            fontSize = 9.sp,
                                            modifier = Modifier.width(12.dp)
                                        )
                                        lastMonth = monthName
                                    } else {
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    Spacer(Modifier.width(2.dp))
                                }
                            }

                            Spacer(Modifier.height(2.dp))

                            // 7 rows (Mon-Sun)
                            for (dayOfWeek in 1..7) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    for (week in 0 until weeksCount) {
                                        val date = mondayOfThisWeek
                                            .minusWeeks((weeksCount - 1 - week).toLong())
                                            .plusDays((dayOfWeek - 1).toLong())
                                        val count = workoutDayCount[date] ?: 0
                                        val isFuture = date.isAfter(today)

                                        HeatmapCell(
                                            count = count,
                                            isFuture = isFuture,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ít", color = Color(0xFF999999), fontSize = 10.sp)
                        Spacer(Modifier.width(4.dp))
                        HeatmapCell(count = 0, isFuture = false, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(2.dp))
                        HeatmapCell(count = 1, isFuture = false, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(2.dp))
                        HeatmapCell(count = 2, isFuture = false, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(2.dp))
                        HeatmapCell(count = 3, isFuture = false, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(2.dp))
                        HeatmapCell(count = 5, isFuture = false, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nhiều", color = Color(0xFF999999), fontSize = 10.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ─── MONTHLY BREAKDOWN ───
            val monthlyData = remember(sessions, adminUser, today) {
                val adminId = adminUser?.id ?: return@remember emptyList()
                val sessionsByMonth = sessions
                    .filter { it.userId == adminId }
                    .groupBy {
                        val date = Instant.ofEpochMilli(it.timestamp)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        date.year to date.monthValue
                    }
                // Last 6 months
                (0 until 6).map { monthsAgo ->
                    val monthDate = today.minusMonths(monthsAgo.toLong())
                    val key = monthDate.year to monthDate.monthValue
                    val monthSessions = sessionsByMonth[key] ?: emptyList()
                    val monthName = monthDate.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale("vi"))
                    Triple(monthName, monthSessions.size, monthSessions.sumOf { it.xpEarned })
                }.reversed()
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Chi tiết theo tháng", color = Color(0xFF1A1A1A), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    monthlyData.forEach { (month, count, xp) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = month,
                                color = Color(0xFF1A1A1A),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(48.dp)
                            )
                            // Bar
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFE3F2FD))
                            ) {
                                val maxCount = monthlyData.maxOf { it.second }.coerceAtLeast(1)
                                val fraction = count.toFloat() / maxCount
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fraction)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF0288D1))
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "$count buổi",
                                color = Color(0xFF0288D1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(56.dp)
                            )
                            Text(
                                text = "+$xp XP",
                                color = Color(0xFF4CAF50),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun HeatmapStatCard(
    icon: String,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(icon, fontSize = 18.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                color = color,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = Color(0xFF999999),
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HeatmapCell(
    count: Int,
    isFuture: Boolean,
    modifier: Modifier = Modifier
) {
    val color = when {
        isFuture -> Color(0xFFF5F5F5)
        count == 0 -> Color(0xFFEBEDF0)
        count == 1 -> Color(0xFFC6E48B)
        count == 2 -> Color(0xFF7BC96F)
        count == 3 -> Color(0xFF239A3B)
        else -> Color(0xFF196127)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

// ========================================================================
//  WORKOUT REMINDER BANNER
// ========================================================================

@Composable
private fun WorkoutReminderBanner(modifier: Modifier = Modifier) {
    val pulseAlpha = rememberInfiniteTransition(label = "reminderPulse").animateFloat(
        initialValue = 0.7f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulse"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF9800).copy(alpha = 0.2f))
                    .alpha(pulseAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                Text("🏋️", fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bạn chưa tập hôm nay!",
                    color = Color(0xFFE65100),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Dành 15 phút để vận động nhé 💪",
                    color = Color(0xFFBF360C).copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color(0xFFFF9800),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ========================================================================
//  PROFILE HEADER
// ========================================================================

@Composable
private fun ProfileHeader(
    userName: String,
    daysLabel: String,
    userId: Int,
    avatarPath: String?,
    avatarBgColor: Color,
    onAvatarClick: () -> Unit
) {
    Surface(
        color = Color.White,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Bên trái: lời chào + thông tin
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Xin chào,",
                    color = Color(0xFF888888),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = userName,
                    color = Color(0xFF1A1A1A),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$daysLabel đồng hành · ID: $userId",
                    color = Color(0xFFAAAAAA),
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.width(16.dp))

            // Bên phải: ảnh đại diện
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(avatarBgColor)
                    .clickable { onAvatarClick() },
                contentAlignment = Alignment.Center
            ) {
                if (avatarPath != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(File(avatarPath))
                            .crossfade(true)
                            .build(),
                        contentDescription = "Avatar",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = userName.first().uppercase(),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

// ========================================================================
//  MENU ITEM ROW
// ========================================================================

@Composable
private fun MenuItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF0288D1),
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFF1A1A1A),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFF999999),
                    fontSize = 12.sp
                )
            }
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFCCCCCC),
            modifier = Modifier.size(20.dp)
        )
    }
}

// ========================================================================
//  STAT CARD
// ========================================================================

@Composable
private fun StatCard(
    icon: String,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, color = Color(0xFF999999), fontSize = 11.sp)
                Spacer(Modifier.height(2.dp))
                Text(value, color = Color(0xFF1A1A1A), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ========================================================================
//  MÀN HÌNH 2: QUẢN LÝ THÀNH VIÊN GIA ĐÌNH (FamilyMembersScreen)
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FamilyMembersScreen(
    members: List<User>,
    onBack: () -> Unit,
    onAddMember: () -> Unit,
    onEditMember: (User) -> Unit,
    onDeleteRequest: (User) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5))) {
        // ─── TOP APP BAR ───
        TopAppBar(
            title = { Text("Thành viên gia đình", fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color(0xFF1A1A1A))
                }
            },
            actions = {
                FilledIconButton(
                    onClick = onAddMember,
                    modifier = Modifier.size(36.dp).padding(end = 8.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF0288D1),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Add, "Thêm thành viên", modifier = Modifier.size(20.dp))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )

        // ─── GRID THÀNH VIÊN ───
        if (members.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("👨‍👩‍👧‍👦", fontSize = 56.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Chưa có thành viên", color = Color(0xFF999999), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Thêm thành viên để theo dõi sức khỏe cả nhà", color = Color(0xFFCCCCCC), fontSize = 13.sp)
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onAddMember,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Thêm thành viên", fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(members, key = { it.id }) { member ->
                    MemberCard(
                        member = member,
                        onEdit = { onEditMember(member) },
                        onDelete = { onDeleteRequest(member) },
                        onViewChart = {
                            onEditMember(member)  // Mở lịch sử cân của member này
                        }
                    )
                }
            }

            // ─── FOOTER ───
            Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "👨‍👩‍👧‍👦 Tối đa 8 thành viên. Mỗi thành viên có hồ sơ và lịch sử cân riêng.",
                    color = Color(0xFFAAAAAA),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ========================================================================
//  MEMBER CARD
// ========================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemberCard(
    member: User,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewChart: () -> Unit = onEdit
) {
    val bgColor = if (member.gender == "NU") Color(0xFFFCE4EC) else Color(0xFFE3F2FD)
    val avatarColor = if (member.gender == "NU") Color(0xFFE91E63) else Color(0xFF0288D1)
    val avatarTextColor = Color.White

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onEdit,
                onLongClick = onDelete
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center
            ) {
                if (member.avatar != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(File(member.avatar))
                            .crossfade(true)
                            .build(),
                        contentDescription = member.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = member.name.first().uppercase(),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = avatarTextColor
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Tên
            Text(
                text = member.name,
                color = Color(0xFF1A1A1A),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(2.dp))

            // Tuổi · Chiều cao
            Text(
                text = "${member.actualAge} tuổi · ${member.height.toInt()} cm",
                color = Color(0xFF888888),
                fontSize = 12.sp
            )

            Spacer(Modifier.height(12.dp))

            // 2 nút: Biểu đồ + Chỉnh sửa
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Nút Biểu đồ (xem lịch sử)
                OutlinedButton(
                    onClick = onViewChart,
                    modifier = Modifier.weight(1f).height(32.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF9800)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF9800).copy(alpha = 0.4f)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("📊", fontSize = 12.sp)
                }
                // Nút Chỉnh sửa
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(32.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0288D1)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0288D1).copy(alpha = 0.4f)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("✏️", fontSize = 12.sp)
                }
            }
        }
    }
}

// ========================================================================
//  MÀN HÌNH 3: CHI TIẾT THÔNG TIN (EditInfoScreen)
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun EditInfoScreen(
    user: User?,
    onBack: () -> Unit,
    onAvatarClick: () -> Unit,
    avatarPath: String?,
    onAvatarPathChange: (String?) -> Unit,
    viewModel: FitViewModel
) {
    val context = LocalContext.current

    // Form state
    var name by remember(user) { mutableStateOf(user?.name ?: "") }
    var height by remember(user) { mutableStateOf(user?.height?.toString() ?: "") }
    var age by remember(user) { mutableStateOf(user?.actualAge?.toString() ?: "") }
    var isMale by remember(user) { mutableStateOf(user?.gender != "NU") }
    var goal by remember(user) { mutableStateOf(user?.goal ?: "") }
    var currentAvatarPath by remember(user) { mutableStateOf(user?.avatar) }
    var neckCm by remember(user) { mutableStateOf(user?.neckCircumference?.toString() ?: "") }
    var waistCm by remember(user) { mutableStateOf(user?.waistCircumference?.toString() ?: "") }
    var hipCm by remember(user) { mutableStateOf(user?.hipCircumference?.toString() ?: "") }
    var savedSuccess by remember { mutableStateOf(false) }

    // Gallery + Camera for avatar in edit screen
    var showAvatarPicker by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val path = saveAvatarToStorage(context, it)
            onAvatarPathChange(path)
            currentAvatarPath = path
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && cameraUri != null) {
            val path = saveAvatarToStorage(context, cameraUri!!)
            onAvatarPathChange(path)
            currentAvatarPath = path
        }
    }

    val sdf = remember { java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()) }
    val birthDateString = remember(user) {
        if (user != null) {
            try {
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.YEAR, -user.actualAge)
                sdf.format(cal.time)
            } catch (_: Exception) { "Chưa đặt" }
        } else "Chưa đặt"
    }

    // Dialog chọn ảnh
    if (showAvatarPicker) {
        AlertDialog(
            onDismissRequest = { showAvatarPicker = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Chọn ảnh đại diện", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            showAvatarPicker = false
                            val photoFile = File(context.cacheDir, "camera_avatars/avatar_${System.currentTimeMillis()}.jpg")
                            photoFile.parentFile?.mkdirs()
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                            cameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("📷 Chụp ảnh", color = Color.White, fontSize = 16.sp) }
                    TextButton(
                        onClick = {
                            showAvatarPicker = false
                            galleryLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("🖼️ Chọn từ thư viện", color = Color.White, fontSize = 16.sp) }
                }
            },
            confirmButton = {}
        )
    }

    val actualAvatarPath = avatarPath ?: currentAvatarPath

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5))) {
        // ─── TOP APP BAR ───
        TopAppBar(
            title = { Text("Thông tin của tôi", fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color(0xFF1A1A1A))
                }
            },
            actions = {},
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )

        // ─── FORM ───
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Card thông tin
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Avatar row
                    InfoFieldRow(
                        label = "Hình đại diện",
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (user?.gender == "NU") Color(0xFFE91E63) else Color(0xFF0288D1)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (actualAvatarPath != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(File(actualAvatarPath))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Avatar",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        text = user?.name?.first()?.uppercase() ?: "?",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        },
                        onClick = { showAvatarPicker = true }
                    )
                    if (actualAvatarPath != null) {
                        TextButton(
                            onClick = {
                                onAvatarPathChange(null)
                                currentAvatarPath = null
                            },
                            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                        ) { Text("Xoá ảnh", color = Color(0xFFF44336), fontSize = 12.sp) }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Tên
                    InfoFieldRow(
                        label = "Tên",
                        value = name,
                        onClick = {}
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Giới tính
                    InfoFieldRow(
                        label = "Giới tính",
                        value = if (isMale) "Nam" else "Nữ",
                        onClick = { isMale = !isMale }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Sinh nhật
                    InfoFieldRow(
                        label = "Sinh nhật",
                        value = birthDateString,
                        onClick = {}
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Chiều cao
                    InfoFieldRow(
                        label = "Chiều cao",
                        value = "${user?.height?.toInt() ?: "?"} cm",
                        onClick = {}
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Mục tiêu
                    InfoFieldRow(
                        label = "Mục tiêu",
                        value = user?.goal?.take(30) ?: "",
                        onClick = {}
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ===== FORM NHẬP LIỆU CHI TIẾT =====
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Chỉnh sửa thông tin", color = Color(0xFF0288D1), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tên") },
                        singleLine = true,
                        colors = editFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = height,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) height = it },
                        label = { Text("Chiều cao (cm)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = editFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = age,
                        onValueChange = { if (it.all { c -> c.isDigit() }) age = it },
                        label = { Text("Tuổi") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = editFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))

                    Text("Giới tính", color = Color(0xFF666666), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Nam" to true, "Nữ" to false).forEach { (label, male) ->
                            FilterChip(
                                selected = isMale == male,
                                onClick = { isMale = male },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0288D1),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color(0xFFF0F0F0),
                                    labelColor = Color(0xFF666666)
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = goal,
                        onValueChange = { goal = it },
                        label = { Text("Mục tiêu") },
                        singleLine = true,
                        colors = editFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ===== SỐ ĐO VÒNG =====
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Số đo vòng (cm)", color = Color(0xFF0288D1), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Nhập để tính % mỡ chính xác hơn", color = Color(0xFF999999), fontSize = 11.sp)
                    Spacer(Modifier.height(12.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = neckCm, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) neckCm = it },
                            label = { Text("Cổ (cm)") }, singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = editFieldColors(), modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = waistCm, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) waistCm = it },
                            label = { Text("Eo (cm)") }, singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = editFieldColors(), modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hipCm, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) hipCm = it },
                            label = { Text("Hông (cm)") }, singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = editFieldColors(), modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Nút Lưu
            Button(
                onClick = {
                    val h = height.toDoubleOrNull() ?: return@Button
                    val a = age.toIntOrNull() ?: return@Button
                    val updatedUser = User(
                        id = user?.id ?: 0,
                        name = name.trim(),
                        height = h,
                        actualAge = a,
                        gender = if (isMale) "NAM" else "NU",
                        goal = goal.trim().ifEmpty { "Cải thiện sức khỏe" },
                        avatar = actualAvatarPath,
                        neckCircumference = neckCm.toDoubleOrNull(),
                        waistCircumference = waistCm.toDoubleOrNull(),
                        hipCircumference = hipCm.toDoubleOrNull()
                    )
                    viewModel.saveUser(updatedUser)
                    savedSuccess = true
                },
                enabled = name.isNotBlank() && height.toDoubleOrNull() != null && age.toIntOrNull() != null,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (savedSuccess) {
                    Text("✓ ĐÃ LƯU", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                } else {
                    Text("LƯU THÔNG TIN", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            if (savedSuccess) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Thông tin đã được cập nhật thành công!",
                    color = Color(0xFF4CAF50),
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

// ========================================================================
//  INFO FIELD ROW
// ========================================================================

@Composable
private fun InfoFieldRow(
    label: String,
    value: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFF1A1A1A),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.weight(1f))
        if (value != null) {
            Text(
                text = value,
                color = Color(0xFF888888),
                fontSize = 14.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
        if (trailing != null) {
            trailing()
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFCCCCCC),
            modifier = Modifier.size(18.dp)
        )
    }
}

// ========================================================================
//  UTILITY
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun editFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFF1A1A1A),
    unfocusedTextColor = Color(0xFF1A1A1A),
    focusedBorderColor = Color(0xFF0288D1),
    unfocusedBorderColor = Color(0xFFE0E0E0),
    focusedLabelColor = Color(0xFF0288D1),
    unfocusedLabelColor = Color(0xFF999999),
    cursorColor = Color(0xFF0288D1),
    focusedContainerColor = Color(0xFFF9F9F9),
    unfocusedContainerColor = Color(0xFFF9F9F9)
)

// ========================================================================
//  WIDGET CONFIG SCREEN — Tuỳ chỉnh chỉ số hiển thị trên Widget
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetConfigScreen(
    context: Context,
    onBack: () -> Unit
) {
    var showSteps by remember { mutableStateOf(WidgetConfig.isStepsVisible(context)) }
    var showStepProgress by remember { mutableStateOf(WidgetConfig.isStepProgressVisible(context)) }
    var showWater by remember { mutableStateOf(WidgetConfig.isWaterVisible(context)) }
    var showWaterProgress by remember { mutableStateOf(WidgetConfig.isWaterProgressVisible(context)) }
    var showWeight by remember { mutableStateOf(WidgetConfig.isWeightVisible(context)) }
    var showCalories by remember { mutableStateOf(WidgetConfig.isCaloriesVisible(context)) }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5))) {
        TopAppBar(
            title = { Text("Widget màn hình chính", fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color(0xFF1A1A1A))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // ─── Preview ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE8F5E9)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Widgets,
                                contentDescription = null,
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Tuỳ chỉnh Widget",
                                color = Color(0xFF1A1A1A),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Chọn chỉ số bạn muốn hiển thị",
                                color = Color(0xFF888888),
                                fontSize = 13.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Các thay đổi sẽ được áp dụng ngay cho tất cả widget trên màn hình chính.",
                        color = Color(0xFF999999),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ─── Toggles ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    WidgetToggleRow(
                        icon = "🚶",
                        title = "Bước chân",
                        description = "Số bước hôm nay",
                        checked = showSteps,
                        onCheckedChange = {
                            showSteps = it
                            WidgetConfig.setStepsVisible(context, it)
                        }
                    )
                    WidgetToggleRow(
                        icon = "📊",
                        title = "Thanh tiến trình bước",
                        description = "Hiển thị % hoàn thành mục tiêu bước",
                        checked = showStepProgress,
                        enabled = showSteps,
                        onCheckedChange = {
                            showStepProgress = it
                            WidgetConfig.setStepProgressVisible(context, it)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))
                    WidgetToggleRow(
                        icon = "💧",
                        title = "Nước uống",
                        description = "Lượng nước đã uống hôm nay",
                        checked = showWater,
                        onCheckedChange = {
                            showWater = it
                            WidgetConfig.setWaterVisible(context, it)
                        }
                    )
                    WidgetToggleRow(
                        icon = "📊",
                        title = "Thanh tiến trình nước",
                        description = "Hiển thị % hoàn thành mục tiêu nước",
                        checked = showWaterProgress,
                        enabled = showWater,
                        onCheckedChange = {
                            showWaterProgress = it
                            WidgetConfig.setWaterProgressVisible(context, it)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))
                    WidgetToggleRow(
                        icon = "⚖️",
                        title = "Cân nặng",
                        description = "Cân nặng gần nhất",
                        checked = showWeight,
                        onCheckedChange = {
                            showWeight = it
                            WidgetConfig.setWeightVisible(context, it)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))
                    WidgetToggleRow(
                        icon = "🔥",
                        title = "Calo",
                        description = "Calo đã đốt cháy hôm nay (widget lớn)",
                        checked = showCalories,
                        onCheckedChange = {
                            showCalories = it
                            WidgetConfig.setCaloriesVisible(context, it)
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ─── Nút Reset ───
            OutlinedButton(
                onClick = {
                    WidgetConfig.resetToDefaults(context)
                    showSteps = true
                    showStepProgress = true
                    showWater = true
                    showWaterProgress = true
                    showWeight = true
                    showCalories = true
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF44336)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF44336).copy(alpha = 0.4f))
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ĐẶT LẠI MẶC ĐỊNH", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))

            // ─── Hướng dẫn ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "📖 Cách thêm Widget",
                        color = Color(0xFF01579B),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "1. Chạm và giữ màn hình chính\n" +
                                "2. Chọn \"Widgets\" hoặc \"Tiện ích\"\n" +
                                "3. Tìm FitLocket trong danh sách\n" +
                                "4. Chọn kích thước widget mong muốn\n" +
                                "5. Kéo thả ra màn hình chính\n" +
                                "6. Vào đây để tuỳ chỉnh chỉ số hiển thị",
                        color = Color(0xFF0277BD),
                        fontSize = 12.sp,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun WidgetToggleRow(
    icon: String,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) Color(0xFF1A1A1A) else Color(0xFF999999),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                color = Color(0xFF888888),
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked && enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF4CAF50),
                uncheckedThumbColor = Color(0xFF888888),
                uncheckedTrackColor = Color(0xFFE0E0E0)
            )
        )
    }
}

/** Sao chép ảnh từ URI vào bộ nhớ trong, trả về đường dẫn. */
private fun saveAvatarToStorage(context: Context, sourceUri: Uri): String {
    val avatarsDir = File(context.filesDir, "avatars")
    if (!avatarsDir.exists()) avatarsDir.mkdirs()
    val fileName = "avatar_${System.currentTimeMillis()}.jpg"
    val destFile = File(avatarsDir, fileName)
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(destFile).use { output -> input.copyTo(output) }
    }
    try { context.contentResolver.delete(sourceUri, null, null) } catch (_: Exception) { }
    return destFile.absolutePath
}

// ========================================================================
//  WORKOUT REMINDER SETTINGS DIALOG
// ========================================================================

@Composable
private fun ReminderSettingsDialog(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onToggle: (Boolean) -> Unit,
    onTimeChange: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF1E1E1E),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                // Tiêu đề
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔔", fontSize = 24.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Nhắc nhở tập luyện",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    "Nhận thông báo nhắc tập vào khung giờ cố định mỗi ngày",
                    color = Color(0xFF888888),
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(24.dp))

                // ─── Toggle Bật/Tắt ───
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF2A2A2A), RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bật nhắc nhở", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "Nhận thông báo mỗi ngày",
                            color = Color(0xFF888888),
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF0288D1),
                            uncheckedThumbColor = Color(0xFF888888),
                            uncheckedTrackColor = Color(0xFF444444)
                        )
                    )
                }

                Spacer(Modifier.height(12.dp))

                // ─── Chọn giờ ───
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF2A2A2A), RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .clickable(enabled = true) {
                            TimePickerDialog(
                                context,
                                { _, h, m -> onTimeChange(h, m) },
                                hour,
                                minute,
                                true
                            ).show()
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        tint = Color(0xFF0288D1),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Giờ nhắc nhở", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "Chọn khung giờ bạn muốn nhận thông báo",
                            color = Color(0xFF888888),
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = String.format("%02d:%02d", hour, minute),
                        color = if (enabled) Color(0xFF0288D1) else Color(0xFF666666),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFF666666),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.height(20.dp))

                // Preview
                if (enabled) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("⏰", fontSize = 14.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Bạn sẽ nhận thông báo lúc ",
                            color = Color(0xFF888888),
                            fontSize = 13.sp
                        )
                        Text(
                            text = String.format("%02d:%02d", hour, minute),
                            color = Color(0xFF4CAF50),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Nút Đóng
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0288D1),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("ĐỒNG Ý", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

// ========================================================================
//  HEALTH CONNECT SETTINGS SCREEN
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthConnectSettingsScreen(
    viewModel: FitViewModel,
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val healthSyncMessage by viewModel.healthSyncMessage.observeAsState()
    val healthConnectEnabled by viewModel.healthConnectEnabled.observeAsState(false)
    val healthConnectAvailable by viewModel.healthConnectAvailable.observeAsState(false)

    // Khởi tạo trạng thái
    LaunchedEffect(Unit) {
        viewModel.checkHealthPermissions()
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5))) {
        // ─── TOP APP BAR ───
        TopAppBar(
            title = { Text("Đồng bộ sức khoẻ", fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color(0xFF1A1A1A))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // ─── GIỚI THIỆU ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3F2FD)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = null,
                                tint = Color(0xFF0288D1),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Google Health Connect",
                                color = Color(0xFF1A1A1A),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Đồng bộ dữ liệu sức khoẻ",
                                color = Color(0xFF888888),
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Kết nối FitLocket với Google Health Connect để đồng bộ dữ liệu " +
                                "sang Samsung Health, Google Fit và các app sức khoẻ khác trên điện thoại của bạn.",
                        color = Color(0xFF666666),
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ─── TRẠNG THÁI KẾT NỐI ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Trạng thái kết nối",
                        color = Color(0xFF1A1A1A),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))

                    // Health Connect available?
                    StatusRow(
                        icon = if (healthConnectAvailable) "✅" else "❌",
                        label = "Health Connect có sẵn",
                        value = if (healthConnectAvailable) "Có" else "Không"
                    )

                    if (!healthConnectAvailable) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFFFFF3E0),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "⚠️ Health Connect chưa được cài đặt. Vui lòng tải từ Play Store:\n" +
                                        "com.google.android.apps.healthdata",
                                color = Color(0xFFE65100),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp),
                                lineHeight = 18.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Permission status
                    StatusRow(
                        icon = if (healthConnectEnabled) "✅" else "⏳",
                        label = "Quyền đồng bộ",
                        value = if (healthConnectEnabled) "Đã cấp" else "Chưa cấp"
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ─── DỮ LIỆU ĐỒNG BỘ ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Dữ liệu được đồng bộ",
                        color = Color(0xFF1A1A1A),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))

                    SyncDataType("⚖️", "Cân nặng", "Tự động sau mỗi lần cân", enabled = true)
                    SyncDataType("💪", "% Mỡ cơ thể", "Tự động sau mỗi lần cân", enabled = true)
                    SyncDataType("🏃", "Bước chân", "Đọc từ Samsung Health / Google Fit", enabled = true)
                    SyncDataType("🔥", "Buổi tập", "Tự động sau khi hoàn thành bài tập", enabled = false, comingSoon = true)
                }
            }

            Spacer(Modifier.height(20.dp))

            // ─── NÚT KẾT NỐI ───
            if (healthConnectAvailable) {
                if (!healthConnectEnabled) {
                    Button(
                        onClick = onRequestPermissions,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0288D1),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            Icons.Default.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "KẾT NỐI HEALTH CONNECT",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    Surface(
                        color = Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("✅", fontSize = 24.sp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Đã kết nối",
                                    color = Color(0xFF2E7D32),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Dữ liệu cân sẽ tự động đồng bộ",
                                    color = Color(0xFF4CAF50),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // ─── THÔNG BÁO ───
            healthSyncMessage?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = if (msg.startsWith("✅")) Color(0xFFE8F5E9) else Color(0xFFFFF3E0),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = if (msg.startsWith("✅")) Color(0xFF2E7D32) else Color(0xFFE65100),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ─── HƯỚNG DẪN ───
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "📖 Hướng dẫn nhanh",
                        color = Color(0xFF01579B),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "1. Bấm \"Kết nối Health Connect\" ở trên\n" +
                                "2. Chọn quyền cho phép FitLocket đọc/ghi dữ liệu\n" +
                                "3. Mở Samsung Health → Cài đặt → Health Connect\n" +
                                "4. Bật quyền cho phép Samsung Health đọc dữ liệu từ FitLocket\n\n" +
                                "🔄 Dữ liệu sẽ tự động đồng bộ sau mỗi lần cân!",
                        color = Color(0xFF0277BD),
                        fontSize = 12.sp,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun StatusRow(icon: String, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = Color(0xFF1A1A1A),
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = if (value == "Có" || value == "Đã cấp") Color(0xFF4CAF50) else Color(0xFFF44336),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SyncDataType(
    icon: String,
    title: String,
    description: String,
    enabled: Boolean,
    comingSoon: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = if (enabled) Color(0xFF1A1A1A) else Color(0xFF999999),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (comingSoon) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "Sắp có",
                            color = Color(0xFFE65100),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = description,
                color = Color(0xFF888888),
                fontSize = 12.sp
            )
        }
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (enabled) Color(0xFF4CAF50) else Color(0xFFE0E0E0)),
            contentAlignment = Alignment.Center
        ) {
            if (enabled) {
                Icon(
                    Icons.Default.Done,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// Re-export AddMemberBottomSheet from original code
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMemberBottomSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, height: Double, age: Int, gender: String, goal: String, avatar: String?,
             neckCm: Double?, waistCm: Double?, hipCm: Double?) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var isMale by remember { mutableStateOf(true) }
    var goal by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var avatarPath by remember { mutableStateOf<String?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var neckCm by remember { mutableStateOf("") }
    var waistCm by remember { mutableStateOf("") }
    var hipCm by remember { mutableStateOf("") }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { avatarPath = saveAvatarToStorage(context, it) }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && cameraUri != null) avatarPath = saveAvatarToStorage(context, cameraUri!!)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1E1E1E)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Thêm thành viên", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, "Đóng", tint = Color.Gray)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Mỗi thành viên có hồ sơ và lịch sử cân riêng", color = Color.Gray, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))

            // Avatar picker
            var showPickerDialog by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.size(80.dp)) {
                    Box(
                        modifier = Modifier.size(80.dp).clip(CircleShape).background(Color(0xFF2A2A2A))
                            .clickable { showPickerDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarPath != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(File(avatarPath!!)).crossfade(true).build(),
                                contentDescription = "Avatar", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                            )
                        } else { Text("📷", fontSize = 28.sp) }
                    }
                }
            }
            Text(
                text = if (avatarPath != null) "Chạm để đổi ảnh" else "Chạm để chọn ảnh đại diện",
                color = Color(0xFF0288D1), fontSize = 12.sp,
                modifier = Modifier.clickable { showPickerDialog = true }.align(Alignment.CenterHorizontally)
            )
            if (showPickerDialog) {
                AlertDialog(
                    onDismissRequest = { showPickerDialog = false },
                    containerColor = Color(0xFF1E1E1E),
                    title = { Text("Chọn ảnh đại diện", color = Color.White, fontWeight = FontWeight.Bold) },
                    text = {
                        Column {
                            TextButton(onClick = {
                                showPickerDialog = false
                                val photoFile = File(context.cacheDir, "camera_avatars/avatar_${System.currentTimeMillis()}.jpg")
                                photoFile.parentFile?.mkdirs()
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                                cameraUri = uri; cameraLauncher.launch(uri)
                            }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("📷 Chụp ảnh", color = Color.White, fontSize = 16.sp) }
                            TextButton(onClick = {
                                showPickerDialog = false; galleryLauncher.launch("image/*")
                            }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("🖼️ Chọn từ thư viện", color = Color.White, fontSize = 16.sp) }
                        }
                    },
                    confirmButton = {}
                )
            }

            Spacer(Modifier.height(20.dp))
            OutlinedTextField(value = name, onValueChange = { name = it; error = "" },
                label = { Text("Tên thành viên") }, singleLine = true,
                colors = sheetFieldColors(), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = height, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) height = it; error = "" },
                label = { Text("Chiều cao (cm)") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                colors = sheetFieldColors(), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = age, onValueChange = { if (it.all { c -> c.isDigit() }) age = it; error = "" },
                label = { Text("Tuổi") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                colors = sheetFieldColors(), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            Text("Giới tính", color = Color.Gray, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Nam" to true, "Nữ" to false).forEach { (label, male) ->
                    FilterChip(selected = isMale == male, onClick = { isMale = male },
                        label = { Text(label) }, modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF0288D1), selectedLabelColor = Color.White,
                            containerColor = Color(0xFF2A2A2A), labelColor = Color.Gray))
                }
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(value = goal, onValueChange = { goal = it },
                label = { Text("Mục tiêu (không bắt buộc)") }, singleLine = true,
                colors = sheetFieldColors(), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("Số đo vòng (cm)", color = Color(0xFF0288D1), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Giúp tính % mỡ chính xác hơn", color = Color.Gray, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = neckCm, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) neckCm = it },
                    label = { Text("Cổ") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = sheetFieldColors(), modifier = Modifier.weight(1f))
                OutlinedTextField(value = waistCm, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) waistCm = it },
                    label = { Text("Eo") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = sheetFieldColors(), modifier = Modifier.weight(1f))
                OutlinedTextField(value = hipCm, onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) hipCm = it },
                    label = { Text("Hông") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = sheetFieldColors(), modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            if (error.isNotEmpty()) { Text(error, color = Color(0xFFF44336), fontSize = 13.sp); Spacer(Modifier.height(8.dp)) }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val h = height.toDoubleOrNull(); val a = age.toIntOrNull()
                    if (name.isBlank() || h == null || a == null) { error = "Vui lòng nhập đầy đủ thông tin"; return@Button }
                    onSave(name.trim(), h, a, if (isMale) "NAM" else "NU", goal.trim().ifEmpty { "Cải thiện sức khỏe" },
                        avatarPath, neckCm.toDoubleOrNull(), waistCm.toDoubleOrNull(), hipCm.toDoubleOrNull())
                },
                enabled = name.isNotBlank() && height.toDoubleOrNull() != null && age.toIntOrNull() != null,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape
            ) { Text("THÊM THÀNH VIÊN", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun sheetFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
    focusedBorderColor = Color(0xFF0288D1), unfocusedBorderColor = Color(0xFF424242),
    focusedLabelColor = Color(0xFF0288D1), unfocusedLabelColor = Color.Gray,
    cursorColor = Color(0xFF0288D1)
)
