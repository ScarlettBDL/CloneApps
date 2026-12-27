plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.scarlett.cloneapps"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.scarlett.cloneapps"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    // Firma temporal versionada en el repo. No usar para publicar.
    signingConfigs {
        create("temporal") {
            storeFile = rootProject.file("signing/temporal.jks")
            storePassword = "cloneapps"
            keyAlias = "cloneapps"
            keyPassword = "cloneapps"
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs.getByName("temporal") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
