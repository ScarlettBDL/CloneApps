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
        // El motor de virtualización necesita targetSdk 28.
        targetSdk = 28
        versionCode = 2
        versionName = "2.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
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
    packaging { jniLibs { useLegacyPackaging = true } }
    lint { checkReleaseBuilds = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":Bcore"))
}
