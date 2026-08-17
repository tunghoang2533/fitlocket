package com.example.fitlocket.ui.screen

import android.content.ContentValues
import android.provider.MediaStore
import android.os.Build
import android.os.Environment
import android.net.Uri
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.fitlocket.data.model.MediaPost
import com.example.fitlocket.ui.viewmodel.LocketViewModel
import com.example.fitlocket.ui.viewmodel.TimelineEntry
import com.example.fitlocket.ui.viewmodel.FitViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fitlocket.ui.theme.FitLocketTheme
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocketDiaryScreen(viewModel: LocketViewModel = viewModel()) {
    val fitViewModel: FitViewModel = viewModel()
    val fitUiState by fitViewModel.uiState.collectAsStateWithLifecycle()
    val showAppTour = fitUiState.showAppTour
    val tourStep = fitUiState.tourStep

    val uiState by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCameraSheet by remember { mutableStateOf(false) }
    var cameraFabBounds by remember { mutableStateOf<Rect?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var editingPost by remember { mutableStateOf<MediaPost?>(null) }
    var viewingPhotoPost by remember { mutableStateOf<MediaPost?>(null) }

    // Nút back vật lý: ưu tiên đóng photo viewer > camera sheet, không thoát app
    BackHandler(enabled = viewingPhotoPost != null || showCameraSheet) {
        when {
            viewingPhotoPost != null -> viewingPhotoPost = null
            showCameraSheet -> showCameraSheet = false
        }
    }

    // Dialog chọn lịch tháng đầy đủ
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.selectedDate
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val localDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        viewModel.onDateSelected(localDate)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Hủy") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color(0xFFE3F2FD), // Màu Sky Blue sáng
            floatingActionButton = {
                if (viewingPhotoPost == null) {
                    // Nút Camera hình tròn lớn ở chính giữa mép dưới
                    FloatingActionButton(
                        onClick = { showCameraSheet = true },
                        shape = CircleShape,
                        containerColor = Color.White,
                        contentColor = Color(0xFF0288D1),
                        modifier = Modifier
                            .size(80.dp)
                            .offset(y = 20.dp)
                            .onGloballyPositioned { coordinates ->
                                cameraFabBounds = coordinates.boundsInRoot()
                            },
                        elevation = FloatingActionButtonDefaults.elevation(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Chụp ảnh",
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            },
            floatingActionButtonPosition = FabPosition.Center
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
            ) {
                // 1. Phần Đầu (Header) & Calendar
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            val greeting = remember {
                                val cal = Calendar.getInstance()
                                val hour = cal.get(Calendar.HOUR_OF_DAY)
                                when (hour) {
                                    in 5..11 -> "Chào buổi sáng ☀️"
                                    in 12..17 -> "Chào buổi chiều 🌤️"
                                    in 18..21 -> "Chào buổi tối 🌆"
                                    else -> "Chúc ngủ ngon 🌙"
                                }
                            }
                            Text(
                                text = greeting,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF01579B)
                            )
                            Text(
                                text = "Ghi lại những khoảnh khắc đáng nhớ của bạn",
                                fontSize = 14.sp,
                                color = Color(0xFF0277BD).copy(alpha = 0.8f)
                            )
                        }
                        
                        // Nút mở lịch tháng
                        IconButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.5f))
                                .size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Lịch tháng",
                                tint = Color(0xFF0288D1),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Danh sách ngày trong tuần dạng ngang
                    DiaryCalendarWeekRow(
                        selectedDate = uiState.selectedDate,
                        onDateSelected = { date -> viewModel.onDateSelected(date) }
                    )
                }

                // 2. Nội dung chính: Danh sách các bài đăng (Timeline)
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp),
                    color = Color.White,
                    tonalElevation = 2.dp
                ) {
                    if (uiState.timelineEntries.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(bottom = 100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                // Illustration icon
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE3F2FD)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("📸", fontSize = 48.sp)
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "Chưa có khoảnh khắc nào",
                                    color = Color(0xFF01579B),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Chụp bức ảnh đầu tiên và lưu lại\nnhững kỷ niệm đáng nhớ của bạn!",
                                    color = Color(0xFF0277BD).copy(alpha = 0.5f),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Button(
                                    onClick = { showCameraSheet = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0288D1)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(horizontal = 24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Bắt đầu chụp ảnh",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 120.dp, start = 24.dp, end = 24.dp, top = 32.dp)
                        ) {
                            itemsIndexed(uiState.timelineEntries, key = { index, entry -> "${entry.id}_$index" }) { index, entry ->
                                TimelineEntryItem(
                                    entry = entry,
                                    onEditCaption = { post -> editingPost = post },
                                    onViewPhoto = { post -> viewingPhotoPost = post }
                                )
                            }
                        }
                    }
                }
            }
        }

        // ─── PHOTO VIEWER OVERLAY ───
        viewingPhotoPost?.let { post ->
            val emojiPattern = remember { Regex("""^\[(.*?)]\s*(.*)$""") }
            val matchResult = remember(post.caption) { emojiPattern.find(post.caption) }
            val displayCaption = matchResult?.groups?.get(2)?.value ?: post.caption
            val emoji = matchResult?.groups?.get(1)?.value ?: ""
            val captionText = if (emoji.isNotEmpty() && emoji != "📸") "$emoji $displayCaption" else displayCaption
            PhotoViewerOverlay(
                imagePath = post.imagePath,
                caption = captionText.ifEmpty { "Ghi lại khoảnh khắc" },
                timestamp = post.timestamp,
                onDismiss = { viewingPhotoPost = null }
            )
        }

        // ─── DIALOG SỬA CAPTION ───
        editingPost?.let { post ->
            val emojiPattern = remember { Regex("""^\[(.*?)]\s*(.*)$""") }
            val matchResult = remember(post.caption) { emojiPattern.find(post.caption) }
            val displayCaption = matchResult?.groups?.get(2)?.value ?: post.caption
            val emoji = matchResult?.groups?.get(1)?.value ?: "📸"
            EditCaptionDialog(
                currentCaption = displayCaption,
                onSave = { newCaption ->
                    val finalCaption = "[$emoji] $newCaption"
                    viewModel.editPostCaption(post.id, finalCaption)
                    editingPost = null
                },
                onDismiss = { editingPost = null }
            )
        }

        // Overlay Camera (BottomSheet)
        if (showCameraSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCameraSheet = false },
                sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background
            ) {
                CameraViewContent(
                    viewModel = viewModel,
                    onDone = { showCameraSheet = false }
                )
            }
        }

        // ─── GAME-STYLE TOUR OVERLAY FOR STEP 2 ───
        GameTourOverlay(
            visible = showAppTour && tourStep == 2 && !showCameraSheet,
            stepData = TourStepData(
                stepNumber = 2,
                totalSteps = 5,
                emoji = "📸",
                title = "Nhật ký hình thể",
                description = "Nhấn vào nút Máy ảnh bên dưới để bắt đầu chụp ảnh vóc dáng hoặc bữa ăn và lưu nhật ký.",
                actionLabel = "📷 Chụp thử!",
                action = {
                    showCameraSheet = true
                },
                spotlightArea = SpotlightArea.BOTTOM_RIGHT
            ),
            onNext = { fitViewModel.nextTourStep() },
            onBack = { fitViewModel.prevTourStep() },
            onSkip = { fitViewModel.skipTour() },
            spotlightRect = cameraFabBounds
        )
    }
}

