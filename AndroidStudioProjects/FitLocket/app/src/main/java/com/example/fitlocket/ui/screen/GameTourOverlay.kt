package com.example.fitlocket.ui.screen

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

// ═════════════════════════════════════════════════════════════════════
//  1. DỮ LIỆU
// ═════════════════════════════════════════════════════════════════════

/** Dữ liệu của một bước hướng dẫn. */
data class TourStepData(
    val stepNumber: Int,
    val totalSteps: Int,
    val emoji: String,                // Mascot
    val title: String,                // Tiêu đề
    val description: String,          // Nội dung hướng dẫn
    val actionLabel: String? = null,  // "Làm thử!" / "Bắt đầu!"
    val action: (() -> Unit)? = null, // Hành động khi bấm nút action
    val spotlightArea: SpotlightArea = SpotlightArea.NONE
)

/** Vùng spotlight — dùng để định vị vùng sáng trên overlay. */
enum class SpotlightArea {
    NONE,       // Không spotlight
    TOP,        // Phần trên màn hình
    CENTER,     // Trung tâm
    BOTTOM,     // Phần dưới
    BOTTOM_RIGHT // Góc dưới phải (FAB)
}

/** Thông tin spotlight sau khi tính toán. */
data class SpotlightInfo(
    val bounds: Rect,
    val cornerRadius: Float = 24f
)

// ═════════════════════════════════════════════════════════════════════
//  2. GAME-TOUR OVERLAY
// ═════════════════════════════════════════════════════════════════════

/** Màu sắc mỗi bước (xanh dương → hồng → cam → xanh lá → tím). */
private val StepAccentColors = listOf(
    Color(0xFF5B8DEF), // Step 1 – Home
    Color(0xFFE91E63), // Step 2 – Diary
    Color(0xFFFF9800), // Step 3 – AI
    Color(0xFF4CAF50), // Step 4 – Workout
    Color(0xFF9C27B0)  // Step 5 – Profile
)

/**
 * Overlay hướng dẫn phong cách game.
 *
 * @param visible    Có hiển thị hay không
 * @param stepData   Dữ liệu bước hiện tại
 * @param onNext     Sang bước tiếp theo
 * @param onBack     Về bước trước (null = không có nút)
 * @param onSkip     Bỏ qua toàn bộ tour
 */
