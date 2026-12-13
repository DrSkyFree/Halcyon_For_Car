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
// TagLib 产物随仓库分发（src/main/jniLibs），构建时直接使用，
// 不再现场编译 C++ 源码：双 ABI 的源码编译 + LTO 链接在本机要 74 秒，
// CI 的 runner 更慢，是发行流水线里最大的一块固定开销。
// 清单是三个模块共用的唯一事实源。
val nativePrebuiltModules = rootProject.extra["nativePrebuiltModules"] as Map<*, *>
val prebuiltAbis =
    ((nativePrebuiltModules["lyrico-audiotag"] as Map<*, *>)["prebuilt"] as Map<*, *>)
        .keys.map { it.toString() }.toSet()
val buildNative = providers.gradleProperty("ellaBuildNative")
    .map { it.toBoolean() }
    // 请求的架构里只要有没入库预编译产物的（例如模拟器用的 x86_64），才现场编译。
    // 想验证预编译产物与源码是否一致，可以显式传 -PellaBuildNative=true 强制重编。
    .getOrElse(configuredAbis.any { it !in prebuiltAbis })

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