@Composable
fun DiaryCalendarWeekRow(selectedDate: LocalDate, onDateSelected: (LocalDate) -> Unit) {
    val days = remember {
        val today = LocalDate.now()
        // Hiển thị dải ngày từ 1 tháng trước đến 1 tháng sau để vuốt thoải mái
        (-30..30).map { today.plusDays(it.toLong()) }
    }
    
    // Tìm vị trí của ngày đang chọn để scroll tới đó
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = 27)

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(days, key = { it.toEpochDay() }) { date ->
            val isSelected = date == selectedDate
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) Color(0xFF0288D1) else Color.Transparent)
                    .clickable { onDateSelected(date) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("vi")).uppercase(),
                    fontSize = 11.sp,
                    color = if (isSelected) Color.White else Color(0xFF0277BD).copy(alpha = 0.6f),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                // Vòng tròn bao quanh số ngày nếu được chọn
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White.copy(alpha = 0.2f) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = date.dayOfMonth.toString().padStart(2, '0'),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) Color.White else Color(0xFF01579B)
                    )
                }
            }
        }
    }
}

@Composable
fun TimelineEntryItem(
    entry: TimelineEntry,
    onEditCaption: (MediaPost) -> Unit = {},
    onViewPhoto: (MediaPost) -> Unit = {}
) {
    val photo = entry as TimelineEntry.Photo
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val timeString = timeFormat.format(Date(photo.timestamp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Cột thời gian và Đường line dọc
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(60.dp)
        ) {
            Text(timeString, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            Box(Modifier.weight(1f).width(1.5.dp).background(Color(0xFFE3F2FD)))
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0288D1))
                    .border(2.dp, Color.White, CircleShape)
            )
            Box(Modifier.weight(1f).width(1.5.dp).background(Color(0xFFE3F2FD)))
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Nội dung: Emoji, Caption và Thumbnail
        val captionRaw = photo.post.caption
        val emojiPattern = remember { Regex("""^\[(.*?)]\s*(.*)$""") }
        val matchResult = remember(captionRaw) { emojiPattern.find(captionRaw) }
        val emoji = matchResult?.groups?.get(1)?.value ?: "📸"
        val displayCaption = matchResult?.groups?.get(2)?.value ?: captionRaw

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 24.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = displayCaption.ifEmpty { "Ghi lại khoảnh khắc" },
                modifier = Modifier
                    .weight(1f)
                    .clickable { onEditCaption(photo.post) },
                fontSize = 16.sp,
                color = Color.DarkGray,
                fontWeight = FontWeight.Medium
            )
            AsyncImage(
                model = photo.post.imagePath,
                contentDescription = null,
                modifier = Modifier
                    .size(width = 85.dp, height = 55.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onViewPhoto(photo.post) },
                contentScale = ContentScale.Crop
            )
        }
    }
}

