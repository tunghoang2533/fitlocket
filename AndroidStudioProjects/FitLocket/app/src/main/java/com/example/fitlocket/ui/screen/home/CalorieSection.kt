package com.example.fitlocket.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.ui.viewmodel.FitViewModel

// ============================================================================
//  CALORIE CARD — Hồ sơ calo tóm tắt
// ============================================================================

@Composable
internal fun CalorieCard(
    viewModel  : FitViewModel,
    onOpen     : () -> Unit,
    cardBg     : Color,
    textPrimary: Color,
    textSec    : Color
) {
    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stepsCalories = fitUiState.stepsCalories
    val dailyGoal = 2200
    val remaining = (dailyGoal - stepsCalories).coerceAtLeast(0)

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = Modifier.fillMaxWidth().clickable { onOpen() },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text       = "Hồ sơ calo",
                    color      = textPrimary,
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier   = Modifier.weight(1f)
                )
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(4.dp))

            // Số lớn
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text          = "$remaining",
                    color         = textPrimary,
                    fontSize      = 38.sp,
                    fontWeight    = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text       = "Cal",
                    color      = textSec,
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier   = Modifier.padding(bottom = 5.dp, start = 3.dp)
                )
            }
            Text(
                text     = "Còn lại/Mục tiêu ${dailyGoal}Cal",
                color    = textSec,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(14.dp))

            // Food icons với label cho Accessibility
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(
                    "🍞" to "Bữa sáng",
                    "🍽️" to "Bữa trưa",
                    "🍱" to "Bữa tối",
                    "🥚" to "Bữa phụ"
                ).forEach { (emoji, label) ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50).copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = 22.sp)
                    }
                }
            }
        }
    }
}
