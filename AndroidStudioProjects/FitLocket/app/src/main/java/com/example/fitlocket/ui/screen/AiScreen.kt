package com.example.fitlocket.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.viewmodel.AiViewModel
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.FoodItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScreen(
    fitViewModel: FitViewModel = viewModel(),
    aiViewModel: AiViewModel = viewModel()
) {
    val uiState by aiViewModel.state.collectAsState()
    val fitUiState by fitViewModel.uiState.collectAsStateWithLifecycle()
    val user = fitUiState.currentUser

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0288D1), Color(0xFF00BCD4))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "MasterChef AI",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (uiState.selectedMemberName.isNotEmpty()) "Tư vấn cho ${uiState.selectedMemberName}" else "Chọn thành viên",
                            color = Color(0xFF00BCD4),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Member Selector
            if (uiState.members.isNotEmpty()) {
                MemberSelector(
                    members = uiState.members,
                    selectedId = uiState.selectedMemberId,
                    onSelect = { id, name -> aiViewModel.selectMember(id, name) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Search Bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { aiViewModel.updateSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Tìm kiếm thực phẩm...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Tìm kiếm") },
                shape = RoundedCornerShape(24.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )

            // Food Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.availableFoods, key = { it.id }) { food ->
                    FoodCard(
                        food = food,
                        onClick = { aiViewModel.addFood(food) }
                    )
                }

                if (uiState.searchQuery.isNotBlank() && uiState.availableFoods.isEmpty()) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Button(
                            onClick = { aiViewModel.addCustomFood(uiState.searchQuery) },
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("➕ Thêm \"${uiState.searchQuery}\"", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Selected Foods Bottom Panel
        if (uiState.selectedFoods.isNotEmpty()) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Nguyên liệu đã chọn",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.selectedFoods, key = { it.food.id }) { selectedFood ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedFood.food.emoji,
                                    fontSize = 24.sp
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = selectedFood.food.name,
                                    modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.background(MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
                                ) {
                                    IconButton(
                                        onClick = { 
                                            val newWeight = (selectedFood.weightGrams - 50).coerceAtLeast(0)
                                            if (newWeight == 0) {
                                                aiViewModel.removeFood(selectedFood.food.id)
                                            } else {
                                                aiViewModel.updateFoodWeight(selectedFood.food.id, newWeight)
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Giảm", modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = "${selectedFood.weightGrams}g",
                                        modifier = Modifier.width(48.dp),
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { aiViewModel.updateFoodWeight(selectedFood.food.id, selectedFood.weightGrams + 50) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Tăng", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    if (uiState.isStreaming) {
                        // ─── Streaming state: typing indicator + cancel button ───
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // 3-dot typing indicator animation
                            val infiniteTransition = rememberInfiniteTransition(label = "typingDots")
                            val dot1Alpha by infiniteTransition.animateFloat(
                                initialValue = 0.3f, targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(600, delayMillis = 0, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot1"
                            )
                            val dot2Alpha by infiniteTransition.animateFloat(
                                initialValue = 0.3f, targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(600, delayMillis = 200, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot2"
                            )
                            val dot3Alpha by infiniteTransition.animateFloat(
                                initialValue = 0.3f, targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(600, delayMillis = 400, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot3"
                            )
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text("MasterChef AI", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0288D1))
                                Spacer(Modifier.width(4.dp))
                                Text("đang", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                // Dots
                                listOf(dot1Alpha, dot2Alpha, dot3Alpha).forEach { alpha ->
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0288D1).copy(alpha = alpha))
                                    )
                                    Spacer(Modifier.width(3.dp))
                                }
                            }
                            
                            Spacer(Modifier.height(8.dp))
                            
                            // Cancel button
                            OutlinedButton(
                                onClick = { aiViewModel.cancelStreaming() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF44336)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Huỷ", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Dừng", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    } else {
                        Button(
                            onClick = { aiViewModel.analyzeSelectedFoods() },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                            enabled = !uiState.isLoading
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Text("Phân tích & Gợi ý Món Ăn", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    var showCookingModal by remember { mutableStateOf(false) }

    // Kết quả phân tích từ AI
    if (uiState.aiResult != null) {
        if (showCookingModal) {
            Dialog(
                onDismissRequest = { showCookingModal = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                com.example.fitlocket.ui.components.CookingGuideModal(
                    state = uiState,
                    aiViewModel = aiViewModel,
                    onDismiss = { showCookingModal = false }
                )
            }
        } else {
            Dialog(
                onDismissRequest = { aiViewModel.dismissResult() },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kết quả phân tích",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { aiViewModel.dismissResult() }) {
                                Icon(Icons.Default.Close, contentDescription = "Đóng")
                            }
                        }

                        // Prominent Interactive Cooking UI Launch Banner
                        if (uiState.parsedRecipes.isNotEmpty() || uiState.selectedRecipe != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .clickable { showCookingModal = true },
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.RestaurantMenu,
                                        contentDescription = "Hướng dẫn nấu ăn",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "🍳 Hướng dẫn Nấu ăn & Chế biến Interactive",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Tỷ lệ khẩu phần (0.5x, 2x), Timer đếm ngược, Calo 1-tap",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Tiếp theo",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        // ─── Cancel button during streaming (inside dialog) ───
                    if (uiState.isStreaming) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            OutlinedButton(
                                onClick = { aiViewModel.cancelStreaming() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF44336)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Huỷ", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Dừng tạo phản hồi", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 16.dp)
                        ) {
                            val textToDisplay = uiState.displayAiResultText ?: uiState.aiResult ?: ""
                            
                            // ─── Typing indicator inside dialog while streaming ───
                            if (textToDisplay.isBlank() && uiState.isStreaming) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(
                                            color = Color(0xFF0288D1),
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        val infiniteTransition = rememberInfiniteTransition(label = "dots")
                                        val dotAlpha by infiniteTransition.animateFloat(
                                            initialValue = 0.3f, targetValue = 1.0f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(800, easing = FastOutSlowInEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "dotAlpha"
                                        )
                                        Text(
                                            text = "MasterChef AI đang suy nghĩ",
                                            color = Color(0xFF0288D1).copy(alpha = dotAlpha),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            // ─── Error state with retry button ───
                            val isError = textToDisplay.startsWith("⚠️") || textToDisplay.startsWith("Lỗi:") || textToDisplay.startsWith("❌")
                            if (isError) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = textToDisplay,
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Button(
                                            onClick = { aiViewModel.analyzeSelectedFoods() },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Thử lại", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else if (textToDisplay.isNotBlank()) {
                                Text(
                                    text = com.example.fitlocket.util.parseMarkdown(textToDisplay),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodCard(
    food: FoodItem,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable { onClick() },
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = food.emoji, fontSize = 40.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = food.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MemberSelector(
    members: List<com.example.fitlocket.data.model.User>,
    selectedId: Int,
    onSelect: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    
    LaunchedEffect(selectedId) {
        if (members.isEmpty()) return@LaunchedEffect
        val selectedIndex = members.indexOfFirst { it.id == selectedId }
        if (selectedIndex >= 0) {
            val targetScroll = (selectedIndex * 100).coerceAtLeast(0)
            scrollState.animateScrollTo(targetScroll, animationSpec = tween(300, easing = FastOutSlowInEasing))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        members.forEach { member ->
            val isSelected = member.id == selectedId

            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                label = "bgColor"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "textColor"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                label = "borderColor"
            )
            
            val initial = member.name.take(1).uppercase()

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                    .clickable { onSelect(member.id, member.name) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color(0xFF0288D1) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    } else {
                        Text(text = initial, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = member.name,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
