plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val corrida = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "roidle.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "roidle.app"
        minSdk = 26
        targetSdk = 34
        versionCode = corrida
        versionName = "1.$corrida"
    }

    // Firma fija dentro del repo: así cada APK nuevo se instala encima del anterior.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("roidle:nucleo") {
        exclude(group = "org.json") // Android ya trae org.json
    }
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.security:security-crypto:1.0.0")
}
