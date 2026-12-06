plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Set by GitHub Actions (-PversionCode=<run number>) so every build is a newer version.
val buildNumber = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

// "prod" for builds from main, "dev" for everything else (set by GitHub Actions).
val channel = (project.findProperty("channel") as String?) ?: "dev"

android {
    namespace = "dk.intention.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "dk.intention.app"
        minSdk = 28
        targetSdk = 34
        versionCode = buildNumber
        versionName = if (channel == "prod") "1.$buildNumber" else "1.$buildNumber-dev"
        buildConfigField("String", "CHANNEL", "\"$channel\"")
    }

    // Same key for every build, so new versions install over the old one.
    signingConfigs {
        create("fixed") {
            storeFile = file("intention.keystore")
            storePassword = "intention"
            keyAlias = "intention"
            keyPassword = "intention"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
}
