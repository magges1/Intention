plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Set by GitHub Actions (-PversionCode=<run number>) so every build is a newer version.
val buildNumber = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

// "prod" for builds from main, "dev" for everything else (set by GitHub Actions).
val channel = (project.findProperty("channel") as String?) ?: "dev"

// Optional private upload key for Google Play (passed by GitHub Actions from repo secrets).
val uploadStore = project.findProperty("uploadStore") as String?
val uploadPassword = project.findProperty("uploadPassword") as String?

// Paywall (7-day trial, then subscription) in the Play build. Off until we go to production.
val paywall = (project.findProperty("paywall") as String?) == "true"

android {
    namespace = "dk.intention.app"
    compileSdk = 36

    // The language is chosen inside the app, so Google Play must install every language,
    // not only the phone's (otherwise e.g. Danish is missing on an English phone).
    bundle {
        language {
            enableSplit = false
        }
    }

    defaultConfig {
        applicationId = "dk.intention.app"
        minSdk = 28
        targetSdk = 36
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
        if (uploadStore != null && uploadPassword != null) {
            create("upload") {
                storeFile = file(uploadStore)
                storePassword = uploadPassword
                keyAlias = "upload"
                keyPassword = uploadPassword
            }
        }
    }

    // github = the APK people download from GitHub (updates itself);
    // play   = the Google Play version (Play handles updates, stricter permissions).
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("String", "STORE", "\"github\"")
            buildConfigField("boolean", "PAYWALL", "false")
        }
        create("play") {
            dimension = "store"
            buildConfigField("String", "STORE", "\"play\"")
            buildConfigField("boolean", "PAYWALL", "$paywall")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("fixed")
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
    "playImplementation"("com.android.billingclient:billing-ktx:8.3.0")
    // Billing pulls in an old Fragment; activity-result APIs need 1.3+
    implementation("androidx.fragment:fragment-ktx:1.8.5")
}
