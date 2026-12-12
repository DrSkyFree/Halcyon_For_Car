plugins {
    alias(libs.plugins.androidLibrary)
}

android {
    namespace = "com.ella.music.core.adapter"
    compileSdk = 37

    defaultConfig {
        // Android 9.0 (API 28) is the floor: DisplayCutout / WindowInsets.getDisplayCutout()
        // were introduced in API 28, so the safe-area host layer needs no older branch.
        minSdk = 28
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// Align the Kotlin JVM target with compileOptions (Java 17), same as the app module.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
}
