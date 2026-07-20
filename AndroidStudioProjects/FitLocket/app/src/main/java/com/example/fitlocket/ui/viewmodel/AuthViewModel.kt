package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _showLoginScreen = MutableStateFlow(true)
    val showLoginScreen: StateFlow<Boolean> = _showLoginScreen.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            _showLoginScreen.value = false
        }
    }

    init {
        try {
            _currentUser.value = auth.currentUser
            _showLoginScreen.value = auth.currentUser == null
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
        _showLoginScreen.value = false
    }

    fun skipLogin() {
        _showLoginScreen.value = false
    }

    fun signOut() {
        try {
            auth.signOut()
            _showLoginScreen.value = true
        } catch (e: Exception) {
            android.util.Log.e("AuthViewModel", "Error signing out", e)
        }
    }
}
