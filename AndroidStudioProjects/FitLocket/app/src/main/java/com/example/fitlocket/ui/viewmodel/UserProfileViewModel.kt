package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.ble.BodyGender
import com.example.fitlocket.ble.BleScaleManager
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UserProfileUiState(
    val allUsers: List<User> = emptyList(),
    val currentUser: User? = null,
    val selectedUserId: Int = 0,
    val weightMetrics: List<WeightMetric> = emptyList(),
    val posts: List<MediaPost> = emptyList(),
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val isLoading: Boolean = true
)

class UserProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository

    private val _uiState = MutableStateFlow(UserProfileUiState())
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    private val _selectedUserId = MutableStateFlow(0)

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)

        viewModelScope.launch {
            combine(
                repository.allUsers,
                _selectedUserId
            ) { users, selectedId ->
                val current = if (selectedId <= 0) null else users.find { it.id == selectedId }
                Triple(users, current, selectedId)
            }.collect { (users, current, selectedId) ->
                _uiState.update { state ->
                    state.copy(
                        allUsers = users,
                        currentUser = current,
                        selectedUserId = selectedId,
                        isLoading = false
                    )
                }
            }
        }

        viewModelScope.launch {
            _selectedUserId.collectLatest { userId ->
                if (userId > 0) {
                    combine(
                        repository.getWeightMetricsByUserId(userId),
                        repository.getPostsByUserId(userId)
                    ) { metrics, posts ->
                        metrics to posts
                    }.collect { (metrics, posts) ->
                        _uiState.update { it.copy(weightMetrics = metrics, posts = posts) }
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.allWorkoutSessions.collect { sessions ->
                _uiState.update { it.copy(workoutSessions = sessions) }
            }
        }
    }

    fun selectUser(userId: Int) {
        _selectedUserId.value = userId
    }

    fun saveUser(user: User) = viewModelScope.launch {
        if (user.id > 0) {
            repository.updateUser(user)
        } else {
            repository.insertUser(user)
        }
    }

    fun deleteUser(user: User) = viewModelScope.launch {
        repository.deleteUser(user)
        if (_selectedUserId.value == user.id) {
            _selectedUserId.value = 0
        }
    }

    fun addNewMember(
        name: String,
        height: Double,
        age: Int,
        gender: String,
        goal: String = "Cải thiện sức khỏe",
        avatarPath: String? = null,
        neckCircumference: Double? = null,
        waistCircumference: Double? = null,
        hipCircumference: Double? = null,
        allergies: String? = null,
        medicalConditions: String? = null,
        dietaryPreferences: String? = null
    ) = viewModelScope.launch {
        val trimmedName = name.trim()
        val newUser = User(
            name = trimmedName,
            height = height,
            actualAge = age,
            gender = gender,
            goal = goal.trim().ifEmpty { "Cải thiện sức khỏe" },
            avatar = avatarPath,
            neckCircumference = neckCircumference,
            waistCircumference = waistCircumference,
            hipCircumference = hipCircumference,
            allergies = allergies,
            medicalConditions = medicalConditions,
            dietaryPreferences = dietaryPreferences
        )
        repository.insertUser(newUser)
        try {
            val userList = repository.allUsers.firstOrNull() ?: emptyList()
            val created = userList.firstOrNull { u ->
                u.name == trimmedName && u.actualAge == age
            }
            if (created != null) {
                _selectedUserId.value = created.id
            }
        } catch (e: Exception) {
            android.util.Log.e("UserProfileVM", "Failed to select newly created user", e)
        }
    }

    fun updateUserHealthProfile(
        userId: Int,
        allergies: String?,
        medicalConditions: String?,
        dietaryPreferences: String?
    ) = viewModelScope.launch {
        repository.updateUserHealthProfile(userId, allergies, medicalConditions, dietaryPreferences)
    }

    fun addPost(imagePath: String, caption: String, type: String, userId: Int = 0) = viewModelScope.launch {
        val newPost = MediaPost(userId = userId, imagePath = imagePath, caption = caption, type = type)
        repository.insertPost(newPost)
    }

    fun sendUserProfileToBle(bleManager: BleScaleManager) {
        val user = _uiState.value.currentUser ?: return
        val gender = if (user.gender == "NU") BodyGender.FEMALE else BodyGender.MALE
        bleManager.setUserProfile(
            heightCm = user.height,
            age = user.actualAge,
            gender = gender,
            neckCm = user.neckCircumference,
            waistCm = user.waistCircumference,
            hipCm = user.hipCircumference
        )
    }
}
