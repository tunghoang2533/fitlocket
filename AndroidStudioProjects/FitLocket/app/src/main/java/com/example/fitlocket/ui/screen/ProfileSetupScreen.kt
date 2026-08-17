package com.example.fitlocket.ui.screen

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fitlocket.data.model.User
import com.example.fitlocket.ui.viewmodel.FitViewModel
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    viewModel: FitViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("user_birthdays", Context.MODE_PRIVATE) }

    // Form state
    var name by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("25") }
    var isMale by remember { mutableStateOf(true) }
    var goal by remember { mutableStateOf("Cải thiện sức khỏe") }
    var avatarPath by remember { mutableStateOf<String?>(null) }
    var neckCm by remember { mutableStateOf("") }
    var waistCm by remember { mutableStateOf("") }
    var hipCm by remember { mutableStateOf("") }
    var savedSuccess by remember { mutableStateOf(false) }

    // Dialog state
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showSkipWarning by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    var showNameDialog by remember { mutableStateOf(false) }
    var showHeightDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf("") }
    var tempHeight by remember { mutableStateOf("") }
    var tempGoal by remember { mutableStateOf("") }

    // Image launchers
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            avatarPath = saveAvatarToStorage(context, it)
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            avatarPath = saveAvatarToStorage(context, uri)
        }
    }

    // Calendar for birthday
    val sdf = remember { java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()) }
    val calendar = remember {
        Calendar.getInstance().apply {
            add(Calendar.YEAR, -25)
        }
    }
    var birthDateCal by remember { mutableStateOf(calendar) }
    val birthDateString = remember(birthDateCal) {
        sdf.format(birthDateCal.time)
    }

    // Dialog chọn ảnh đại diện
    if (showAvatarPicker) {
        AlertDialog(
            onDismissRequest = { showAvatarPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Chọn ảnh đại diện", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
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
                    ) { Text("📷 Chụp ảnh", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp) }
                    TextButton(
                        onClick = {
                            showAvatarPicker = false
                            galleryLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("🖼️ Chọn từ thư viện", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp) }
                }
            },
            confirmButton = {}
        )
    }

    // Dialog cảnh báo bỏ qua
    if (showSkipWarning) {
        AlertDialog(
            onDismissRequest = { showSkipWarning = false },
            title = { Text("Cảnh báo chỉ số cân", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Nếu bỏ qua thiết lập thông tin chiều cao, giới tính và tuổi, các chỉ số phân tích cơ thể (BIA) khi sử dụng cân thông minh như BMI, tỷ lệ mỡ, khối lượng cơ... có thể bị tính toán sai lệch hoặc không chính xác.\n\nBạn có chắc chắn muốn bỏ qua?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSkipWarning = false
                    // Lưu thông tin người dùng mặc định
                    val defaultUser = User(
                        name = "Người dùng",
                        height = 170.0,
                        actualAge = 25,
                        gender = "NAM",
                        goal = "Cải thiện sức khỏe",
                        avatar = null,
                        neckCircumference = null,
                        waistCircumference = null,
                        hipCircumference = null
                    )
                    viewModel.saveUser(defaultUser)
                    viewModel.startTour()
                }) {
                    Text("Vẫn bỏ qua", color = Color(0xFFF44336), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSkipWarning = false }) {
                    Text("Tiếp tục thiết lập", color = Color(0xFF0288D1), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Name dialog
    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Nhập tên của bạn") },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("Tên") },
                    singleLine = true,
                    colors = editFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (tempName.isNotBlank()) {
                        name = tempName.trim()
                        showNameDialog = false
                    }
                }) { Text("Đồng ý") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Hủy") }
            }
        )
    }

    // Height dialog
    if (showHeightDialog) {
        AlertDialog(
            onDismissRequest = { showHeightDialog = false },
            title = { Text("Nhập chiều cao") },
            text = {
                OutlinedTextField(
                    value = tempHeight,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) tempHeight = it },
                    label = { Text("Chiều cao (cm)") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = editFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (tempHeight.toDoubleOrNull() != null) {
                        height = tempHeight
                        showHeightDialog = false
                    }
                }) { Text("Đồng ý") }
            },
            dismissButton = {
                TextButton(onClick = { showHeightDialog = false }) { Text("Hủy") }
            }
        )
    }

    // Goal dialog
    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Nhập mục tiêu") },
            text = {
                OutlinedTextField(
                    value = tempGoal,
                    onValueChange = { tempGoal = it },
                    label = { Text("Mục tiêu") },
                    singleLine = true,
                    colors = editFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    goal = tempGoal.trim()
                    showGoalDialog = false
                }) { Text("Đồng ý") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Hủy") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5))) {
        // ─── TOP APP BAR ───
        TopAppBar(
            title = { Text("Thông tin của tôi", fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)) },
            actions = {
                TextButton(onClick = { showSkipWarning = true }) {
                    Text("Bỏ qua", color = Color(0xFF0288D1), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onSignOut) {
                    Text("Đăng xuất", color = Color(0xFFF44336), fontWeight = FontWeight.Bold)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )

        // ─── FORM ───
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Card thông tin chính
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
                                    .background(Color(0xFF0288D1)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarPath != null) {
                                    val path = avatarPath
                                    if (path != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(File(path))
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "Avatar",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "?",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        },
                        onClick = { showAvatarPicker = true }
                    )
                    if (avatarPath != null) {
                        TextButton(
                            onClick = { avatarPath = null },
                            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                        ) { Text("Xoá ảnh", color = Color(0xFFF44336), fontSize = 12.sp) }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Tên
                    InfoFieldRow(
                        label = "Tên",
                        value = name.ifEmpty { "Chưa điền" },
                        onClick = {
                            tempName = name
                            showNameDialog = true
                        }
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
                        value = "$birthDateString ($age tuổi)",
                        onClick = {
                            val dialog = android.app.DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val newCal = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                    }
                                    birthDateCal = newCal

                                    val today = Calendar.getInstance()
                                    var calculatedAge = today.get(Calendar.YEAR) - year
                                    if (today.get(Calendar.MONTH) < month ||
                                        (today.get(Calendar.MONTH) == month && today.get(Calendar.DAY_OF_MONTH) < dayOfMonth)) {
                                        calculatedAge--
                                    }
                                    age = calculatedAge.coerceAtLeast(0).toString()
                                },
                                birthDateCal.get(Calendar.YEAR),
                                birthDateCal.get(Calendar.MONTH),
                                birthDateCal.get(Calendar.DAY_OF_MONTH)
                            )
                            dialog.show()
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Chiều cao
                    InfoFieldRow(
                        label = "Chiều cao",
                        value = if (height.isNotEmpty()) "${height.toDoubleOrNull()?.toInt() ?: height} cm" else "? cm",
                        onClick = {
                            tempHeight = height
                            showHeightDialog = true
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFF0F0F0))

                    // Mục tiêu
                    InfoFieldRow(
                        label = "Mục tiêu",
                        value = goal,
                        onClick = {
                            tempGoal = goal
                            showGoalDialog = true
                        }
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
            val isFormValid = name.isNotBlank() && height.toDoubleOrNull() != null && age.toIntOrNull() != null
            Button(
                onClick = {
                    val h = height.toDoubleOrNull() ?: return@Button
                    val a = age.toIntOrNull() ?: return@Button
                    val newUser = User(
                        id = 0,
                        name = name.trim(),
                        height = h,
                        actualAge = a,
                        gender = if (isMale) "NAM" else "NU",
                        goal = goal.trim().ifEmpty { "Cải thiện sức khỏe" },
                        avatar = avatarPath,
                        neckCircumference = neckCm.toDoubleOrNull(),
                        waistCircumference = waistCm.toDoubleOrNull(),
                        hipCircumference = hipCm.toDoubleOrNull(),
                        lastWeight = null,
                        xpPoints = 0,
                        workoutCount = 0,
                        dailyStepGoal = 10000,
                        dailyWaterGoalMl = 2000,
                        dailyCalorieGoal = 2200
                    )
                    viewModel.saveUser(newUser)
                    viewModel.startTour()
                    sharedPrefs.edit().putLong("birthday_0", birthDateCal.timeInMillis).apply()
                    savedSuccess = true
                },
                enabled = isFormValid,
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
                    text = "Hồ sơ đã được thiết lập thành công!",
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
            contentDescription = "Xem thêm",
            tint = Color(0xFFCCCCCC),
            modifier = Modifier.size(18.dp)
        )
    }
}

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

private fun saveAvatarToStorage(context: Context, sourceUri: Uri): String {
    val avatarsDir = File(context.filesDir, "avatars")
    if (!avatarsDir.exists()) avatarsDir.mkdirs()
    val fileName = "avatar_${System.currentTimeMillis()}.jpg"
    val destFile = File(avatarsDir, fileName)
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(destFile).use { output -> input.copyTo(output) }
    }
    try { context.contentResolver.delete(sourceUri, null, null) } catch (e: Exception) { android.util.Log.e("ProfileSetupScreen", "Failed to delete source Uri", e) }
    return destFile.absolutePath
}
