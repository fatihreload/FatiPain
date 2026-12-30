plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.fatix.fatipain"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.fatix.fatipain"
        minSdk = 29
        targetSdk = 35
        versionCode = 10
        versionName = "0.10.0"
    }
    // Test signing only: replace with a private keystore before publishing.
    // Fixed TEST key so updates install over each other. Use a private key to publish.
    signingConfigs { getByName("debug") { storeFile = file("test.keystore"); storePassword = "android"; keyAlias = "test"; keyPassword = "android" } }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation(project(":canvas-renderer"))
    implementation(project(":ui-components"))
    implementation("androidx.activity:activity-compose:1.9.3")
}
