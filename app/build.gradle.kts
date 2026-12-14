plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "az.temiz"
    compileSdk = 34

    defaultConfig {
        applicationId = "az.temiz.cleaner"
        minSdk = 30
        targetSdk = 34
        versionCode = 11
        versionName = "5.0"
    }

    // The preserved v4 source and WebView assets must never ship in v5.
    sourceSets.getByName("main") {
        java.setSrcDirs(listOf("src/guardian/java"))
        assets.setSrcDirs(listOf("src/guardian/assets"))
        res.exclude("xml/accessibility_service_config.xml")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}
