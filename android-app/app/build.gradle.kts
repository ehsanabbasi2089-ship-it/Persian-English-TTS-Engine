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
        versionCode = 5
        versionName = "0.4.0"
        // The target phone (Samsung S24 FE) uses 64-bit ARM.
        // Excluding unused ABIs removes duplicate native runtimes from this APK.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    externalNativeBuild {\n        cmake {\n            path = file("src/main/cpp/CMakeLists.txt")\n            version = "3.22.1"\n        }\n    }\n\n    packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.4")
    implementation("com.github.csukuangfj.piper-phonemize:piper-phonemize:v1.6.1")
    // MOSS-TTS-Nano Android ONNX inference baseline.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
}
