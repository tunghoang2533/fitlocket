package com.example.fitlocket.data.sync

import com.example.fitlocket.data.repository.FitRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FirebaseSyncManager(
    private val repository: FitRepository,
    private val scope: CoroutineScope
) {
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    init {
        startSync()
    }

    private fun startSync() {
        scope.launch(Dispatchers.IO) {
            try {
                auth.addAuthStateListener { firebaseAuth ->
                    val uid = firebaseAuth.currentUser?.uid
                    if (uid != null) {
                        syncUserData(uid)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("FirebaseSync", "Lỗi startSync: ${e.message}", e)
            }
        }
    }

    private fun syncUserData(uid: String) {
        android.util.Log.w(
            "FirebaseSync",
            "Firestore sync intentionally disabled pending persistent Firebase UID mapping migration."
        )
        return
    }
}
