plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.qrbatch.autoclick"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.qrbatch.autoclick"
        minSdk = 26
        targetSdk = 34
        versionCode = 31
        versionName = "1.10.10"
    }

    signingConfigs {
        getByName("debug") {
            val fixedKeystore = file("qrbatch-debug.p12")
            if (fixedKeystore.exists()) {
                storeFile = fixedKeystore
                storeType = "PKCS12"
                storePassword = "qrbatchdebug"
                keyAlias = "qrbatchkey"
                keyPassword = "qrbatchdebug"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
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

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")
}
