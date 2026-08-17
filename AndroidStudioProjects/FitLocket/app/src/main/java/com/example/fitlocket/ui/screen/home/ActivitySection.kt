package com.example.fitlocket.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.WaterViewModel
import com.example.fitlocket.util.HapticUtils

// ============================================================================
//  ACTIVITY SECTION — Card bước chân, ActivityOnlyScreen, WaterOnlyScreen
// ============================================================================

@Composable
internal fun ActivityCard(
    viewModel   : FitViewModel,
    onOpen      : () -> Unit,
    cardBg      : Color,
    textPrimary : Color,
    textSec     : Color,
    accentGreen : Color = Color(0xFF4CAF50),
    modifier    : Modifier = Modifier
) {
    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val todaySteps    = fitUiState.todaySteps
    val stepsCalories = fitUiState.stepsCalories
    val stepsDistance = fitUiState.stepsDistance
    val currentUser   = fitUiState.currentUser
    val dailyStepGoal = currentUser?.dailyStepGoal ?: 10000
    val progress      = (todaySteps.toFloat() / dailyStepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth().clickable { onOpen() },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🚶 Hoạt động hôm nay",
                    color      = textPrimary,
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier   = Modifier.weight(1f)
                )
                Text("›", color = textSec, fontSize = 22.sp)
            }

            Spacer(Modifier.height(4.dp))

            if (todaySteps == 0L) {
                // Empty state
                Row(
                    modifier              = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("👟", fontSize = 32.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Chưa có dữ liệu vận động",
                            color      = textSec,
                            fontSize   = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Kết nối Health Connect để theo dõi bước chân",
                            color    = textSec.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text          = com.example.fitlocket.util.formatNumber(todaySteps),
                        color         = accentGreen,
                        fontSize      = 36.sp,
                        fontWeight    = FontWeight.Black,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        "/ ${com.example.fitlocket.util.formatNumber(dailyStepGoal.toLong())} bước",
                        color      = textSec,
                        fontSize   = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier   = Modifier.padding(bottom = 5.dp, start = 4.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Progress bar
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
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🔥", fontSize = 14.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "$stepsCalories Cal",
                            color      = textPrimary,
                            fontSize   = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📍", fontSize = 14.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "$stepsDistance km",
                            color      = textPrimary,
                            fontSize   = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
//  ACTIVITY ONLY SCREEN — Overlay chi tiết vận động
// ============================================================================

@Composable
internal fun ActivityOnlyScreen(
    viewModel      : FitViewModel,
    waterViewModel : WaterViewModel
) {
    val bgColor     = MaterialTheme.colorScheme.background
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentGreen = Color(0xFF4CAF50)

    val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val todaySteps    = fitUiState.todaySteps
    val stepsCalories = fitUiState.stepsCalories
    val stepsDistance = fitUiState.stepsDistance
    val currentUser   = fitUiState.currentUser
    val dailyStepGoal = currentUser?.dailyStepGoal ?: 10000
    val progress      = (todaySteps.toFloat() / dailyStepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "🚶 Hoạt động",
                color      = textPrimary,
                fontSize   = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(24.dp))

            Text(
                text          = com.example.fitlocket.util.formatNumber(todaySteps),
                color         = accentGreen,
                fontSize      = 72.sp,
                fontWeight    = FontWeight.Black,
                letterSpacing = (-2).sp,
                textAlign     = TextAlign.Center
            )
            Text(
                "bước hôm nay",
                color    = textSec,
                fontSize = 16.sp
            )

            Spacer(Modifier.height(24.dp))

            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(accentGreen.copy(alpha = 0.15f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(5.dp))
                        .background(accentGreen)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${(progress * 100).toInt()}% mục tiêu ${com.example.fitlocket.util.formatNumber(dailyStepGoal.toLong())} bước",
                color    = textSec,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(32.dp))

            // Stats row
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔥", fontSize = 28.sp)
                    Text(
                        "$stepsCalories",
                        color      = textPrimary,
                        fontSize   = 24.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text("Cal", color = textSec, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📍", fontSize = 28.sp)
                    Text(
                        "$stepsDistance",
                        color      = textPrimary,
                        fontSize   = 24.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text("km", color = textSec, fontSize = 12.sp)
                }
            }
        }
    }
}

// ============================================================================
//  WATER ONLY SCREEN — Overlay chi tiết uống nước
// ============================================================================

@Composable
internal fun WaterOnlyScreen(
    viewModel     : FitViewModel,
    waterViewModel: WaterViewModel,
    currentUserId : Int?
) {
    val bgColor     = MaterialTheme.colorScheme.background
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)

    val waterState by waterViewModel.uiState.collectAsState()
    val remaining   = (waterState.dailyGoalMl - waterState.todayTotalMl).coerceAtLeast(0)
    val progressPct = (waterState.progressPercent * 100).toInt()

    val haptic  = LocalHapticFeedback.current
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
    ) {
        Column(
            modifier            = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "💧 Uống nước",
                color      = textPrimary,
                fontSize   = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(24.dp))

            Text(
                "${waterState.todayTotalMl}",
                color         = accentBlue,
                fontSize      = 72.sp,
                fontWeight    = FontWeight.Black,
                letterSpacing = (-2).sp,
                textAlign     = TextAlign.Center
            )
            Text("ml hôm nay", color = textSec, fontSize = 16.sp)

            Spacer(Modifier.height(24.dp))

            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(accentBlue.copy(alpha = 0.15f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(waterState.progressPercent)
                        .clip(RoundedCornerShape(5.dp))
                        .background(accentBlue)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "$progressPct% · Còn lại ${remaining}ml / ${waterState.dailyGoalMl}ml",
                color    = textSec,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(32.dp))

            // Quick add row
            Text(
                "Thêm nhanh",
                color      = textPrimary,
                fontSize   = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier   = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(250 to "☕", 450 to "🥤", 700 to "🥛").forEach { (ml, emoji) ->
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentUserId?.let { uid -> waterViewModel.addWater(ml, uid) }
                        },
                        colors  = ButtonDefaults.buttonColors(containerColor = accentBlue),
                        shape   = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(emoji, fontSize = 20.sp)
                            Text("${ml}ml", color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