@Composable
fun GameTourOverlay(
    visible: Boolean,
    stepData: TourStepData,
    onNext: () -> Unit,
    onBack: (() -> Unit)? = null,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    spotlightRect: Rect? = null
) {
    if (!visible) return

    val density = LocalDensity.current
    val accentColor = StepAccentColors[(stepData.stepNumber - 1).coerceIn(0, StepAccentColors.lastIndex)]

    // ─── Animations ──────────────────────────────────────────────────────
    // Spotlight glow pulse
    val glowAnim = rememberInfiniteTransition(label = "glow")
    val glowAlpha by glowAnim.animateFloat(
        initialValue = 0.25f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "glowAlpha"
    )

    // Mascot bounce + float
    val mascotAnim = rememberInfiniteTransition(label = "mascot")
    val bounceY by mascotAnim.animateFloat(
        initialValue = (-6f) * density.density,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ), label = "bounceY"
    )
    val mascotScale by mascotAnim.animateFloat(
        initialValue = 1f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ), label = "mascotScale"
    )

    // Sparkle particles around mascot
    val sparkleProgress by mascotAnim.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "sparkle"
    )

    // Entrance spring animation
    val enterScale = remember { Animatable(0.85f) }
    val enterAlpha = remember { Animatable(0f) }
    LaunchedEffect(stepData.stepNumber) {
        enterScale.snapTo(0.85f)
        enterAlpha.snapTo(0f)
        launch {
            enterScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 350f))
        }
        enterAlpha.animateTo(1f, animationSpec = tween(250))
    }

    // Lấy kích thước màn hình thực tế cho spotlight
    var screenWidthPx by remember { mutableFloatStateOf(1080f) }
    var screenHeightPx by remember { mutableFloatStateOf(2400f) }

    // Spotlight area calculations (động hoặc tỷ lệ)
    val spotlightBounds = remember(spotlightRect, stepData.spotlightArea, screenWidthPx, screenHeightPx) {
        if (spotlightRect != null) {
            SpotlightInfo(bounds = spotlightRect, cornerRadius = 24f)
        } else {
            calculateSpotlightBounds(stepData.spotlightArea, screenWidthPx, screenHeightPx)
        }
    }

    // ─── Render ──────────────────────────────────────────────────────────
    BoxWithConstraints(modifier = modifier
        .fillMaxSize()
        .graphicsLayer { alpha = enterAlpha.value }
        .clickable(enabled = true, onClick = {})
    ) {
        // Cập nhật kích thước thực tế cho spotlight (tránh gọi composable trong Canvas)
        LaunchedEffect(maxWidth, maxHeight) {
            screenWidthPx = with(density) { maxWidth.toPx() }
            screenHeightPx = with(density) { maxHeight.toPx() }
        }

        // Pre-calculate pixel values for Canvas (can't call dp.toPx inside Canvas)
        val p16 = with(density) { 16.dp.toPx() }
        val p32 = with(density) { 32.dp.toPx() }
        val p28 = with(density) { 28.dp.toPx() }
        val p8 = with(density) { 8.dp.toPx() }
        val p4 = with(density) { 4.dp.toPx() }
        val p2_5 = with(density) { 2.5.dp.toPx() }
        val p1_5 = with(density) { 1.5.dp.toPx() }

        // ══════ 1. Dark overlay + spotlight cutout ══════
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }) {
            // Nền đen mờ
            drawRect(color = Color.Black.copy(alpha = 0.62f * enterAlpha.value))

            // Spotlight cutout
            if (spotlightBounds != null) {
                val s = spotlightBounds.bounds
                val cr = spotlightBounds.cornerRadius

                // Outer glow ring
                drawRoundRect(
                    color = accentColor.copy(alpha = glowAlpha * 0.25f),
                    topLeft = Offset(s.left - p16, s.top - p16),
                    size = Size(s.width + p32, s.height + p32),
                    cornerRadius = CornerRadius(p28),
                    blendMode = BlendMode.Clear
                )

                // Main transparent cutout
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(s.left, s.top),
                    size = Size(s.width, s.height),
                    cornerRadius = CornerRadius(cr),
                    blendMode = BlendMode.Clear
                )

                // Glow border
                drawRoundRect(
                    color = Color.White.copy(alpha = glowAlpha * 0.5f * enterAlpha.value),
                    topLeft = Offset(s.left - p4, s.top - p4),
                    size = Size(s.width + p8, s.height + p8),
                    cornerRadius = CornerRadius(cr + p2_5),
                    style = Stroke(width = p2_5)
                )
                drawRoundRect(
                    color = accentColor.copy(alpha = glowAlpha * 0.6f * enterAlpha.value),
                    topLeft = Offset(s.left - p4, s.top - p4),
                    size = Size(s.width + p8, s.height + p8),
                    cornerRadius = CornerRadius(cr + p2_5),
                    style = Stroke(width = p1_5)
                )
            }
        }

        // ══════ 2. Top-right skip button ══════
        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(8.dp)
        ) {
            Text(
                "✕ Bỏ qua",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp
            )
        }

        // ══════ 3. Bottom guide card ══════
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 96.dp) // Tránh nav bar
                    .graphicsLayer {
                        scaleX = enterScale.value
                        scaleY = enterScale.value
                        alpha = enterAlpha.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ─── Progress Dots ───
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "HƯỚNG DẪN",
                        fontSize = 9.sp,
                        color = Color.White.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.width(4.dp))

                    (1..stepData.totalSteps).forEach { i ->
                        val isActive = i == stepData.stepNumber
                        val dotSize by animateDpAsState(
                            targetValue = if (isActive) 10.dp else 6.dp,
                            animationSpec = tween(300), label = "dotSize"
                        )
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(
                                    if (isActive) accentColor.copy(alpha = 0.9f)
                                    else Color.White.copy(alpha = 0.25f)
                                )
                        )
                    }

                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${stepData.stepNumber}/${stepData.totalSteps}",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Medium
                    )
                }

                // ─── Tooltip Card ───
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        // Header: Mascot + Title
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Mascot avatar with sparkle
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                // Sparkle canvas
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationY = bounceY
                                        }
                                ) {
                                    val c = size / 2f

                                    // Sparkle particles
                                    val sparkleCount = 4
                                    for (i in 0 until sparkleCount) {
                                        val angle = sparkleProgress * 360f + i * 90f
                                        val rad = Math.toRadians(angle.toDouble())
                                        val dist = (14f + 6f * sin(rad * 2)).dp.toPx()
                                        val px = c.width + (cos(rad) * dist).toFloat()
                                        val py = c.height + (sin(rad) * dist).toFloat()
                                        val sparkleSize = (2f + 2f * sin(rad * 3).toFloat()).dp.toPx()

                                        drawCircle(
                                            color = accentColor.copy(alpha = 0.6f * (0.5f + 0.5f * sin(rad * 3).toFloat())),
                                            radius = sparkleSize,
                                            center = Offset(px, py)
                                        )
                                    }
                                }

                                // Emoji mascot
                                Text(
                                    stepData.emoji,
                                    fontSize = 26.sp,
                                    modifier = Modifier.graphicsLayer {
                                        translationY = bounceY
                                        scaleX = mascotScale
                                        scaleY = mascotScale
                                    }
                                )
                            }

                            Spacer(Modifier.width(14.dp))

                            // Title + Description
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stepData.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 22.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    stepData.description,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // ─── Action Buttons ───
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onSkip) {
                                Text("Bỏ qua", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                            }

                            Spacer(Modifier.weight(1f))

                            if (onBack != null) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("← Quay lại", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                                }
                            }

                            if (stepData.actionLabel != null && stepData.action != null) {
                                Button(
                                    onClick = {
                                        stepData.action()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        stepData.actionLabel,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            val isLastStep = stepData.stepNumber == stepData.totalSteps
                            val nextButtonColor = if (stepData.actionLabel != null) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                accentColor
                            }
                            val nextButtonTextColor = if (stepData.actionLabel != null) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                Color.White
                            }

                            Button(
                                onClick = onNext,
                                colors = ButtonDefaults.buttonColors(containerColor = nextButtonColor),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    if (isLastStep) "Hoàn thành" else "Tiếp theo →",
                                    color = nextButtonTextColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Note: tourSpotlight modifier is available on request — uses onGloballyPositioned

// ═════════════════════════════════════════════════════════════════════
//  4. SPOTLIGHT VỚI TOẠ ĐỘ TỶ LỆ (thích ứng mọi màn hình)
// ═════════════════════════════════════════════════════════════════════

/**
 * Toạ độ spotlight dạng tỷ lệ (0.0 = mép trái/trên, 1.0 = mép phải/dưới).
 * Cho phép spotlight hiển thị đúng trên mọi kích thước màn hình.
 */
private data class SpotlightFractions(
    val leftFrac: Float,      // 0..1: % từ mép trái
    val topFrac: Float,       // 0..1: % từ mép trên
    val widthFrac: Float,     // % chiều rộng màn hình
    val heightFrac: Float,    // % chiều cao màn hình
    val cornerRadiusFrac: Float // % so với min(w, h)
)

/** Định nghĩa spotlight cho từng vùng — tỷ lệ dựa trên thiết kế 360×800dp. */
private val SpotlightFractionMap = mapOf(
    SpotlightArea.TOP to SpotlightFractions(
        leftFrac = 16f / 360f,       // ~0.044
        topFrac = 100f / 800f,       // 0.125
        widthFrac = 328f / 360f,     // ~0.911
        heightFrac = 120f / 800f,    // 0.15
        cornerRadiusFrac = 24f / 360f  // ~6.7% so với chiều rộng
    ),
    SpotlightArea.CENTER to SpotlightFractions(
        leftFrac = 32f / 360f,       // ~0.089
        topFrac = 280f / 800f,       // 0.35
        widthFrac = 296f / 360f,     // ~0.822
        heightFrac = 180f / 800f,    // 0.225
        cornerRadiusFrac = 24f / 360f  // ~6.7%
    ),
    SpotlightArea.BOTTOM to SpotlightFractions(
        leftFrac = 16f / 360f,
        topFrac = 580f / 800f,       // 0.725 (gần bottom cho input/action)
        widthFrac = 328f / 360f,
        heightFrac = 110f / 800f,    // 0.138
        cornerRadiusFrac = 24f / 360f  // ~6.7%
    ),
    SpotlightArea.BOTTOM_RIGHT to SpotlightFractions(
        leftFrac = 210f / 360f,      // ~0.583 (góc dưới phải — FAB)
        topFrac = 600f / 800f,       // 0.75
        widthFrac = 130f / 360f,     // ~0.361
        heightFrac = 130f / 800f,    // ~0.163
        cornerRadiusFrac = 60f / 360f  // ~16.7% — bo tròn hơn cho FAB
    )
)

/**
 * Tính toán vị trí spotlight dựa trên kích thước màn hình thực tế.
 * Dùng tỷ lệ phần trăm để đảm bảo hiển thị đúng trên mọi thiết bị.
 *
 * @param area     Vùng spotlight mong muốn
 * @param widthPx  Chiều rộng màn hình (pixel)
 * @param heightPx Chiều cao màn hình (pixel)
 */
private fun calculateSpotlightBounds(
    area: SpotlightArea,
    widthPx: Float,
    heightPx: Float
): SpotlightInfo? {
    if (area == SpotlightArea.NONE) return null
    val frac = SpotlightFractionMap[area] ?: return null
    val minDim = minOf(widthPx, heightPx)

    return SpotlightInfo(
        bounds = Rect(
            left = widthPx * frac.leftFrac,
            top = heightPx * frac.topFrac,
            right = widthPx * (frac.leftFrac + frac.widthFrac),
            bottom = heightPx * (frac.topFrac + frac.heightFrac)
        ),
        cornerRadius = minDim * frac.cornerRadiusFrac
    )
}
