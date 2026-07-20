package com.example.fitlocket.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Event bus dùng chung giữa các ViewModel.
 * FitViewModel emit khi water goal thay đổi → WaterViewModel lắng nghe và reload goal.
 */
object WaterGoalBus {
    private val _events = MutableSharedFlow<WaterGoalEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<WaterGoalEvent> = _events.asSharedFlow()

    fun notifyGoalChanged(userId: Int, newGoalMl: Int) {
        _events.tryEmit(WaterGoalEvent(userId, newGoalMl))
    }
}

data class WaterGoalEvent(
    val userId: Int,
    val newGoalMl: Int
)
