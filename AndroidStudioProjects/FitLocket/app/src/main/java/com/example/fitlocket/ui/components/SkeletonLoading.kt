package com.example.fitlocket.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlocket.ui.theme.FitLocketTheme

@Composable
fun ShimmerBrush(
    shimmerColors: List<Color> = listOf(
        FitLocketTheme.colors.labelSmall.copy(alpha = 0.4f),
        FitLocketTheme.colors.labelSmall.copy(alpha = 0.1f),
        FitLocketTheme.colors.labelSmall.copy(alpha = 0.4f)
    ),
    animationDuration: Int = 1000
): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = animationDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerTranslate"
    )
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim - 200f, translateAnim - 200f),
        end = Offset(translateAnim, translateAnim)
    )
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    widthFraction: Float = 1f,
    cornerRadius: Dp = 8.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .fillMaxWidth(widthFraction)
            .clip(RoundedCornerShape(cornerRadius))
            .background(ShimmerBrush())
    )
}

@Composable
fun SkeletonCircle(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 2))
            .background(ShimmerBrush())
    )
}

@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    height: Dp = 120.dp
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(FitLocketTheme.colors.labelSmall.copy(alpha = 0.08f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonBlock(height = 20.dp, cornerRadius = 6.dp)
        SkeletonBlock(height = 14.dp, cornerRadius = 4.dp)
        SkeletonBlock(height = 14.dp, widthFraction = 0.6f, cornerRadius = 4.dp)
    }
}

@Composable
fun SkeletonListItem(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonCircle(size = 40.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonBlock(height = 16.dp, cornerRadius = 4.dp)
            SkeletonBlock(height = 12.dp, widthFraction = 0.7f, cornerRadius = 4.dp)
        }
    }
}

@Composable
fun SkeletonWeightCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(FitLocketTheme.colors.labelSmall.copy(alpha = 0.08f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SkeletonBlock(height = 24.dp, widthFraction = 0.4f, cornerRadius = 6.dp)
            SkeletonCircle(size = 32.dp)
        }
        SkeletonBlock(height = 160.dp, cornerRadius = 12.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonBlock(modifier = Modifier.weight(1f), height = 40.dp, cornerRadius = 8.dp)
            SkeletonBlock(modifier = Modifier.weight(1f), height = 40.dp, cornerRadius = 8.dp)
        }
    }
}

@Composable
fun SkeletonHomeScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBlock(height = 18.dp, widthFraction = 0.5f, cornerRadius = 6.dp)
                SkeletonBlock(height = 12.dp, widthFraction = 0.3f, cornerRadius = 4.dp)
            }
            SkeletonCircle(size = 48.dp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        SkeletonBlock(height = 80.dp, cornerRadius = 16.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(
                modifier = Modifier.weight(1f),
                height = 100.dp,
                cornerRadius = 16.dp
            )
            SkeletonBlock(
                modifier = Modifier.weight(1f),
                height = 100.dp,
                cornerRadius = 16.dp
            )
        }
        SkeletonWeightCard()
        SkeletonBlock(height = 60.dp, cornerRadius = 16.dp)
    }
}
