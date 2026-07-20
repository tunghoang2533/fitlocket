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
    val selectedEmoji: String = "📸",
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

    fun onEmojiSelected(emoji: String) {
        _uiState.update { it.copy(selectedEmoji = emoji) }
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

            // Copy ảnh vào internal storage để tránh content URI bị thu hồi
            val app = getApplication<Application>()
            val postsDir = File(app.filesDir, "posts")
            if (!postsDir.exists()) postsDir.mkdirs()
            val destFile = File(postsDir, "post_${System.currentTimeMillis()}.jpg")
            try {
                app.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
            } catch (e: Exception) {
                android.util.Log.e("LocketViewModel", "Failed to copy image to local storage", e)
                // Fallback: dùng URI gốc nếu copy thất bại
                destFile.delete()
            }
            val imagePath = if (destFile.exists()) destFile.absolutePath else uri.toString()

            var user: com.google.firebase.auth.FirebaseUser? = null
            var storage: com.google.firebase.storage.FirebaseStorage? = null
            try {
                user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                storage = com.google.firebase.storage.FirebaseStorage.getInstance()
            } catch (e: Exception) {
                android.util.Log.e("LocketViewModel", "Firebase not initialized", e)
            }

            if (user != null && storage != null && destFile.exists()) {
                val storageRef = storage.reference
                    .child("locket_diaries/${user.uid}/${System.currentTimeMillis()}.jpg")
                val fileUri = Uri.fromFile(destFile)
                storageRef.putFile(fileUri).addOnSuccessListener {
                    storageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                        val finalPath = downloadUri.toString()
                        val finalCaption = "[${currentState.selectedEmoji}] ${currentState.currentCaption}"
                        viewModelScope.launch {
                            repository.insertPost(MediaPost(imagePath = finalPath, caption = finalCaption, type = "FOOD"))
                            _uiState.update { it.copy(currentCaption = "", selectedEmoji = "📸", capturedImageUri = null, isUploading = false) }
                        }
                    }.addOnFailureListener {
                        val finalCaption = "[${currentState.selectedEmoji}] ${currentState.currentCaption}"
                        viewModelScope.launch {
                            repository.insertPost(MediaPost(imagePath = imagePath, caption = finalCaption, type = "FOOD"))
                            _uiState.update { it.copy(currentCaption = "", selectedEmoji = "📸", capturedImageUri = null, isUploading = false) }
                        }
                    }
                }.addOnFailureListener {
                    val finalCaption = "[${currentState.selectedEmoji}] ${currentState.currentCaption}"
                    viewModelScope.launch {
                        repository.insertPost(MediaPost(imagePath = imagePath, caption = finalCaption, type = "FOOD"))
                        _uiState.update { it.copy(currentCaption = "", selectedEmoji = "📸", capturedImageUri = null, isUploading = false) }
                    }
                }
            } else {
                val finalCaption = "[${currentState.selectedEmoji}] ${currentState.currentCaption}"
                repository.insertPost(MediaPost(imagePath = imagePath, caption = finalCaption, type = "FOOD"))
                _uiState.update { it.copy(currentCaption = "", selectedEmoji = "📸", capturedImageUri = null, isUploading = false) }
            }
        }
    }

    fun editPostCaption(postId: Int, newCaption: String) {
        viewModelScope.launch {
            repository.updatePostCaption(postId, newCaption)
        }
    }

    fun getOutputDirectory(): File {
        // Dùng filesDir thay vì externalMediaDirs để tránh bị xoá khi clear cache
        val app = getApplication<Application>()
        val dir = File(app.filesDir, "camera_captures").apply { mkdirs() }
        return dir
    }
}
