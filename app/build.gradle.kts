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
        versionCode = 4
        versionName = "0.4.0"
    }
    // Test signing only: replace with a private keystore before publishing.
    buildTypes { release { signingConfig = signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":canvas-renderer"))
    implementation(project(":ui-components"))
    implementation("androidx.activity:activity-compose:1.9.3")
}
