plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ehsanabbasi.persianenglishtts"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ehsanabbasi.persianenglishtts"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.4.0"
        // The target phone uses 64-bit ARM; omit unused native ABIs.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    implementation("io.github.eix128:sentencepiece4j:1.0.2")
}
