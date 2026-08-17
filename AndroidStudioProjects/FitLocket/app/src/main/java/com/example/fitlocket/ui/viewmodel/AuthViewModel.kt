package com.example.fitlocket.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val prefs = application.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _showLoginScreen = MutableStateFlow(true)
    val showLoginScreen: StateFlow<Boolean> = _showLoginScreen.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            // Đã đăng nhập thành công → ẩn login screen và lưu trạng thái
            prefs.edit().putBoolean("user_signed_out", false).apply()
            _showLoginScreen.value = false
        } else {
            // Đăng xuất → hiện login screen
            _showLoginScreen.value = true
        }
    }

    init {
        try {
            val user = auth.currentUser
            // Nếu user đã chủ động đăng xuất trước đó → KHÔNG tự động đăng nhập lại
            val wasSignedOut = prefs.getBoolean("user_signed_out", false)
            if (user != null && !wasSignedOut) {
                _currentUser.value = user
                _showLoginScreen.value = false
            } else {
                // Đăng xuất Firebase nếu còn session cũ nhưng user muốn chọn tài khoản mới
                if (user != null && wasSignedOut) {
                    auth.signOut()
                }
                _currentUser.value = null
                _showLoginScreen.value = true
            }
            auth.addAuthStateListener(authListener)
        } catch (_: Exception) {
            // Trường hợp file google-services.json chưa được cấu hình
            _showLoginScreen.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            auth.removeAuthStateListener(authListener)
        } catch (e: Exception) {
            android.util.Log.e("AuthViewModel", "Error removing auth state listener", e)
        }
    }

    fun onLoginSuccess() {
        prefs.edit().putBoolean("user_signed_out", false).apply()
        _showLoginScreen.value = false
    }

    fun skipLogin() {
        _showLoginScreen.value = false
    }

    fun signOut() {
        try {
            // Đánh dấu user đã chủ động đăng xuất → lần sau mở app không tự login lại
            prefs.edit().putBoolean("user_signed_out", true).apply()
            auth.signOut()
            // authListener sẽ tự set _showLoginScreen = true
        } catch (e: Exception) {
            android.util.Log.e("AuthViewModel", "Error signing out", e)
            _showLoginScreen.value = true
        }
    }
}
