package com.example.fitlocket.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.*
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.MediaPost
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        // Lưu URI tạm thời để hiển thị preview ngay lập tức
        _uiState.update { it.copy(capturedImageUri = uri) }
        
        // Copy ảnh vào internal storage ngay lập tức để tránh content URI bị thu hồi
        // khi app chuyển sang background hoặc bị kill
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val postsDir = File(app.filesDir, "posts")
            if (!postsDir.exists()) postsDir.mkdirs()
            val destFile = File(postsDir, "post_${System.currentTimeMillis()}.jpg")
            try {
                app.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                if (destFile.exists()) {
                    val localUri = Uri.fromFile(destFile)
                    // Cập nhật UI state với URI local (file://) thay vì content://
                    _uiState.update { it.copy(capturedImageUri = localUri) }
                    android.util.Log.d("LocketViewModel", "Copied image to internal storage: ${destFile.absolutePath}")
                }
            } catch (e: Exception) {
                android.util.Log.e("LocketViewModel", "Failed to immediately copy image to local storage", e)
                // Giữ lại URI gốc — uploadPost() sẽ thử copy lại
            }
        }
    }

    fun retakePhoto() {
        // Xoá ảnh tạm đã copy vào internal storage (nếu có)
        val currentUri = _uiState.value.capturedImageUri
        if (currentUri != null && currentUri.scheme == "file") {
            try {
                val file = File(currentUri.path ?: "")
                if (file.exists()) file.delete()
            } catch (_: Exception) {}
        }
        _uiState.update { it.copy(capturedImageUri = null) }
    }

    fun uploadPost() {
        val currentState = _uiState.value
        val uri = currentState.capturedImageUri ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true) }

            val app = getApplication<Application>()
            val (imagePath, destFile) = withContext(Dispatchers.IO) {
                // Copy ảnh vào internal storage để tránh content URI bị thu hồi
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
                val path = if (destFile.exists()) destFile.absolutePath else uri.toString()
                Pair(path, destFile)
            }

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
