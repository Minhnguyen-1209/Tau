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

    // Việc ký bản phát hành làm ở CI bằng khoá bí mật (GitHub Secrets) kèm app/tau.lineage; trong repo không có khoá.
    buildTypes {
        getByName("release") {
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
