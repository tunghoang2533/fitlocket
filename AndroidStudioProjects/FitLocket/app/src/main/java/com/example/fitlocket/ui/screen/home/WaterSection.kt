package com.example.fitlocket.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlocket.ui.viewmodel.WaterViewModel
import com.example.fitlocket.util.HapticUtils

// ============================================================================
//  WATER CARD — Card uống nước với Quick Add buttons và Haptic Feedback
// ============================================================================

@Composable
internal fun WaterCard(
    waterViewModel : WaterViewModel,
    currentUserId  : Int?,
    onAddWater     : (Int) -> Unit,
    onOpenDetail   : () -> Unit,
    cardBg         : Color,
    textPrimary    : Color,
    textSec        : Color,
    accentBlue     : Color,
    modifier       : Modifier = Modifier
) {
    val waterState  by waterViewModel.uiState.collectAsState()
    val remaining    = (waterState.dailyGoalMl - waterState.todayTotalMl).coerceAtLeast(0)
    val progressPct  = (waterState.progressPercent * 100).toInt()

    val haptic  = LocalHapticFeedback.current
    val context = LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var inputAmount   by remember { mutableStateOf("") }

    // Haptic khi vừa đạt mục tiêu nước (isGoalReached chuyển false→true)
    var prevGoalReached by remember { mutableStateOf(waterState.isGoalReached) }
    LaunchedEffect(waterState.isGoalReached) {
        if (waterState.isGoalReached && !prevGoalReached) {
            HapticUtils.performSuccess(context)
        }
        prevGoalReached = waterState.isGoalReached
    }

    Card(
        colors    = CardDefaults.cardColors(containerColor = cardBg),
        shape     = RoundedCornerShape(18.dp),
        modifier  = modifier.fillMaxWidth().clickable { onOpenDetail() },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!isSystemInDarkTheme()) 2.dp else 0.dp
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Water drop background decoration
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
                    modifier          = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text       = "Uống nước",
                        color      = textPrimary,
                        fontSize   = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier   = Modifier.weight(1f)
                    )
                    Text("›", color = textSec, fontSize = 22.sp)
                }

                Spacer(Modifier.height(4.dp))

                Column(modifier = Modifier.fillMaxWidth(0.68f)) {
                    Text(
                        text          = "${waterState.todayTotalMl}ml",
                        color         = textPrimary,
                        fontSize      = 38.sp,
                        fontWeight    = FontWeight.Black,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text  = "$progressPct% · Còn lại ${remaining}ml",
                        color = textSec,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Quick add buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    // Custom amount button
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentBlue)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showAddDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector        = Icons.Default.Add,
                            contentDescription = "Thêm lượng nước tùy chỉnh",
                            tint               = MaterialTheme.colorScheme.onPrimary,
                            modifier           = Modifier.size(22.dp)
                        )
                    }

                    // 250ml
                    WaterQuickBtn(
                        emoji      = "☕",
                        ml         = 250,
                        onClick    = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddWater(250)
                        },
                        accentBlue = accentBlue,
                        textSec    = textSec
                    )

                    // 450ml
                    WaterQuickBtn(
                        emoji      = "🥤",
                        ml         = 450,
                        onClick    = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddWater(450)
                        },
                        accentBlue = accentBlue,
                        textSec    = textSec
                    )

                    // 700ml
                    WaterQuickBtn(
                        emoji      = "🥛",
                        ml         = 700,
                        onClick    = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddWater(700)
                        },
                        accentBlue = accentBlue,
                        textSec    = textSec
                    )
                }
            }
        }
    }

    // ── Custom amount dialog ────────────────────────────────────────────────
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                inputAmount = ""
            },
            title = {
                Text(
                    "Thêm nước uống",
                    color      = textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        "Nhập lượng nước (ml) bạn muốn thêm:",
                        color    = textSec,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value         = inputAmount,
                        onValueChange = { newValue ->
                            if (newValue.all { it.isDigit() }) inputAmount = newValue
                        },
                        label         = { Text("Lượng nước (ml)") },
                        singleLine    = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier      = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = inputAmount.toIntOrNull()
                        if (amount != null && amount > 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddWater(amount)
                        }
                        showAddDialog = false
                        inputAmount = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentBlue)
                ) {
                    Text("Thêm", color = MaterialTheme.colorScheme.onPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    inputAmount = ""
                }) {
                    Text("Hủy", color = textSec)
                }
            }
        )
    }
}

// ── Quick add button ──────────────────────────────────────────────────────

@Composable
internal fun WaterQuickBtn(
    emoji      : String,
    ml         : Int,
    onClick    : () -> Unit,
    accentBlue : Color,
    textSec    : Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier            = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier         = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(accentBlue.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = 20.sp)
        }
        Text(
            text  = "$ml",
            color = textSec,
            fontSize   = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
