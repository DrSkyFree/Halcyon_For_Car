plugins {
    id("com.android.library")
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
// 预编译原生产物：JNI 桥的编译结果随仓库分发，发行流水线因此不再需要 NDK 与 CMake。
// 清单是三个模块共用的唯一事实源。
val nativePrebuiltModules = rootProject.extra["nativePrebuiltModules"] as Map<*, *>
val prebuiltAbis =
    ((nativePrebuiltModules["ffmpeg-decoder"] as Map<*, *>)["prebuilt"] as Map<*, *>)
        .keys.map { it.toString() }.toSet()
val buildNative = providers.gradleProperty("ellaBuildNative")
    .map { it.toBoolean() }
    // 请求的架构里只要有没入库预编译产物的（例如模拟器用的 x86_64），才现场编译。
    // 想验证预编译产物与源码是否一致，可以显式传 -PellaBuildNative=true 强制重编。
    .getOrElse(configuredAbis.any { it !in prebuiltAbis })

android {
    namespace = "androidx.media3.decoder.ffmpeg"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        ndk {
            abiFilters += configuredAbis
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    if (buildNative && file("src/main/jni/ffmpeg").exists()) {
        externalNativeBuild {
            cmake {
                path = file("src/main/jni/CMakeLists.txt")
                version = "3.22.1"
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
    compileOnly(libs.androidx.media3.decoder)
    compileOnly(libs.androidx.media3.exoplayer)
    compileOnly(libs.androidx.annotation)
    compileOnly(libs.kotlin.annotations.jvm)
}
