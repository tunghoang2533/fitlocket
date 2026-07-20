package com.example.fitlocket

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.fitlocket.ui.viewmodel.WaterViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WaterViewModelTest {

    private lateinit var waterViewModel: WaterViewModel

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        waterViewModel = WaterViewModel(app)
    }

    @Test
    fun testViewModelInitialization() {
        assertNotNull(waterViewModel)
        assertNotNull(waterViewModel.uiState.value)
    }

    @Test
    fun testInvalidUserIdEmitsError() {
        waterViewModel.loadTodayData(-1)
        assertEquals("Tài khoản không hợp lệ.", waterViewModel.uiState.value.errorMessage)
    }

    @Test
    fun testInvalidAddWaterEmitsError() {
        waterViewModel.addWater(0, 1)
        assertEquals("Lượng nước uống phải lớn hơn 0.", waterViewModel.uiState.value.errorMessage)

        waterViewModel.addWater(250, -1)
        assertEquals("Tài khoản không hợp lệ.", waterViewModel.uiState.value.errorMessage)
    }

    @Test
    fun testInvalidSetDailyGoalEmitsError() {
        waterViewModel.setDailyGoal(0, 1)
        assertEquals("Mục tiêu nước phải lớn hơn 0.", waterViewModel.uiState.value.errorMessage)

        waterViewModel.setDailyGoal(2000, -1)
        assertEquals("Tài khoản không hợp lệ.", waterViewModel.uiState.value.errorMessage)
    }
}
