plugins {
    id("com.android.application")
}

android {
    namespace = "org.openboox.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.openboox.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 14
        versionName = "0.2.7"
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
