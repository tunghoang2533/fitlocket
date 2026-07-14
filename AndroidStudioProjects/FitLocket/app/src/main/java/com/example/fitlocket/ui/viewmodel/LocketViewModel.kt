package com.example.fitlocket.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.*
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.MediaPost
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

// Một mục trong dòng thời gian (chỉ ảnh, cân nặng lưu riêng ở lịch sử cân)
sealed class TimelineEntry {
    data class Photo(val post: MediaPost) : TimelineEntry()
    val id: Long
        get() = when (this) {
            is Photo -> post.id.toLong()
        }
    val timestamp: Long
        get() = when (this) {
            is Photo -> post.timestamp
        }
}

data class LocketUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val timelineEntries: List<TimelineEntry> = emptyList(),
    val currentCaption: String = "",
    val capturedImageUri: Uri? = null,
    val isUploading: Boolean = false
)

class LocketViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val _uiState = MutableStateFlow(LocketUiState())
    val uiState: StateFlow<LocketUiState> = _uiState.asStateFlow()

    private var allPosts = listOf<MediaPost>()

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)
        
        viewModelScope.launch {
            repository.allPosts.collect { posts ->
                allPosts = posts
                filterDataByDate(_uiState.value.selectedDate)
            }
        }
    }

    fun onDateSelected(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
        filterDataByDate(date)
    }

    private fun filterDataByDate(date: LocalDate) {
        val photos = allPosts.filter { isSameDay(it.timestamp, date) }.map { TimelineEntry.Photo(it) }
        _uiState.update { it.copy(timelineEntries = photos.sortedByDescending { it.timestamp }) }
    }

    private fun isSameDay(timestamp: Long, date: LocalDate): Boolean {
        val postDate = Date(timestamp).toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
        return postDate == date
    }

    fun onCaptionChange(newCaption: String) {
        _uiState.update { it.copy(currentCaption = newCaption) }
    }

    fun onImageCaptured(uri: Uri) {
        _uiState.update { it.copy(capturedImageUri = uri) }
    }

    fun retakePhoto() {
        _uiState.update { it.copy(capturedImageUri = null) }
    }

    fun uploadPost() {
        val currentState = _uiState.value
        val uri = currentState.capturedImageUri ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true) }
            repository.insertPost(MediaPost(imagePath = uri.toString(), caption = currentState.currentCaption, type = "FOOD"))
            _uiState.update { it.copy(currentCaption = "", capturedImageUri = null, isUploading = false) }
        }
    }

    fun editPostCaption(postId: Int, newCaption: String) {
        viewModelScope.launch {
            repository.updatePostCaption(postId, newCaption)
        }
    }

    fun getOutputDirectory(): File {
        val mediaDir = getApplication<Application>().externalMediaDirs.firstOrNull()?.let {
            File(it, "LocketPhotos").apply { mkdirs() }
        }
        return if (mediaDir != null && mediaDir.exists()) mediaDir else getApplication<Application>().filesDir
    }
}
