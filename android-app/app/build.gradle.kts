plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val avakhanKeystorePath = providers.environmentVariable("AVAKHAN_KEYSTORE_PATH").orNull
val avakhanKeystorePassword = providers.environmentVariable("AVAKHAN_KEYSTORE_PASSWORD").orNull
val avakhanKeyAlias = providers.environmentVariable("AVAKHAN_KEY_ALIAS").orNull
val avakhanKeyPassword = providers.environmentVariable("AVAKHAN_KEY_PASSWORD").orNull
val hasAvakhanReleaseKey = listOf(
    avakhanKeystorePath, avakhanKeystorePassword, avakhanKeyAlias, avakhanKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.ehsanabbasi.persianenglishtts"
    signingConfigs {
        create("avakhanRelease") {
            if (hasAvakhanReleaseKey) {
                storeFile = file(avakhanKeystorePath!!)
                storePassword = avakhanKeystorePassword
                keyAlias = avakhanKeyAlias
                keyPassword = avakhanKeyPassword
            }
        }
    }
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ehsanabbasi.persianenglishtts"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("avakhanVersionCode").orElse("8").get().toInt()
        versionName = "0.4.1"
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake { arguments += listOf("-DSPM_ENABLE_SHARED=OFF", "-DSPM_BUILD_TEST=OFF") }
        }
    }
    buildTypes {
        getByName("release") {
            // Prefer a persistent CI keystore. Debug signing is only a fallback for first-time testing.
            signingConfig = if (hasAvakhanReleaseKey) {
                signingConfigs.getByName("avakhanRelease")
            } else {
                signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
}
