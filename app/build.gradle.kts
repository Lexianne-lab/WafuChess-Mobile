import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "com.lexianne.wafuchess"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lexianne.wafuchess"
        minSdk = 26
        targetSdk = 36
        // Merging a new versionName to main publishes it on GitHub Releases.
        versionCode = 1
        versionName = "0.1.0-alpha.1"
    }

    buildTypes {
        release {
            // Alpha builds are sideloaded, so they use the build machine's debug key.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies { implementation(project(":core")) }