// ========================================================================
//  FULL-SCREEN PHOTO VIEWER
// ========================================================================

@Composable
private fun PhotoViewerOverlay(
    imagePath: String,
    caption: String,
    timestamp: Long,
    onDismiss: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault()) }
    val timeString = remember(timestamp) { timeFormat.format(Date(timestamp)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            // Photo full-screen
            AsyncImage(
                model = imagePath,
                contentDescription = caption,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onDismiss), // Chặn click từ Box khi click vào ảnh? Không, clickable ở Box sẽ bắt. Thêm clickable riêng để override.
                contentScale = ContentScale.Fit
            )

            // Close button — top-right
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(44.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Đóng",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Info bar — bottom
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth(),
                color = Color.Black.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = caption,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = timeString,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

// ========================================================================
//  EDIT CAPTION DIALOG
// ========================================================================

@Composable
private fun EditCaptionDialog(
    currentCaption: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(currentCaption) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("✏️", fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Chỉnh sửa mô tả",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = Color(0xFF0288D1),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedLabelColor = Color(0xFF0288D1),
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = Color(0xFF0288D1)
                    ),
                    singleLine = false,
                    maxLines = 3,
                    placeholder = { Text("Nhập mô tả...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) }
                )

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        border = BorderStroke(1.dp, Color(0xFF424242))
                    ) { Text("Huỷ") }

                    Button(
                        onClick = { onSave(text.trim()) },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0288D1),
                            disabledContainerColor = Color(0xFF424242)
                        )
                    ) { Text("Lưu", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ========================================================================
//  CAMERA VIEW
// ========================================================================

@Composable
fun CameraViewContent(viewModel: LocketViewModel, onDone: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }

    val cameraSelector = remember(lensFacing) {
        CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()
    }

    // Dùng DisposableEffect để tự động unbind camera khi composable bị dispose
    // (tránh leak camera resource khi ModalBottomSheet đóng/mở lại)
    DisposableEffect(cameraSelector) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var cameraProvider: ProcessCameraProvider? = null
        var isDisposed = false
        cameraProviderFuture.addListener({
            if (!isDisposed) {
                try {
                    val provider = cameraProviderFuture.get()
                    cameraProvider = provider
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageCapture)
                } catch (e: Exception) {
                    Log.e("LocketDiaryScreen", "Failed to bind camera lifecycle", e)
                }
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            isDisposed = true
            cameraProvider?.unbindAll()
        }
    }

    Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).padding(20.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Color.DarkGray)) {
            AndroidView({ previewView }, Modifier.fillMaxSize())
            if (uiState.capturedImageUri == null) {
                // Nút chụp ảnh
                IconButton(
                    onClick = {
                        var tempFile: File? = null
                        val outputOptions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val contentValues = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, "fitlocket_${System.currentTimeMillis()}.jpg")
                                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/FitLocket")
                            }
                            ImageCapture.OutputFileOptions.Builder(
                                context.contentResolver,
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                contentValues
                            ).build()
                        } else {
                            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                            val fitLocketDir = File(picturesDir, "FitLocket").apply { mkdirs() }
                            val file = File(fitLocketDir, "fitlocket_${System.currentTimeMillis()}.jpg")
                            tempFile = file
                            ImageCapture.OutputFileOptions.Builder(file).build()
                        }

                        imageCapture.takePicture(
                            outputOptions,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    val uri = output.savedUri ?: tempFile?.let { file ->
                                        android.media.MediaScannerConnection.scanFile(
                                            context,
                                            arrayOf(file.absolutePath),
                                            arrayOf("image/jpeg")
                                        ) { _, _ -> }
                                        Uri.fromFile(file)
                                    }
                                    uri?.let { viewModel.onImageCaptured(it) }
                                }
                                override fun onError(e: ImageCaptureException) {}
                            }
                        )
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp).size(75.dp).background(Color.White, CircleShape)
                ) {
                    Icon(Icons.Default.CameraAlt, null, tint = Color.Black, modifier = Modifier.size(32.dp))
                }

                // Nút xoay camera
                IconButton(
                    onClick = {
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else {
                            CameraSelector.LENS_FACING_BACK
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp, end = 24.dp)
                        .size(50.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = "Xoay camera",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                Box(Modifier.fillMaxSize()) {
                    AsyncImage(uiState.capturedImageUri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    // Nút chụp lại (góc trên-phải)
                    IconButton(
                        onClick = { viewModel.retakePhoto() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(44.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Chụp lại",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Chọn emoji cảm xúc
            var showEmojiMenu by remember { mutableStateOf(false) }
            val emojis = listOf("📸", "😊", "🥰", "🤩", "💪", "🥗", "🍕", "😴", "😭", "😡")
            
            Box {
                IconButton(
                    onClick = { showEmojiMenu = true },
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        )
                ) {
                    Text(text = uiState.selectedEmoji, fontSize = 24.sp)
                }
                
                DropdownMenu(
                    expanded = showEmojiMenu,
                    onDismissRequest = { showEmojiMenu = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            emojis.take(5).forEach { emoji ->
                                Text(
                                    text = emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier
                                        .clickable {
                                            viewModel.onEmojiSelected(emoji)
                                            showEmojiMenu = false
                                        }
                                        .padding(8.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            emojis.drop(5).take(5).forEach { emoji ->
                                Text(
                                    text = emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier
                                        .clickable {
                                            viewModel.onEmojiSelected(emoji)
                                            showEmojiMenu = false
                                        }
                                        .padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))

            OutlinedTextField(
                value = uiState.currentCaption,
                onValueChange = { viewModel.onCaptionChange(it) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Bạn đang thấy thế nào?") },
                shape = RoundedCornerShape(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            FilledIconButton(
                onClick = { viewModel.uploadPost(); onDone() },
                enabled = uiState.capturedImageUri != null,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, null)
            }
        }
    }
}


