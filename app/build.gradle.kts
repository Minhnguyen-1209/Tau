import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val run: Int = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
val verProps = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
val verMajor: String = verProps.getProperty("major", "2")
val verMinor: Int = Math.max(0, run - verProps.getProperty("base", "0").toInt())

android {
    namespace = "com.cuatoi.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.cuatoi.app"
        minSdk = 28
        targetSdk = 34
        versionCode = run
        versionName = "$verMajor.$verMinor"
    }

    // Khoá ký cố định: mọi bản build đều cùng chữ ký nên cài đè được và giữ nguyên dữ liệu.
    signingConfigs {
        create("tau") {
            storeFile = file("tau.jks")
            storePassword = "tau-personal"
            keyAlias = "tau"
            keyPassword = "tau-personal"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("tau")
        }
        // Bản phát hành: thu gọn, nhỏ và nhanh hơn, cùng khoá ký nên cài đè được lên bản debug.
        getByName("release") {
            // CI đặt TAU_EXTERNAL_SIGN=1 để ký riêng bằng khoá bí mật (apksigner). Không có thì dùng khoá cũ.
            if (System.getenv("TAU_EXTERNAL_SIGN").isNullOrEmpty()) signingConfig = signingConfigs.getByName("tau")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
