import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// The release key and its password lie outside the project, made by tools/make_key.ps1. Without them the build is for testing only.
val release = Properties().apply { File(System.getProperty("user.home"), ".android/removephoneads.properties").takeIf { it.exists() }?.reader()?.use { load(it) } }
if (release.isEmpty) logger.error("No release key found: this APK is for testing only and cannot update an installed release.")
android {
    namespace = "pk.husnexa.removephoneads"
    compileSdk = 36
    defaultConfig {
        applicationId = "pk.husnexa.removephoneads"
        minSdk = 24
        targetSdk = 36
        versionCode = 22
        versionName = "0.9.11"
    }
    androidResources { noCompress += "bin" } // read straight from the file, not copied into memory
    dependenciesInfo { includeInApk = false } // a block only Google can read
    signingConfigs {
        if (!release.isEmpty) create("release") {
            storeFile = file(release.getProperty("storeFile"))
            storePassword = release.getProperty("password")
            keyAlias = "release"
            keyPassword = release.getProperty("password")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies { testImplementation("junit:junit:4.13.2") }
