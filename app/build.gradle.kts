plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.rigtex.nav"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rigtex.nav.band11"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
    }

    signingConfigs {
        getByName("debug") {
            // Kunci sendiri bersifat opsional dan tidak disimpan di repo. Tanpa file ini dipakai kunci debug bawaan.
            val ownKey = file("debug.keystore")
            if (ownKey.exists()) storeFile = ownKey
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
