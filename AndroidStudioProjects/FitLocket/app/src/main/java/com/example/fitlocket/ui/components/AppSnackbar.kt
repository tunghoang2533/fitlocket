package com.example.fitlocket.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fitlocket.ui.theme.FitLocketTheme

enum class SnackbarType {
    SUCCESS, ERROR, INFO, WARNING
}

data class AppSnackbarState(
    val message: String = "",
    val type: SnackbarType = SnackbarType.INFO,
    val isVisible: Boolean = false
)

class AppSnackbarHostState {
    private val _state = mutableStateOf(AppSnackbarState())
    val state: State<AppSnackbarState> = _state

    fun showSuccess(message: String, durationMs: Long = 3000) {
        show(message, SnackbarType.SUCCESS, durationMs)
    }

    fun showError(message: String, durationMs: Long = 4000) {
        show(message, SnackbarType.ERROR, durationMs)
    }

    fun showInfo(message: String, durationMs: Long = 3000) {
        show(message, SnackbarType.INFO, durationMs)
    }

    fun showWarning(message: String, durationMs: Long = 3000) {
        show(message, SnackbarType.WARNING, durationMs)
    }

    private fun show(message: String, type: SnackbarType, durationMs: Long) {
        _state.value = AppSnackbarState(message = message, type = type, isVisible = true)
    }

    fun dismiss() {
        _state.value = _state.value.copy(isVisible = false)
    }
}

@Composable
fun AppSnackbarHost(
    hostState: AppSnackbarHostState,
    modifier: Modifier = Modifier
) {
    val state by hostState.state

    AnimatedVisibility(
        visible = state.isVisible,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
    ) {
        val containerColor = when (state.type) {
            SnackbarType.SUCCESS -> FitLocketTheme.colors.success
            SnackbarType.ERROR -> MaterialTheme.colorScheme.error
            SnackbarType.WARNING -> FitLocketTheme.colors.warning
            SnackbarType.INFO -> MaterialTheme.colorScheme.primaryContainer
        }

        val contentColor = when (state.type) {
            SnackbarType.SUCCESS -> Color.Black
            SnackbarType.ERROR -> MaterialTheme.colorScheme.onError
            SnackbarType.WARNING -> Color.Black
            SnackbarType.INFO -> MaterialTheme.colorScheme.onPrimaryContainer
        }

        val emoji = when (state.type) {
            SnackbarType.SUCCESS -> "✅ "
            SnackbarType.ERROR -> "❌ "
            SnackbarType.WARNING -> "⚠️ "
            SnackbarType.INFO -> "ℹ️ "
        }

        Surface(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            shadowElevation = 8.dp
        ) {
            Text(
                text = emoji + state.message,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                color = contentColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }

    LaunchedEffect(state.isVisible, state.message) {
        if (state.isVisible) {
            kotlinx.coroutines.delay(3000)
            hostState.dismiss()
        }
    }
}
