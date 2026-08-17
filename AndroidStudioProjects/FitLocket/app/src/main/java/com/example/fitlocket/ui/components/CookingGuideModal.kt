package com.example.fitlocket.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.data.model.CookingStep
import com.example.fitlocket.data.model.Ingredient
import com.example.fitlocket.data.model.Recipe
import com.example.fitlocket.ui.viewmodel.AiChatState
import com.example.fitlocket.ui.viewmodel.AiViewModel
import com.example.fitlocket.utils.CookingSoundManager
import com.example.fitlocket.utils.PortionScaler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookingGuideModal(
    state: AiChatState,
    aiViewModel: AiViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val soundManager = remember(context) { CookingSoundManager(context) }

    // Quản lý giải phóng tài nguyên âm thanh/vibration an toàn theo Android Lifecycle
    DisposableEffect(soundManager) {
        onDispose {
            soundManager.release()
        }
    }

    // Phát âm thanh & rung khi đếm ngược kết thúc
    LaunchedEffect(state.isTimerCompleted) {
        if (state.isTimerCompleted) {
            soundManager.playCompletionChimeAndVibrate()
        }
    }

    val selectedRecipe = state.selectedRecipe ?: state.parsedRecipes.firstOrNull()

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 24.dp),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 16.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = selectedRecipe?.title ?: "Hướng dẫn Nấu ăn Interactive",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Đóng")
                        }
                    }
                }

                // Recipe selector if multiple recipes exist
                if (state.parsedRecipes.size > 1) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.parsedRecipes) { recipe ->
                            val isSelected = recipe.id == selectedRecipe?.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { aiViewModel.selectRecipe(recipe) },
                                label = { Text(recipe.title) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }
                }

                // Mode Toggle Tabs: General Overview vs Focus Cooking Guide Mode
                TabRow(
                    selectedTabIndex = if (state.isFocusCookingMode) 1 else 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tab(
                        selected = !state.isFocusCookingMode,
                        onClick = { aiViewModel.toggleFocusCookingMode(false) },
                        text = { Text("Chuẩn bị & Khẩu phần", fontWeight = FontWeight.SemiBold) },
                        icon = { Icon(Icons.Default.Checklist, contentDescription = null) }
                    )
                    Tab(
                        selected = state.isFocusCookingMode,
                        onClick = { aiViewModel.toggleFocusCookingMode(true) },
                        text = { Text("Chế độ Nấu tập trung", fontWeight = FontWeight.SemiBold) },
                        icon = { Icon(Icons.Default.PlayCircle, contentDescription = null) }
                    )
                }

                if (selectedRecipe == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Chưa có thông tin công thức.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    if (state.isFocusCookingMode) {
                        // Focus Cooking Guide Mode UI
                        FocusCookingGuideModeView(
                            recipe = selectedRecipe,
                            state = state,
                            aiViewModel = aiViewModel,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        // Interactive Overview UI: Portion Scaler, Prep Checklist, One-Tap Calorie Log
                        InteractiveOverviewView(
                            recipe = selectedRecipe,
                            state = state,
                            aiViewModel = aiViewModel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Floating Timer Bar at Bottom (shown when timer is active and user is not in focus step mode or scrolling)
            if (state.timerTotalSeconds > 0 && state.activeTimerStepNumber != null) {
                FloatingTimerBar(
                    state = state,
                    aiViewModel = aiViewModel,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

/**
 * Màn hình tổng quan tương tác: Điều chỉnh khẩu phần (Portion Scaling), Checklist nguyên liệu, Ghi nhận Calo 1-tap.
 */
@Composable
private fun InteractiveOverviewView(
    recipe: Recipe,
    state: AiChatState,
    aiViewModel: AiViewModel,
    modifier: Modifier = Modifier
) {
    var selectedMealType by remember { mutableStateOf("LUNCH") }
    var isMealDropdownExpanded by remember { mutableStateOf(false) }

    val totalPreparedCount = recipe.ingredients.count { state.prepChecklist[it.id] == true }
    val totalIngredientsCount = recipe.ingredients.size
    val prepProgress = (if (totalIngredientsCount > 0) totalPreparedCount.toFloat() / totalIngredientsCount else 0f).let { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) }

    val scaledCalories = PortionScaler.scaleCalories(
        if (recipe.totalCalories > 0.0) recipe.totalCalories else 350.0,
        state.portionMultiplier
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Section 1: Portion Scaling Control (Khẩu phần & Calo)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Điều chỉnh Khẩu phần (Portion Scaler)",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Portion Chips (0.5x, 1x, 1.5x, 2x)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { chipMult ->
                            val isSelected = kotlin.math.abs(state.portionMultiplier - chipMult) < 0.05f
                            FilterChip(
                                selected = isSelected,
                                onClick = { aiViewModel.setPortionMultiplier(chipMult) },
                                label = { Text("${chipMult}x", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Target Calorie Input field
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = state.customTargetCaloriesText,
                            onValueChange = { aiViewModel.setTargetCaloriesText(it) },
                            label = { Text("Calo mục tiêu (kcal)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("TỔNG CALO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    text = "$scaledCalories kcal",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Interactive Ingredient Prep Checklist
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Checklist Nguyên liệu chuẩn bị",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$totalPreparedCount / $totalIngredientsCount đã chuẩn bị",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                val allDone = totalPreparedCount == totalIngredientsCount
                                aiViewModel.setAllIngredientsPrep(recipe, !allDone)
                            }
                        ) {
                            Text(if (totalPreparedCount == totalIngredientsCount) "Bỏ chọn tất cả" else "Chọn tất cả")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { prepProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))

                    if (recipe.ingredients.isEmpty()) {
                        Text(
                            text = "Không có nguyên liệu cụ thể được liệt kê.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        recipe.ingredients.forEach { ingredient ->
                            val isChecked = state.prepChecklist[ingredient.id] == true
                            val scaledQty = PortionScaler.scaleQuantity(ingredient.baseQuantity, state.portionMultiplier)
                            val formattedQty = PortionScaler.formatQuantity(scaledQty)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { aiViewModel.toggleIngredientPrep(ingredient.id) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { aiViewModel.toggleIngredientPrep(ingredient.id) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = ingredient.name,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    modifier = Modifier.weight(1f),
                                    style = androidx.compose.ui.text.TextStyle(
                                        textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (isChecked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$formattedQty ${ingredient.unit}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 3: One-Tap Calorie Logging (Ghi nhận vào Nhật ký Calo)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Ghi nhận Dinh dưỡng",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Dropdown or choice chips for meal type
                        listOf("BREAKFAST" to "Bữa Sáng", "LUNCH" to "Bữa Trưa", "DINNER" to "Bữa Tối", "SNACK" to "Bữa Phụ").forEach { (typeKey, label) ->
                            val isSelected = selectedMealType == typeKey
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedMealType = typeKey },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            aiViewModel.logRecipeCalories(recipe, state.portionMultiplier, selectedMealType)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Thêm vào Nhật ký Calo ($scaledCalories kcal)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    // Success notification banner
                    if (state.calorieLogSuccessMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFF4CAF50),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = state.calorieLogSuccessMessage,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { aiViewModel.clearCalorieLogSuccessMessage() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Focus Mode Shortcut
        item {
            Button(
                onClick = { aiViewModel.toggleFocusCookingMode(true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Bắt đầu Nấu ăn Step-by-Step", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Chế độ Nấu ăn Tập trung (Focus Cooking Guide Mode) - Card / Carousel các bước nấu ăn.
 */
@Composable
private fun FocusCookingGuideModeView(
    recipe: Recipe,
    state: AiChatState,
    aiViewModel: AiViewModel,
    modifier: Modifier = Modifier
) {
    val steps = recipe.steps.ifEmpty {
        listOf(
            CookingStep(stepNumber = 1, instruction = "Nấu ăn", description = "Thực hiện nấu theo hướng dẫn của AI: ${recipe.description}")
        )
    }
    val maxIndex = (steps.size - 1).coerceAtLeast(0)
    val currentIndex = state.currentStepIndex.coerceIn(0, maxIndex)
    val currentStep = steps.getOrNull(currentIndex) ?: CookingStep(stepNumber = 1, instruction = "Nấu ăn", description = "Thực hiện nấu theo hướng dẫn của AI: ${recipe.description}")

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Step Indicator & Progress Header
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "BƯỚC ${currentStep.stepNumber} / ${steps.size}",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            val stepProgress = (if (steps.isNotEmpty()) (currentIndex + 1).toFloat() / steps.size else 0f).let { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) }
            LinearProgressIndicator(
                progress = { stepProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(16.dp))

        // Large Focus Step Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    if (currentStep.title.isNotBlank()) {
                        Text(
                            text = currentStep.title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        text = currentStep.description,
                        fontSize = 18.sp,
                        lineHeight = 28.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Countdown Timer Widget for current step
                if (currentStep.timeMinutes != null && currentStep.timeMinutes > 0) {
                    Spacer(Modifier.height(16.dp))
                    StepTimerWidget(
                        timeMinutes = currentStep.timeMinutes,
                        stepNumber = currentStep.stepNumber,
                        state = state,
                        aiViewModel = aiViewModel
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Navigation Control Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { aiViewModel.previousCookingStep() },
                enabled = currentIndex > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Bước trước", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.width(16.dp))

            Button(
                onClick = {
                    if (currentIndex < steps.size - 1) {
                        aiViewModel.nextCookingStep()
                    } else {
                        aiViewModel.toggleFocusCookingMode(false)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (currentIndex == steps.size - 1) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (currentIndex == steps.size - 1) "Hoàn tất nấu" else "Bước tiếp",
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = if (currentIndex == steps.size - 1) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null
                )
            }
        }
    }
}

/**
 * Widget đếm ngược thời gian nấu ăn tích hợp cho từng bước.
 */
@Composable
private fun StepTimerWidget(
    timeMinutes: Int,
    stepNumber: Int,
    state: AiChatState,
    aiViewModel: AiViewModel
) {
    val isTimerActiveForThisStep = state.activeTimerStepNumber == stepNumber
    val secondsRemaining = if (isTimerActiveForThisStep) state.timerSecondsRemaining else timeMinutes * 60
    val totalSeconds = if (isTimerActiveForThisStep) state.timerTotalSeconds else timeMinutes * 60
    val isRunning = isTimerActiveForThisStep && state.isTimerRunning

    val mins = secondsRemaining / 60
    val secs = secondsRemaining % 60
    val timeFormatted = String.format("%02d:%02d", mins, secs)
    val progress = (if (totalSeconds > 0) secondsRemaining.toFloat() / totalSeconds else 0f).let { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(48.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    Icon(
                        Icons.Default.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Thời gian thực hiện: $timeMinutes phút",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = timeFormatted,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isRunning) {
                    IconButton(
                        onClick = {
                            if (isTimerActiveForThisStep && secondsRemaining > 0) {
                                aiViewModel.resumeStepTimer()
                            } else {
                                aiViewModel.startStepTimer(timeMinutes, stepNumber)
                            }
                        }
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Bắt đầu", tint = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    IconButton(onClick = { aiViewModel.pauseStepTimer() }) {
                        Icon(Icons.Default.Pause, contentDescription = "Tạm dừng", tint = MaterialTheme.colorScheme.secondary)
                    }
                }

                if (isTimerActiveForThisStep) {
                    IconButton(onClick = { aiViewModel.resetStepTimer() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Đặt lại", tint = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

/**
 * Floating Timer Bar nổi ở góc dưới khi đếm ngược đang chạy.
 */
@Composable
private fun FloatingTimerBar(
    state: AiChatState,
    aiViewModel: AiViewModel,
    modifier: Modifier = Modifier
) {
    val secs = state.timerSecondsRemaining
    val mins = secs / 60
    val secsRem = secs % 60
    val timeText = String.format("%02d:%02d", mins, secsRem)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Đang đếm ngược (Bước ${state.activeTimerStepNumber ?: 1})",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = timeText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.isTimerRunning) {
                    IconButton(onClick = { aiViewModel.pauseStepTimer() }) {
                        Icon(Icons.Default.Pause, contentDescription = "Tạm dừng", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                } else {
                    IconButton(onClick = { aiViewModel.resumeStepTimer() }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Tiếp tục", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                IconButton(onClick = { aiViewModel.resetStepTimer() }) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}
