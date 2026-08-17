package com.example.fitlocket

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.ui.screen.MainDashboard
import com.example.fitlocket.ui.screen.LoginScreen
import com.example.fitlocket.ui.screen.ProfileSetupScreen
import com.example.fitlocket.ui.theme.FitLocketTheme
import com.example.fitlocket.ui.util.ProvideScreenType
import com.example.fitlocket.ui.viewmodel.FitViewModel
import com.example.fitlocket.ui.viewmodel.AuthViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

class MainActivity : ComponentActivity() {

    private val viewModel: FitViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()

    // ─── Double back press to exit ───
    private var backPressedTime: Long = 0L
    private val BACK_PRESS_INTERVAL = 2000L // 2 giây

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onPause() {
        super.onPause()
        viewModel.pauseBleScanning()
    }

    override fun onResume() {
        super.onResume()
        viewModel.resumeBleScanning()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // ─── Xử lý double back press để thoát app ───
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentTime = System.currentTimeMillis()
                if (currentTime - backPressedTime < BACK_PRESS_INTERVAL) {
                    // Bấm lần 2 trong vòng 2 giây → thoát app
                    finish()
                } else {
                    // Bấm lần 1 → hiện thông báo
                    backPressedTime = currentTime
                    Toast.makeText(
                        this@MainActivity,
                        "Chạm lại để thoát",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })

        // ─── Khởi tạo notification channel ───
        NotificationHelper.createNotificationChannel(this)

        // ─── Request permissions ───
        val permissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_SCAN)
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissionLauncher.launch(permissions.toTypedArray())

        setContent {
            val fitUiState by viewModel.uiState.collectAsStateWithLifecycle()
            val showLoginScreen by authViewModel.showLoginScreen.collectAsState()
            val currentUser by authViewModel.currentUser.collectAsState()

            val themeMode = fitUiState.themeMode
            val darkTheme = when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            FitLocketTheme(darkTheme = darkTheme) {
                ProvideScreenType {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        if (currentUser == null && showLoginScreen) {
                            LoginScreen(
                                onLoginSuccess = { authViewModel.onLoginSuccess() },
                                onSkip = { authViewModel.skipLogin() }
                            )
                        } else {
                            val users = fitUiState.allUsers
                            if (fitUiState.isLoading) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                }
                            } else if (users.isEmpty()) {
                                ProfileSetupScreen(
                                    viewModel = viewModel,
                                    onSignOut = {
                                        authViewModel.signOut()
                                        viewModel.selectUser(0)
                                    }
                                )
                            } else {
                                MainDashboard()
                            }
                        }
                    }
                }
            }
        }
    }
}
