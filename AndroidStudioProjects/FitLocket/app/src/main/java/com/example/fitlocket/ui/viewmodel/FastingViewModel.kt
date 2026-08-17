package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.FastingSession
import com.example.fitlocket.data.repository.FirestoreRepository
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FastingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: FitRepository =
        FitRepository(AppDatabase.getDatabase(application).fitDao())
    private val firestoreRepo = FirestoreRepository()

    private val _sessions = MutableStateFlow<List<FastingSession>>(emptyList())
    val sessions: StateFlow<List<FastingSession>> = _sessions.asStateFlow()

    fun loadSessionsInRange(startTime: Long, endTime: Long) {
        viewModelScope.launch {
            repository.getFastingSessionsInRange(startTime, endTime).collect { list ->
                _sessions.value = list
            }
        }
    }

    fun insertSession(session: FastingSession) {
        viewModelScope.launch {
            repository.insertFastingSession(session)
            // Push lên Firestore
            try { firestoreRepo.pushFastingSession(session) } catch (e: Exception) { android.util.Log.e("FastingVM", "pushFastingSession failed", e) }
        }
    }
}
