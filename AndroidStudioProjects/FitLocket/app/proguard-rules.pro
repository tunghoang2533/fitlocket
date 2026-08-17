# ============================================================
#  FitLocket ProGuard Rules
# ============================================================

# ─── Debug info (keep line numbers for crash reports) ───────
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ─── Kotlin ─────────────────────────────────────────────────
-keep class kotlin.** { *; }
-keep class kotlin.Metadata { *; }
-keepclassmembers class **$WhenMappings { <fields>; }
-keepclassmembers class kotlin.Lazy { *; }
-dontwarn kotlin.**

# ─── Kotlin Coroutines ───────────────────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ─── Kotlin Serialization ────────────────────────────────────
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.fitlocket.**$$serializer { *; }
-keepclassmembers class com.example.fitlocket.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.fitlocket.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ─── Room Database ────────────────────────────────────────────
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Dao class * { *; }
-keep class com.example.fitlocket.data.model.** { *; }
-keep class com.example.fitlocket.data.dao.** { *; }
-keep class com.example.fitlocket.data.database.** { *; }
-dontwarn androidx.room.**

# ─── Groq / OkHttp / JSON API ────────────────────────────────
# JSON request/response classes used by AiAnalysisManager
-keep class org.json.** { *; }
-keepclassmembers class com.example.fitlocket.data.api.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# ─── Health Connect ───────────────────────────────────────────
-keep class androidx.health.connect.** { *; }
-keep class androidx.health.** { *; }
-dontwarn androidx.health.**

# ─── Firebase ────────────────────────────────────────────────
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Firebase Auth
-keepclassmembers class com.google.firebase.auth.** { *; }

# Firebase Firestore
-keep class com.google.firebase.firestore.** { *; }
-keepclassmembers class com.google.firebase.firestore.** { *; }

# Firebase Storage
-keep class com.google.firebase.storage.** { *; }

# ─── Jetpack Compose ──────────────────────────────────────────
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# ─── Lifecycle / ViewModel ───────────────────────────────────
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class * extends androidx.lifecycle.AndroidViewModel { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# ─── BLE / Bluetooth ─────────────────────────────────────────
-keep class com.example.fitlocket.ble.** { *; }

# ─── Widgets ─────────────────────────────────────────────────
-keep class com.example.fitlocket.widget.** { *; }
-keep class * extends android.appwidget.AppWidgetProvider { *; }

# ─── Notifications / BroadcastReceivers ──────────────────────
-keep class com.example.fitlocket.notifications.** { *; }
-keep class * extends android.content.BroadcastReceiver { *; }

# ─── Coil ────────────────────────────────────────────────────
-keep class coil.** { *; }
-dontwarn coil.**

# ─── Lottie ──────────────────────────────────────────────────
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.airbnb.lottie.**

# ─── Media3 / ExoPlayer ──────────────────────────────────────
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# ─── Navigation ──────────────────────────────────────────────
-keep class androidx.navigation.** { *; }
-dontwarn androidx.navigation.**

# ─── Suppress common warnings ────────────────────────────────
-dontwarn java.lang.invoke.**
-dontwarn sun.misc.Unsafe
-dontwarn javax.annotation.**
