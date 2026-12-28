plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.rigtex.nav"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rigtex.nav"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.4"
    }

    // Satu varian per model; nama dan gaya panahnya ada di src/bandN/res/values/device.xml
    flavorDimensions += "band"
    productFlavors {
        for (model in 6..11) {
            create("band$model") {
                dimension = "band"
                applicationIdSuffix = ".band$model"
            }
        }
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
