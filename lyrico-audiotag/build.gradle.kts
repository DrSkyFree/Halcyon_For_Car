plugins {
    alias(libs.plugins.androidLibrary)
    id("kotlin-parcelize")
}

val supportedAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
// 默认只构建车机真正需要的两种 ARM ABI：x86_64 / x86 只用于模拟器测试，
// 默认构建它们会额外编译两份 TagLib 并多打两个包，对发布没有任何收益。
// 需要时显式指定：-PellaAbi=arm64-v8a,armeabi-v7a,x86_64,x86
val defaultAbis = listOf("arm64-v8a", "armeabi-v7a")
val configuredAbis = providers.gradleProperty("ellaAbi")
    .orNull
    ?.split(",")
    ?.map { it.trim() }
    ?.filter { it.isNotEmpty() }
    ?.ifEmpty { null }
    ?: defaultAbis
val buildNative = providers.gradleProperty("ellaBuildNative")
    .map { it.toBoolean() }
    // Only arm64 has a checked-in prebuilt. Multi-ABI and non-arm64 builds must compile TagLib.
    .getOrElse(configuredAbis.any { it != "arm64-v8a" })

android {
    namespace = "com.lonx.audiotag"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
        consumerProguardFiles("consumer-rules.pro")
        if (buildNative) {
            externalNativeBuild {
                cmake {
                    cppFlags += ""
                }
            }
        }
        ndk {
            abiFilters += configuredAbis
        }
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
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    if (buildNative) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
            }
        }
    }
}

androidComponents {
    finalizeDsl { extension ->
        if (buildNative) {
            extension.sourceSets.getByName("main").jniLibs.setSrcDirs(emptyList<String>())
        }
    }
}

dependencies {
    implementation(libs.androidx.annotation)
    implementation(libs.kotlinx.coroutines.android)
}
