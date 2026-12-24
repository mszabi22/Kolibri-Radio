plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// A verzió egyetlen forrása a gyökérben lévő VERSION fájl (kiadáskor a CI a címkéből írja felül);
// parancssorból felülbírálható: gradle assembleRelease -PappVersion=1.2.3
val appVersion: String = (findProperty("appVersion") as String?) ?: rootProject.file("VERSION").readText().trim()
val (verMajor, verMinor, verPatch) = appVersion.substringBefore('-').substringBefore('+').split('.').map { it.toInt() }

android {
    namespace = "hu.sleepy.radio"
    compileSdk = 35

    defaultConfig {
        applicationId = "hu.sleepy.radio"
        minSdk = 26
        targetSdk = 35
        versionCode = verMajor * 10000 + verMinor * 100 + verPatch   // 1.2.3 -> 10203
        versionName = appVersion
    }

    // Saját kulcs a CI-ban / lokálisan környezeti változókból; hiányában a debug kulcs.
    signingConfigs {
        // A debug build a tárolóban lévő stabil projekt-kulccsal íródik alá (signing/README.md), így a CI-ban
        // minden build ugyanazzal a kulccsal készül, és az új verzió felülre telepíthető a régire.
        getByName("debug") {
            val projectKey = rootProject.file("signing/kolibri.jks")
            if (projectKey.exists()) {
                storeFile = projectKey
                storePassword = "kolibri"
                keyAlias = "kolibri"
                keyPassword = "kolibri"
            }
        }
        create("release") {
            val ks = System.getenv("RADIO_KEYSTORE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("RADIO_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RADIO_KEY_ALIAS")
                keyPassword = System.getenv("RADIO_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (System.getenv("RADIO_KEYSTORE") != null)
                signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    implementation("com.google.android.gms:play-services-auth:21.3.0")
}
