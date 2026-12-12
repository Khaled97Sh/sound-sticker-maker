import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing is read from a file outside the repo, so no secret is ever committed.
val ksProps = Properties().apply {
    val f = file(System.getProperty("user.home") + "/Documents/sound-stickers-keystore/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "io.github.khaled97sh.soundstickers"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.khaled97sh.soundstickers"
        // Android 10: first version with a built-in Opus encoder (MediaCodec "audio/opus").
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        val authority = "$applicationId.stickercontentprovider"
        manifestPlaceholders["stickerAuthority"] = authority
        buildConfigField("String", "STICKER_AUTHORITY", "\"$authority\"")
    }
    signingConfigs {
        create("release") {
            if (ksProps.containsKey("storeFile")) {
                storeFile = file(ksProps.getProperty("storeFile"))
                storePassword = ksProps.getProperty("storePassword")
                keyAlias = ksProps.getProperty("keyAlias")
                keyPassword = ksProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (ksProps.containsKey("storeFile")) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
