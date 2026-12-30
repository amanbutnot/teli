plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.dockpanel.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dockpanel.android"
        minSdk = 23
        targetSdk = 35
        versionCode = 7
        versionName = "0.6.1"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
        }
    }
}

dependencies {
    // Intentionally pure Android SDK + Kotlin stdlib (zero Compose, zero Play Services, zero OkHttp bloat).
    testImplementation(libs.junit)
}
