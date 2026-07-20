package com.example.fitlocket

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.fitlocket.ui.viewmodel.WorkoutViewModel
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutViewModelTest {

    private lateinit var workoutViewModel: WorkoutViewModel

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        workoutViewModel = WorkoutViewModel(app)
    }

    @Test
    fun testViewModelInitialization() {
        assertNotNull(workoutViewModel)
        assertNotNull(workoutViewModel.state.value)
    }
}
