import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val signingFile = rootProject.file("keystore.properties")
val releaseProperties = Properties().apply {
    if (signingFile.isFile) signingFile.inputStream().use { load(it) }
}
val signingReady = listOf("storeFile", "storePassword", "keyAlias", "keyPassword").all {
    val value = releaseProperties.getProperty(it)
    !value.isNullOrBlank() && !value.startsWith("PASTE_")
}

android {
    signingConfigs {
        create("release") {
            if (signingReady) {
                storeFile = rootProject.file(releaseProperties.getProperty("storeFile"))
                storePassword = releaseProperties.getProperty("storePassword")
                keyAlias = releaseProperties.getProperty("keyAlias")
                keyPassword = releaseProperties.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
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
    buildFeatures { compose = true }
    // The design kit both apps share: worlds, stage, icons, components.
    sourceSets.getByName("main").java.srcDir("../../design/src")
}

// Keep debug builds independent and never silently produce an unsigned release.
if (!signingReady) {
    tasks.matching { it.name == "preReleaseBuild" }.configureEach {
        doFirst { throw GradleException("Complete wristlore-lite/keystore.properties before signing a release.") }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.health.connect:connect-client:1.1.0-alpha12")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
