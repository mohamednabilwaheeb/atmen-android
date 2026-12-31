plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.atmen.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.atmen.app"
        minSdk = 26
        targetSdk = 34
        // رقم البناء في GitHub = رقم النسخة
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 2
        versionName = "0.3"
    }

    // مفتاح توقيع ثابت (من أسرار GitHub) عشان التحديث يتقبل
    val keystorePassword = System.getenv("KEYSTORE_PASSWORD")
    if (!keystorePassword.isNullOrEmpty() && file("atmen.keystore").exists()) {
        signingConfigs.getByName("debug") {
            storeFile = file("atmen.keystore")
            storePassword = keystorePassword
            keyAlias = "atmen"
            keyPassword = keystorePassword
        }
    }

    buildTypes {
        release {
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

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
}

// Firebase بيتفعّل أول ما ملف google-services.json يتحط
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")
