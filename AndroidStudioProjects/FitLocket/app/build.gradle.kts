import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.fitlocket"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tunghoang.fitlocket"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // ─── API Keys ───
        // Đặt GROQ_API_KEY trong file local.properties (đã được .gitignore bỏ qua)
        // Hoặc dùng biến môi trường GROQ_API_KEY
        val groqApiKey: String = try {
            val localPropsFile = rootProject.file("local.properties")
            if (localPropsFile.exists()) {
                val props = Properties()
                props.load(localPropsFile.inputStream())
                props.getProperty("GROQ_API_KEY")
            } else null
        } catch (_: Exception) { null }
            ?: project.properties["GROQ_API_KEY"] as? String
            ?: System.getenv("GROQ_API_KEY")
            ?: "YOUR_API_KEY_HERE"
        buildConfigField("String", "GROQ_API_KEY", "\"$groqApiKey\"")
        buildConfigField("String", "AI_API_URL", "\"https://api.groq.com/openai/v1/chat/completions\"")
        buildConfigField("String", "AI_MODEL", "\"llama-3.3-70b-versatile\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // ĐỒNG BỘ JAVA 17
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


}

// Cấu hình Java 17 cho Kotlin Compiler
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Các thư viện cơ bản
    implementation(libs.androidx.core.ktx)

    // Jetpack Compose & Lifecycle
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Thư viện icon mở rộng
    implementation(libs.androidx.material.icons.extended)



    // 1. Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // 2. CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // Coil for image loading (including animated GIF support)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // Lottie & Media3 ExoPlayer
    implementation(libs.lottie.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)

    // Health Connect
    implementation(libs.androidx.health.connect.client)

    // Paging 3
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.paging.room)

    // Kotlin Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Navigation Compose
    implementation(libs.androidx.navigation.compose)

    // Window Size Class (tablet/foldable support)
    implementation(libs.androidx.material3.window)

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:33.1.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    // Coroutines support for Firebase Tasks (.await())
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")


    // Material Design (cần cho XML themes - Theme.Material3.DayNight.NoActionBar)
    implementation(libs.material)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
