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
        versionCode = 27
        versionName = "0.2.16"
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
}
