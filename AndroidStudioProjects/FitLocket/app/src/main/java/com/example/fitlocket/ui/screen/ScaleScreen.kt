package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ble.BleStatus
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.ui.theme.AvatarColors
import com.example.fitlocket.ui.theme.FitLocketTheme
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WeightMetric
import java.io.File
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.PendingWeightConfirmation
import com.example.fitlocket.data.model.WeightGoal
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScaleScreen(
    viewModel: FitViewModel = viewModel()
) {
    // Read state objects explicitly for derivedStateOf tracking
    val sScaleData = viewModel.currentScaleData.observeAsState()
    val sBleStatus = viewModel.bleStatus.observeAsState(BleStatus.IDLE)
    val sCurrentUser = viewModel.currentUser.observeAsState()
    val sAllUsers = viewModel.allUsers.observeAsState(emptyList())
    val sSaveMessage = viewModel.saveMessage.observeAsState()
    val sPendingConfirm = viewModel.pendingConfirmation.observeAsState()
    val sWeightMetrics = viewModel.weightMetrics.observeAsState(emptyList())

    // Unwrapped vals for direct UI usage
    val scaleData = sScaleData.value
    val bleStatus = sBleStatus.value
    val currentUser = sCurrentUser.value
    val allUsers = sAllUsers.value
    val saveMessage = sSaveMessage.value
    val pendingConfirm = sPendingConfirm.value
    val weightMetrics = sWeightMetrics.value

    // derivedStateOf giúp tránh recomposition không cần thiết:
    // chỉ recompute khi các state thực sự thay đổi giá trị computed
    val isLocked by remember { derivedStateOf { sScaleData.value?.isStable == true } }
    val isScanning by remember { derivedStateOf { sBleStatus.value == BleStatus.SCANNING } }
    val isIdle by remember { derivedStateOf { sBleStatus.value == BleStatus.IDLE } }
    val hasData by remember { derivedStateOf { sScaleData.value != null && sBleStatus.value == BleStatus.DATA_RECEIVED } }
    val isIdleWithData by remember {
        derivedStateOf { isIdle && sScaleData.value != null && sScaleData.value!!.weight > 0 }
    }
    val isLoading by remember { derivedStateOf { isScanning || isIdle } }
    val hasLiveWeight by remember {
        derivedStateOf { isScanning && sScaleData.value != null && sScaleData.value!!.weight > 0 }
    }
    val showData by remember {
        derivedStateOf { hasData || isLocked || isIdleWithData || hasLiveWeight }
    }
    val showWaiting by remember {
        derivedStateOf { !showData && isLoading }
    }
    val showError by remember {
        derivedStateOf { sBleStatus.value == BleStatus.ERROR && !showData }
    }

    // State cho delete confirmation
    var deleteTarget by remember { mutableStateOf<WeightMetric?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Tab: 0 = Cân, 1 = Lịch sử
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    // Weight goal state
    var weightGoals by remember { mutableStateOf<List<WeightGoal>>(emptyList()) }
    var showGoalDialog by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser?.id) {
        currentUser?.id?.let { uid ->
            viewModel.getWeightGoals(uid) { goals -> weightGoals = goals }
        }
    }

    // Tự động bắt đầu quét Bluetooth ngay khi mở màn hình
    LaunchedEffect(Unit) {
        viewModel.startScaleScan()
    }

    // Lưu kết quả tự động khi cân chốt số
    var savedForCurrent by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }

    LaunchedEffect(scaleData?.isStable, scaleData?.weight) {
        val data = scaleData
        if (data != null && data.isStable && data.weight > 0 && !savedForCurrent) {
            val saved = viewModel.persistScaleData(data)
            savedForCurrent = true
            showCelebration = saved  // Chỉ celebration khi lưu thực sự thành công
        }
    }

    LaunchedEffect(showCelebration) {
        if (showCelebration) {
            kotlinx.coroutines.delay(4000)
            showCelebration = false
        }
    }

    LaunchedEffect(bleStatus) {
        if (bleStatus == BleStatus.SCANNING || bleStatus == BleStatus.IDLE) {
            savedForCurrent = false
            showCelebration = false
        }
    }

    // Ẩn celebration nếu confirmation dialog xuất hiện
    // + Reset savedForCurrent khi user huỷ (cho phép cân lại)
    LaunchedEffect(pendingConfirm) {
        if (pendingConfirm != null) {
            showCelebration = false  // Không celebration khi có confirm dialog
        } else if (savedForCurrent && !showCelebration) {
            savedForCurrent = false  // Reset khi đã huỷ
        }
    }

    // Animation nhấp nháy chữ chờ
    val infiniteTransition = rememberInfiniteTransition(label = "scanPulse")
    val scanAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanAlpha"
    )

    val celebScale by animateFloatAsState(
        targetValue = if (showCelebration) 1.2f else 1.0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 200f),
        label = "celebScale"
    )

    val currentData = scaleData
    val currentMessage = saveMessage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ===== THANH CHỌN THÀNH VIÊN (chỉ chọn, không thêm/xoá) =====
        MemberSelectorRow(
            members = allUsers,
            selectedId = currentUser?.id ?: 0,
            onSelect = { viewModel.selectUser(it.id) },
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        )

        // ===== TAB TOGGLE: Cân | Lịch sử =====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 104.dp, start = 24.dp, end = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tabs = listOf("⚖️ Cân", "📊 Lịch sử")
            tabs.forEachIndexed { index, label ->
                val selected = selectedTabIndex == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        )
                        .clickable { selectedTabIndex = index },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 17.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (index < tabs.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                }
            }
        }

        // ===== NỘI DUNG THEO TAB (có animation chuyển thành viên) =====
        val animKey = currentUser?.id?.toString() + "/" + selectedTabIndex
        AnimatedContent(
            targetState = animKey,
            transitionSpec = {
                (fadeIn(animationSpec = tween(300)) + slideInVertically { it / 4 }).togetherWith(
                    fadeOut(animationSpec = tween(200))
                )
            },
            label = "memberSwitch",
            modifier = Modifier.fillMaxSize()
        ) { key ->
            val tab = key.substringAfter("/").toIntOrNull() ?: 0
            when (tab) {
                1 -> {
                    // ─── TAB LỊCH SỬ CHỈ SỐ ───
                    MetricsHistoryView(
                        metrics = weightMetrics,
                        memberName = currentUser?.name ?: "",
                        memberAvatar = currentUser?.avatar,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 164.dp),
                        onDeleteMetric = { metric ->
                            deleteTarget = metric
                            showDeleteDialog = true
                        }
                    )
                }

                else -> {
                    // ─── TAB CÂN (mặc định 0) ───

                    // ========== TRẠNG THÁI CHỜ ==========
                    if (showWaiting) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 164.dp, start = 24.dp, end = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("⚖️", fontSize = 64.sp, modifier = Modifier.alpha(scanAlpha))
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Mời bạn bước lên cân...",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.alpha(scanAlpha)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isScanning) "Bluetooth đang quét" else "Đã sẵn sàng",
                                fontSize = 14.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.alpha(scanAlpha * 0.7f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            if (currentUser != null) {
                                MemberAvatarSmall(user = currentUser!!, size = 36)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = currentUser!!.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FitLocketTheme.colors.success
                                )
                            }
                            Spacer(modifier = Modifier.height(40.dp))
                            Button(
                                onClick = {
                                    if (isScanning) viewModel.cancelScaleScan()
                                    else viewModel.startScaleScan()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isScanning) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.height(48.dp).widthIn(max = 240.dp),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = if (isScanning) "Hủy tìm kiếm" else "Bắt đầu cân",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // ========== TRẠNG THÁI CÓ DỮ LIỆU ==========
                    if (showData) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 164.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (showCelebration) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = FitLocketTheme.colors.success.copy(alpha = 0.2f)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp).scale(celebScale),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("🎉", fontSize = 40.sp)
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Đã ghi nhận kết quả!",
                                            color = FitLocketTheme.colors.success,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = currentMessage ?: "",
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            }

                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Cân Sức Khỏe",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            if (currentUser != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    MemberAvatarSmall(user = currentUser!!, size = 22)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = currentUser!!.name,
                                        color = if (isLocked) FitLocketTheme.colors.success else MaterialTheme.colorScheme.primary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Spacer(Modifier.height(32.dp))

                            val weightText = currentData?.let { String.format("%.2f", it.weight) } ?: "0.00"
                            Text(
                                text = weightText,
                                fontSize = 88.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isLocked) FitLocketTheme.colors.success else MaterialTheme.colorScheme.onBackground
                            )
                            Text("KG", color = Color.Gray, fontSize = 22.sp, fontWeight = FontWeight.Bold)

                            if (isLocked) {
                                Text(
                                    text = "✓ Đã chốt số",
                                    color = FitLocketTheme.colors.success,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(top = 4.dp).alpha(scanAlpha)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Đang đo...",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (currentMessage != null && !showCelebration) {
                                Spacer(Modifier.height(12.dp))
                                Text(currentMessage, color = FitLocketTheme.colors.success, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(28.dp))
                            currentData?.let { BodyCompositionGrid(it) }
                            Spacer(Modifier.height(32.dp))

                            if (!isLocked) {
                                Button(
                                    onClick = { viewModel.cancelScaleScan() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.outlineVariant,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.height(48.dp).widthIn(max = 200.dp),
                                    shape = CircleShape
                                ) {
                                    Text("Hủy", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.closeScaleResults() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.outlineVariant,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.height(48.dp).widthIn(max = 200.dp),
                                    shape = CircleShape
                                ) {
                                    Text("Đóng", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }

                    // ========== TRẠNG THÁI LỖI ==========
                    if (showError) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 164.dp, start = 24.dp, end = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("⚠️", fontSize = 64.sp)
                            Spacer(Modifier.height(16.dp))
                            Text("Không thể kết nối", color = MaterialTheme.colorScheme.error, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Vui lòng kiểm tra Bluetooth và GPS", color = Color.Gray, fontSize = 14.sp)
                            Spacer(Modifier.height(32.dp))
                            Button(
                                onClick = { viewModel.startScaleScan() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.height(56.dp).fillMaxWidth(),
                                shape = CircleShape
                            ) {
                                Text("THỬ LẠI", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // ========== WEIGHT GOAL CARD ==========
                    if (!showData && !showWaiting && !showError) {
                        WeightGoalCard(
                            goals = weightGoals,
                            currentWeight = currentUser?.lastWeight,
                            userId = currentUser?.id ?: 0,
                            onSetGoal = { target, start, note, date ->
                                currentUser?.id?.let { uid ->
                                    viewModel.setWeightGoal(uid, target, start, note, date)
                                }
                            },
                            onDeleteGoal = { viewModel.deleteWeightGoal(it) },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 164.dp)
                        )
                    }
                }
            }
        }
        // ─── CONFIRMATION DIALOG (cân bất thường) ───
        pendingConfirm?.let { confirm ->
            WeightConfirmDialog(
                pending = confirm,
                onConfirm = { viewModel.confirmSave() },
                onEdit = { editedWeight ->
                    viewModel.confirmSaveWithEdit(editedWeight)
                },
                onReject = { viewModel.rejectSave() }
            )
        }

        // ─── DELETE CONFIRMATION DIALOG (xoá lịch sử cân) ───
        if (showDeleteDialog && deleteTarget != null) {
            DeleteConfirmDialog(
                metric = deleteTarget!!,
                memberName = currentUser?.name ?: "",
                onConfirm = {
                    viewModel.deleteWeightMetric(deleteTarget!!)
                    showDeleteDialog = false
                    deleteTarget = null
                },
                onDismiss = {
                    showDeleteDialog = false
                    deleteTarget = null
                }
            )
        }
    }

}

// ========================================================================
//  WEIGHT CONFIRMATION DIALOG
// ========================================================================

@Composable
private fun WeightConfirmDialog(
    pending: PendingWeightConfirmation,
    onConfirm: () -> Unit,
    onEdit: (Double) -> Unit,
    onReject: () -> Unit
) {
    var editMode by remember { mutableStateOf(false) }
    var editText by remember(pending) { mutableStateOf(String.format("%.1f", pending.rawWeight)) }
    val diffSign = if (pending.diff >= 0) "+" else ""
    val diffColor = if (pending.diff > 0) Color(0xFFF44336) else Color(0xFF00E676)

    Dialog(
        onDismissRequest = onReject,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Icon
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF6F00).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⚠️", fontSize = 28.sp)
                }
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Cân nặng thay đổi bất thường",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))

                // So sánh
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Lần trước", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                        Text(
                            text = "${String.format("%.1f", pending.lastWeight ?: 0.0)} kg",
                            color = Color(0xFFE0E0E0),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Chênh lệch", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                        Text(
                            text = "$diffSign${String.format("%.1f", pending.diff)} kg",
                            color = diffColor,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Lần này", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                        Text(
                            text = "${String.format("%.1f", pending.rawWeight)} kg",
                            color = Color(0xFFE0E0E0),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Có thể bạn đang cầm đồ nặng hoặc mặc nhiều quần áo?",
                    color = Color(0xFF9E9E9E),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                if (editMode) {
                    // Chế độ chỉnh sửa
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        label = { Text("Nhập cân nặng (kg)", color = Color(0xFF9E9E9E)) },
                        suffix = { Text("kg", color = Color(0xFF666666)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF0288D1),
                            unfocusedBorderColor = Color(0xFF333333),
                            cursorColor = Color(0xFF0288D1),
                            focusedContainerColor = Color(0xFF252525),
                            unfocusedContainerColor = Color(0xFF252525),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                editMode = false
                                editText = String.format("%.1f", pending.rawWeight)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF9E9E9E)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Huỷ")
                        }
                        Button(
                            onClick = {
                                val w = editText.toDoubleOrNull()
                                if (w != null && w > 0) onEdit(w)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Lưu chỉnh sửa", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // 3 nút chính
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Huỷ
                        OutlinedButton(
                            onClick = onReject,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF44336)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Huỷ", fontWeight = FontWeight.Bold)
                        }
                        // Chỉnh sửa
                        OutlinedButton(
                            onClick = { editMode = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFC107)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Chỉnh sửa", fontWeight = FontWeight.Bold)
                        }
                        // Lưu
                        Button(
                            onClick = onConfirm,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Lưu", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ========================================================================
//  DELETE CONFIRMATION DIALOG (xoá lịch sử cân)
// ========================================================================

@Composable
private fun DeleteConfirmDialog(
    metric: WeightMetric,
    memberName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val sdf = remember { java.text.SimpleDateFormat("HH:mm dd/MM", java.util.Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(0.85f).wrapContentHeight()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🗑️", fontSize = 28.sp)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Xoá lần cân này?",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "$memberName · ${sdf.format(java.util.Date(metric.timestamp))}",
                    color = Color(0xFF9E9E9E),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${String.format("%.1f", metric.weight)} kg · BMI ${String.format("%.1f", metric.bmi)}",
                    color = Color(0xFFE0E0E0),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Hành động này không thể hoàn tác!",
                    color = Color(0xFFF44336).copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF9E9E9E)),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Huỷ") }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Xoá", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ========================================================================
//  LỊCH SỬ CHỈ SỐ: BIỂU ĐỒ ĐƯỜNG + DANH SÁCH
// ========================================================================

/**
 * Màn hình Lịch sử chỉ số với biểu đồ đường (cân nặng + % mỡ) và danh sách cuộn.
 */
@Composable
private fun MetricsHistoryView(
    metrics: List<WeightMetric>,
    memberName: String,
    memberAvatar: String? = null,
    modifier: Modifier = Modifier,
    onDeleteMetric: ((WeightMetric) -> Unit)? = null
) {
    val sortedMetrics = remember(metrics) { metrics.sortedBy { it.timestamp } }

    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        // Header
        Text(
            text = "📊 Lịch sử chỉ số",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        if (memberName.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                if (memberAvatar != null) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00BCD4))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(File(memberAvatar))
                                .crossfade(true)
                                .build(),
                            contentDescription = memberName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "của $memberName",
                    color = Color(0xFF00E676),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        if (sortedMetrics.size < 2) {
            // Chưa đủ dữ liệu
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (sortedMetrics.isEmpty()) "Chưa có dữ liệu cân. Hãy cân ít nhất 2 lần để xem biểu đồ."
                    else "Cần thêm 1 lần cân nữa để vẽ biểu đồ xu hướng.",
                    color = Color.Gray,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
            // Vẫn hiển thị danh sách nếu có ít nhất 1 entry
            if (sortedMetrics.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                MetricHistoryList(sortedMetrics.reversed())
            }
        } else {
            // Vẽ biểu đồ đường
            WeightLineChart(
                metrics = sortedMetrics,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp)
            )

            Spacer(Modifier.height(16.dp))

            // Thống kê nhanh
            val latest = sortedMetrics.last()
            val first = sortedMetrics.first()
            val weightDiff = latest.weight - first.weight
            val fatDiff = latest.fatPercentage - first.fatPercentage
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Cân nặng",
                    value = "${String.format("%.1f", latest.weight)} kg",
                    change = weightDiff,
                    unit = "kg",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Mỡ cơ thể",
                    value = "${String.format("%.1f", latest.fatPercentage)}%",
                    change = fatDiff,
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(20.dp))

            // Chú thích màu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF00BCD4)))
                Spacer(Modifier.width(6.dp))
                Text("Cân nặng", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.width(24.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF9800)))
                Spacer(Modifier.width(6.dp))
                Text("% Mỡ", color = Color.Gray, fontSize = 12.sp)
            }

            Spacer(Modifier.height(20.dp))

            // Danh sách lịch sử
            Text(
                text = "Lịch sử cân",
                color = Color(0xFF0288D1),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            MetricHistoryList(
                metrics = sortedMetrics.reversed(),
                onDelete = onDeleteMetric
            )
        }
        Spacer(Modifier.height(40.dp))
    }
}

/** Biểu đồ đường dùng Canvas + Text composable phủ lên trên. */
@Composable
private fun WeightLineChart(
    metrics: List<WeightMetric>,
    modifier: Modifier = Modifier
) {
    val weightColor = Color(0xFF00BCD4)
    val fatColor = Color(0xFFFF9800)
    val gridColor = Color(0xFF2A2A2A)

    if (metrics.size < 2) return

    val wMin = metrics.minOf { it.weight } - 2.0
    val wMax = metrics.maxOf { it.weight } + 2.0
    val fMin = metrics.minOf { it.fatPercentage } - 1.0
    val fMax = metrics.maxOf { it.fatPercentage } + 1.0

    // Pre-calc toạ độ cho từng điểm
    val points = remember(metrics) {
        metrics.mapIndexed { idx, m ->
            val x = idx.toFloat() / (metrics.size - 1).coerceAtLeast(1)
            val yW = ((wMax - m.weight) / (wMax - wMin)).toFloat()
            val yF = ((fMax - m.fatPercentage) / (fMax - fMin)).toFloat()
            ChartPoint(x, yW, yF)
        }
    }
    val sdf = java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault())

    Box(modifier = modifier) {
        // Canvas vẽ đường + điểm
        Canvas(Modifier.fillMaxSize().padding(start = 44.dp, bottom = 28.dp)) {
            val padLeft = 0f
            val padTop = 0f
            val chartW = size.width
            val chartH = size.height

            // Lưới ngang
            for (i in 0..4) {
                val y = padTop + chartH * i / 4
                drawLine(gridColor, Offset(padLeft, y), Offset(size.width, y), strokeWidth = 0.5f)
            }

            fun pxX(p: ChartPoint) = padLeft + chartW * p.normX
            fun pxYw(p: ChartPoint) = padTop + chartH * p.normYW
            fun pxYf(p: ChartPoint) = padTop + chartH * p.normYF

            // Đường cân nặng
            val wPath = Path().apply {
                points.forEachIndexed { i, p ->
                    val px = pxX(p)
                    val py = pxYw(p)
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
            }
            drawPath(wPath, weightColor, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            points.forEach { p ->
                val c = Offset(pxX(p), pxYw(p))
                drawCircle(weightColor, 5f, c)
                drawCircle(Color.White, 2.5f, c)
            }

            // Đường % mỡ
            val fPath = Path().apply {
                points.forEachIndexed { i, p ->
                    val px = pxX(p)
                    val py = pxYf(p)
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
            }
            drawPath(fPath, fatColor, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            points.forEach { p ->
                val c = Offset(pxX(p), pxYf(p))
                drawCircle(fatColor, 5f, c)
                drawCircle(Color.White, 2.5f, c)
            }
        }

        // Nhãn Y (cân nặng) — Text composable bên trái
        Column(
            modifier = Modifier.fillMaxHeight().width(40.dp).padding(top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            for (i in 0..4) {
                val value = wMax - (wMax - wMin) * i / 4
                Text(
                    text = String.format("%.0f", value),
                    color = weightColor.copy(alpha = 0.6f),
                    fontSize = 10.sp
                )
            }
        }

        // Nhãn X (ngày) — Text composable dưới đáy
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 44.dp, end = 0.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            metrics.forEachIndexed { i, m ->
                Text(
                    text = sdf.format(java.util.Date(m.timestamp)),
                    color = Color(0xFF888888),
                    fontSize = 10.sp,
                    textAlign = if (i == 0) TextAlign.Start else if (i == metrics.size - 1) TextAlign.End else TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Dữ liệu toạ độ chuẩn hoá cho biểu đồ. */
private data class ChartPoint(
    val normX: Float,
    val normYW: Float,
    val normYF: Float
)

/** Card thống kê chênh lệch. */
@Composable
private fun StatCard(
    title: String,
    value: String,
    change: Double,
    unit: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            val changeText = if (change >= 0) "+${String.format("%.1f", change)} $unit"
            else "${String.format("%.1f", change)} $unit"
            Text(
                text = changeText,
                color = if (change > 0) Color(0xFFF44336) else Color(0xFF00E676),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Danh sách các lần cân. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MetricHistoryList(
    metrics: List<WeightMetric>,
    onDelete: ((WeightMetric) -> Unit)? = null
) {
    val sdf = java.text.SimpleDateFormat("HH:mm dd/MM", java.util.Locale.getDefault())
    metrics.take(30).forEach { m ->
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .then(
                    if (onDelete != null) Modifier.combinedClickable(
                        onClick = { },
                        onLongClick = { onDelete(m) }
                    ) else Modifier
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sdf.format(java.util.Date(m.timestamp)),
                    color = Color.Gray,
                    fontSize = 12.sp,
                    modifier = Modifier.width(90.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "${String.format("%.1f", m.weight)} kg",
                    color = Color(0xFF00BCD4),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "${String.format("%.1f", m.fatPercentage)}% mỡ",
                    color = Color(0xFFFF9800),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "BMI ${String.format("%.1f", m.bmi)}",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }
        }
    }
}

// ========================================================================
//  LƯỚI CHỈ SỐ CƠ THỂ (giữ nguyên)
// ========================================================================

@Composable
private fun BodyCompositionGrid(data: ScaleData) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "CHỈ SỐ CƠ THỂ",
                color = Color(0xFF0288D1),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricItem("Cân nặng (Kg)", String.format("%.2f", data.weight))
                MetricItem("BMI", String.format("%.1f", data.bmi))
            }
            Spacer(modifier = Modifier.height(16.dp))

            val metrics = listOf(
                "Tỷ lệ mỡ (%)" to String.format("%.1f", data.fatPercentage),
                "Trọng lượng mỡ (Kg)" to String.format("%.1f", data.fatMass),
                "Cơ bắp xương (%)" to String.format("%.1f", data.skeletalMusclePercentage),
                "Cơ bắp xương (Kg)" to String.format("%.1f", data.skeletalMuscleMass),
                "Lượng cơ (%)" to String.format("%.1f", data.musclePercentage),
                "Trọng lượng cơ (Kg)" to String.format("%.1f", data.muscleMass),
                "Lượng nước (%)" to String.format("%.1f", data.waterPercentage),
                "Trọng lượng nước (Kg)" to String.format("%.1f", data.waterMass),
                "Mỡ nội tạng" to String.format("%.1f", data.visceralFat),
                "Lượng xương (Kg)" to String.format("%.2f", data.boneMass),
                "BMR (kcal)" to String.format("%.0f", data.bmr),
                "Chất đạm (%)" to String.format("%.1f", data.proteinPercentage),
                "Béo phì (%)" to String.format("%.1f", data.obesityPercentage),
                "Tuổi trao đổi chất" to data.metabolicAge.toString(),
                "LBM (Kg)" to String.format("%.2f", data.lbm)
            )
            metrics.chunked(2).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    row.forEach { (label, value) -> MetricItem(label, value) }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Thanh chọn thành viên đơn giản (chỉ chọn, không thêm/xoá). */
@Composable
private fun MemberSelectorRow(
    members: List<User>,
    selectedId: Int,
    onSelect: (User) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xFF1A1A1A),
        tonalElevation = 4.dp
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(members, key = { it.id }) { user ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(56.dp)
                        .clickable { onSelect(user) }
                ) {
                    // Avatar với viền active
                    Box(modifier = Modifier.size(44.dp)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AvatarColors[(user.id - 1).coerceIn(0, AvatarColors.lastIndex)])
                                .then(
                                    if (user.id == selectedId) Modifier.border(2.5.dp, Color(0xFF0288D1), CircleShape)
                                    else Modifier.border(1.5.dp, Color(0xFF424242), CircleShape)
                                ),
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
                                    text = user.name.first().uppercase(),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = user.name,
                        fontSize = 10.sp,
                        fontWeight = if (user.id == selectedId) FontWeight.Bold else FontWeight.Normal,
                        color = if (user.id == selectedId) Color.White else Color.Gray,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}



/** Avatar nhỏ hiển thị ảnh đại diện hoặc vòng tròn màu + chữ cái. */
@Composable
private fun MemberAvatarSmall(user: User, size: Int = 36) {
    val colorIndex = (user.id - 1).coerceIn(0, AvatarColors.lastIndex)
    val bgColor = AvatarColors[colorIndex]
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(bgColor),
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
                text = user.name.first().uppercase(),
                fontSize = (size * 0.45f).sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun MetricItem(label: String, value: String) {
    Column(modifier = Modifier.width(150.dp)) {
        Text(label, color = Color.Gray, fontSize = 12.sp)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// ========================================================================
//  WEIGHT GOAL CARD
// ========================================================================

@Composable
private fun WeightGoalCard(
    goals: List<com.example.fitlocket.data.model.WeightGoal>,
    currentWeight: Double?,
    userId: Int,
    onSetGoal: (target: Double, start: Double, note: String, targetDate: Long?) -> Unit,
    onDeleteGoal: (com.example.fitlocket.data.model.WeightGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGoal = goals.firstOrNull { it.isActive }
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        WeightGoalDialog(
            currentWeight = currentWeight ?: 60.0,
            onSave = { target, start, note, date ->
                onSetGoal(target, start, note, date)
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "🎯 Mục tiêu cân nặng",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Đặt mục tiêu và theo dõi tiến độ",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(20.dp))

        if (activeGoal != null) {
            // ─── ACTIVE GOAL PROGRESS ───
            val startW = activeGoal.startWeight
            val targetW = activeGoal.targetWeight
            val currentW = currentWeight ?: startW
            val totalDiff = targetW - startW
            val progressDiff = currentW - startW
            val progress = if (totalDiff != 0.0) {
                (progressDiff / totalDiff).toFloat().coerceIn(0f, 1f)
            } else 0.5f

            val isLosing = targetW < startW // Giảm cân
            val progressText = if (isLosing) {
                if (currentW <= targetW) "✅ Đã đạt mục tiêu!"
                else "Còn ${String.format("%.1f", currentW - targetW)} kg nữa"
            } else {
                if (currentW >= targetW) "✅ Đã đạt mục tiêu!"
                else "Còn ${String.format("%.1f", targetW - currentW)} kg nữa"
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Goal info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Mục tiêu hiện tại",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${String.format("%.1f", targetW)} kg",
                                color = FitLocketTheme.colors.workout,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        if (activeGoal.targetDate != null) {
                            val sdf = remember {
                                java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault())
                            }
                            Text(
                                text = "📅 ${sdf.format(java.util.Date(activeGoal.targetDate))}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Progress bar
                    val animatedProgress by animateFloatAsState(
                        targetValue = progress,
                        animationSpec = tween(1000),
                        label = "goalProgress"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isLosing) Color(0xFF0288D1) else FitLocketTheme.colors.workout
                                )
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    // Start / Current / Target labels
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${String.format("%.1f", startW)} kg",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${String.format("%.1f", currentW)} kg",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${String.format("%.1f", targetW)} kg",
                            color = FitLocketTheme.colors.workout,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = progressText,
                        color = if (progressText.startsWith("✅")) FitLocketTheme.colors.success else MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )

                    if (activeGoal.note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = activeGoal.note,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showDialog = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("Mục tiêu mới", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = { onDeleteGoal(activeGoal) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Xoá", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        } else {
            // ─── NO ACTIVE GOAL ───
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🎯", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Chưa có mục tiêu cân nặng",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Đặt mục tiêu để theo dõi tiến độ giảm/tăng cân",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { showDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "ĐẶT MỤC TIÊU",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // ─── GOAL HISTORY ───
        if (goals.size > 1) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Lịch sử mục tiêu",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            goals.filter { !it.isActive }.forEach { goal ->
                val sdf = remember {
                    java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎯", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${String.format("%.1f", goal.startWeight)} → ${String.format("%.1f", goal.targetWeight)} kg",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = sdf.format(java.util.Date(goal.startDate)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(40.dp))
    }
}

// ========================================================================
//  WEIGHT GOAL DIALOG
// ========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightGoalDialog(
    currentWeight: Double,
    onSave: (target: Double, start: Double, note: String, targetDate: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var targetText by remember { mutableStateOf(String.format("%.1f", currentWeight)) }
    var startText by remember { mutableStateOf(String.format("%.1f", currentWeight)) }
    var noteText by remember { mutableStateOf("") }
    var hasTargetDate by remember { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000 // 90 days
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🎯", fontSize = 36.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Đặt mục tiêu cân nặng",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = startText,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) startText = it },
                    label = { Text("Cân nặng hiện tại (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = targetText,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) targetText = it },
                    label = { Text("Cân nặng mục tiêu (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Ghi chú (không bắt buộc)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                // Target date toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Switch(
                        checked = hasTargetDate,
                        onCheckedChange = { hasTargetDate = it },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Đặt ngày hoàn thành",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp
                    )
                }

                if (hasTargetDate) {
                    Spacer(Modifier.height(8.dp))
                    DatePicker(state = datePickerState)
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Huỷ", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val target = targetText.toDoubleOrNull() ?: return@Button
                            val start = startText.toDoubleOrNull() ?: return@Button
                            val date = if (hasTargetDate) datePickerState.selectedDateMillis else null
                            onSave(target, start, noteText.trim(), date)
                        },
                        enabled = targetText.toDoubleOrNull() != null && startText.toDoubleOrNull() != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Lưu", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
