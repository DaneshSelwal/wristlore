plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "io.github.daneshselwal.wristlorelite"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.daneshselwal.wristlorelite"
        minSdk = 34
        targetSdk = 35
        versionCode = 8
        testInstrumentationRunner = "io.github.daneshselwal.wristlorelite.AlbumCheck"
        versionName = "1.7"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.health.connect:connect-client:1.1.0-alpha12")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
