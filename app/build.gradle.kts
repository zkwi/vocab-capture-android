plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.zkwi.vocabularycapture"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.zkwi.vocabularycapture"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.core:core:1.18.0")
}
