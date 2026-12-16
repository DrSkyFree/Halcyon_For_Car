import java.util.Locale
import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.security.MessageDigest

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinSerialization)
}

val appVersionName = "0.2.29"
val originOsTestBuild = providers.gradleProperty("ellaOriginOsTest").orNull == "true"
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
// 预编译原生产物：应用自身的 Oboe 通道（libella_oboe.so）随仓库分发，
// 发行流水线因此不再需要 NDK 与 CMake。清单是三个模块共用的唯一事实源。
val nativePrebuiltModules = rootProject.extra["nativePrebuiltModules"] as Map<*, *>
val appNativePrebuiltAbis =
    ((nativePrebuiltModules["app"] as Map<*, *>)["prebuilt"] as Map<*, *>)
        .keys.map { it.toString() }.toSet()
// 请求的架构里只要有没入库预编译产物的（例如模拟器用的 x86_64），才现场编译。
// 想验证预编译产物是否仍然对得上源码，可以显式传 -PellaBuildNative=true 强制重编。
val appBuildNative = providers.gradleProperty("ellaBuildNative")
    .map { it.toBoolean() }
    .getOrElse(configuredAbis.any { it !in appNativePrebuiltAbis })
// universal 包（一个 APK 塞进全部 ABI）只在明确需要时才生成：
// 它要把四个 ABI 的原生库全部打进同一个包，打包与签名耗时是单 ABI 包的数倍。
val includeUniversalApk = providers.gradleProperty("ellaUniversal")
    .map { it.toBoolean() }
    .getOrElse(true)
// 重命名 APK 只是本地分发用的额外产物，CI 里由 scripts/ci/stage-apk.sh 负责归档。
val renameApkEnabled = providers.gradleProperty("ellaRenameApk")
    .map { it.toBoolean() }
    .getOrElse(true)

fun variantChannelMarker(variantName: String): String =
    when (variantName.lowercase(Locale.US)) {
        "debug" -> "d"
        "fastrelease" -> "f"
        "release" -> "r"
        else -> variantName.firstOrNull()?.lowercaseChar()?.toString() ?: "x"
    }

abstract class CopyRenamedApksTask : DefaultTask() {
    @get:InputDirectory
    abstract val apkDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    abstract val versionName: Property<String>

    @get:Input
    abstract val variantName: Property<String>

    @get:Input
    abstract val channelMarker: Property<String>

    @get:Input
    abstract val gitHash: Property<String>

    @TaskAction
    fun copyApks() {
        val sourceDir = apkDir.get().asFile
        val targetDir = outputDir.get().asFile
        targetDir.mkdirs()

        // Keep this list local: Gradle task types declared in a Kotlin build script must not
        // capture script-instance properties, otherwise Gradle cannot instantiate the task.
        val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        val marker = channelMarker.get()
        val variant = variantName.get()
        val version = versionName.get()
        val git = gitHash.get()
        sourceDir.walkTopDown()
            .filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
            .forEach { apk ->
                val lowerName = apk.name.lowercase(Locale.US)
                val abi = knownAbis.firstOrNull { lowerName.contains(it.lowercase(Locale.US)) }
                    ?: "universal"
                val hash = apk.shortContentHash()
                // Embed the git short SHA (g<sha>) so every packaged APK self-identifies the exact
                // commit it was built from.
                val target = targetDir.resolve(
                    "RoadTune-$version-$marker-g$git-$hash-$abi-$variant.APK"
                )
                val oldNamePrefix = "RoadTune-$version-"
                val oldNameSuffix = "-$abi-$variant.APK"
                targetDir.listFiles()
                    ?.filter { it.isFile && it.name.startsWith(oldNamePrefix) && it.name.endsWith(oldNameSuffix) && it != target }
                    ?.forEach { it.delete() }
                apk.copyTo(target, overwrite = true)
                logger.lifecycle("Renamed APK copied to: ${target.absolutePath}")
            }
    }

    private fun java.io.File.shortContentHash(): String {
        val digest = MessageDigest.getInstance("SHA-1")
        inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(6)
    }
}

// 固化签名状态提升到顶层：既供 android{} 块内的 buildTypes 使用，
// 也供块外的 verifyReleaseSigning 任务在打包前校验。
val releaseStoreFile: File = System.getenv("RELEASE_STORE_FILE")
    ?.takeIf { it.isNotBlank() }
    ?.let { file(it) }
    ?: listOf(file("release.jks"), rootProject.file("release.jks"))
        .firstOrNull { it.exists() }
    ?: file("release.jks")
val releaseStorePassword: String = System.getenv("RELEASE_STORE_PASSWORD").orEmpty()
val releaseKeyAlias: String = System.getenv("RELEASE_KEY_ALIAS").orEmpty()
val releaseKeyPassword: String = System.getenv("RELEASE_KEY_PASSWORD").orEmpty()
val hasReleaseSigning: Boolean = releaseStoreFile.exists() &&
    releaseStorePassword.isNotBlank() &&
    releaseKeyAlias.isNotBlank() &&
    releaseKeyPassword.isNotBlank()
val allowDebugSignedRelease: Boolean =
    System.getenv("CI").equals("true", ignoreCase = true) ||
    System.getenv("ALLOW_DEBUG_SIGNED_RELEASE").equals("true", ignoreCase = true)

android {
    namespace = "com.ella.music"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    testOptions { unitTests.isIncludeAndroidResources = true }

    defaultConfig {
        // All standalone build types use Kano's independent ID; default builds keep
        // the upstream ID so contribution builds do not rename the original application.
        // 车机版使用独立包名，可与上游 Halcyon 共存安装；一旦发布即永久锁定。
        applicationId = if (originOsTestBuild) "com.ella.music.kano" else "com.ella.music.car"
        // Android 9.0 (API 28) is the minimum supported platform for the car head unit.
        minSdk = 28
        targetSdk = 37
        versionCode = 72
        versionName = appVersionName + if (originOsTestBuild) "-originos-test" else ""
        // 车机版只发布简体中文：仅保留中英资源，剔除依赖库内置的其余语言包，减小体积。
        resourceConfigurations += listOf("zh", "en")
        // 只有需要现场编译时才配置原生构建：预编译产物覆盖的架构不碰 NDK。
        if (appBuildNative) {
            externalNativeBuild {
                cmake {
                    cppFlags += "-std=c++17"
                    // Oboe (prefab) ships against the shared STL.
                    arguments += "-DANDROID_STL=c++_shared"
                }
            }
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include(*configuredAbis.toTypedArray())
            // A normal build produces four ABI-specific APKs plus one universal APK. Keep
            // single-ABI overrides lean for CI/local iteration (for example -PellaAbi=arm64-v8a).
            isUniversalApk = includeUniversalApk && configuredAbis.toSet().containsAll(supportedAbis)
        }
    }

    signingConfigs {
        create("release") {
            storeFile = releaseStoreFile
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
            enableV3Signing = true
            enableV4Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (originOsTestBuild) {
                signingConfigs.getByName("debug")
            } else if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else if (allowDebugSignedRelease) {
                logger.warn("Release signing is not configured; using debug signing for this release build.")
                signingConfigs.getByName("debug")
            } else {
                // 不在配置阶段抛错：否则连 assembleDebug 都会被牵连。
                // 缺少固化签名时由 verifyReleaseSigning 任务在打包前拦截。
                signingConfigs.getByName("debug")
            }
        }

    create("fastRelease") {
        initWith(getByName("release"))
        isMinifyEnabled = false
        isShrinkResources = false
        matchingFallbacks += listOf("release")
        signingConfig = if (originOsTestBuild) {
            signingConfigs.getByName("debug")
        } else if (hasReleaseSigning) {
            signingConfigs.getByName("release")
        } else if (allowDebugSignedRelease) {
            signingConfigs.getByName("debug")
        } else {
            // 同样延迟到任务执行阶段校验，见 verifyReleaseSigning。
            signingConfigs.getByName("debug")
        }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    buildFeatures {
        compose = true
        buildConfig = true
        prefab = true
    }

    lint {
        // AGP 9.2.1 crashes lintVital on local Android library modules:
        // "Artifact type android-lint-exploded-aar not expected, only jar or aar are handled."
        // Skip the automatic release-gate lint so assembleRelease can package; run :app:lint
        // separately when you want a full report.
        checkReleaseBuilds = false
    }

    if (appBuildNative) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    }

    packaging {
        // 精简打包元数据：剔除各依赖库重复的授权/版本说明，进一步减小 APK。
        resources {
            excludes += setOf(
                "META-INF/*.version",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.md"
            )
        }
        jniLibs {
            useLegacyPackaging = true
            // FFmpegKit and the app's native audio path both use the shared C++ runtime.
            pickFirsts += setOf("**/libc++_shared.so")
            // ffmpeg-kit-full ships a second NEON-tuned library set for armeabi-v7a. Its
            // NativeLoader already catches a failed NEON load and falls back to the generic
            // libraries, so omitting this optional set saves roughly 12 MiB from the v7a and
            // universal APKs while keeping ARMv7 devices supported (without NEON acceleration).
            excludes += setOf("**/armeabi-v7a/*_neon.so")
        }
    }
}

// Align the Kotlin JVM target with compileOptions (Java 17) so AGP does not reject the
// mixed toolchain on Android 9 (API 28) builds.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// 固化签名的执行期闸门。
//
// 固化签名是「后续版本能覆盖安装而不丢数据」的前提：签名一变，用户只能卸载重装。
// 因此 release 打包前必须确认签名配置齐备；debug 构建不受影响。
//
// 任务内部直接读环境变量，避免捕获 Gradle 脚本对象破坏 configuration cache。
val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    val storePathProvider = providers.environmentVariable("RELEASE_STORE_FILE")
    val storePasswordProvider = providers.environmentVariable("RELEASE_STORE_PASSWORD")
    val keyAliasProvider = providers.environmentVariable("RELEASE_KEY_ALIAS")
    val keyPasswordProvider = providers.environmentVariable("RELEASE_KEY_PASSWORD")
    val ciProvider = providers.environmentVariable("CI")
    val allowDebugProvider = providers.environmentVariable("ALLOW_DEBUG_SIGNED_RELEASE")
    doLast {
        val storePath = storePathProvider.orNull?.takeIf { it.isNotBlank() }
        // 用 Kotlin 内置的 File 而不是 Gradle 的 file()：后者是脚本对象，
        // 在任务执行期调用会破坏 configuration cache。
        val storeExists = storePath?.let { File(it).exists() } ?: false
        val configured = storeExists &&
            !storePasswordProvider.orNull.isNullOrBlank() &&
            !keyAliasProvider.orNull.isNullOrBlank() &&
            !keyPasswordProvider.orNull.isNullOrBlank()
        if (configured) return@doLast
        val allowDebug = ciProvider.orNull.equals("true", ignoreCase = true) ||
            allowDebugProvider.orNull.equals("true", ignoreCase = true)
        if (allowDebug) {
            logger.warn("Release signing is not configured; producing a debug-signed release APK.")
            return@doLast
        }
        throw GradleException(
            "Release signing is not configured. Set RELEASE_STORE_FILE/RELEASE_STORE_PASSWORD/" +
            "RELEASE_KEY_ALIAS/RELEASE_KEY_PASSWORD in the environment, or " +
            "set ALLOW_DEBUG_SIGNED_RELEASE=true to produce a debug-signed release APK."
        )
    }
}

androidComponents {
    // 现场编译时清掉预编译目录，避免同一个 .so 被打进 APK 两次。
    finalizeDsl { extension ->
        if (appBuildNative) {
            extension.sourceSets.getByName("main").jniLibs.setSrcDirs(emptyList<String>())
        }
    }
    onVariants(selector().all()) { variant ->
        val variantName = variant.name
        val variantNameCapitalized = variantName.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }

        val apkDirProvider = variant.artifacts.get(SingleArtifact.APK)
        val outputDirProvider = layout.buildDirectory.dir("outputs/renamed-apk/$variantName")

        val renameTask = tasks.register<CopyRenamedApksTask>("copy${variantNameCapitalized}RenamedApks") {
            apkDir.set(apkDirProvider)
            outputDir.set(outputDirProvider)
            versionName.set(appVersionName)
            this.variantName.set(variantName)
            channelMarker.set(variantChannelMarker(variantName))
            // Query git via providers.exec (deferred to execution time) so it stays compatible with
            // Gradle's configuration cache — running an external process at configuration time is not.
            gitHash.set(
                providers.exec {
                    commandLine("git", "rev-parse", "--short", "HEAD")
                    isIgnoreExitValue = true
                }.standardOutput.asText.map { it.trim().ifBlank { "nogit" } }.orElse("nogit")
            )
        }

        tasks.matching { it.name == "assemble$variantNameCapitalized" }
            .configureEach {
                // 重命名产物只服务本地分发（文件名里带 git 短哈希）。
                // CI 用 scripts/ci/stage-apk.sh 另行归档，不需要这份额外拷贝，
                // -PellaRenameApk=false 可以整段跳过。
                if (renameApkEnabled) {
                    finalizedBy(renameTask)
                }
                // 只对 release 变体做签名闸门，debug 不受影响。
                if (variantName.equals("release", ignoreCase = true) ||
                    variantName.equals("fastRelease", ignoreCase = true)
                ) {
                    dependsOn(verifyReleaseSigning)
                }
            }
        }
}

// 预编译产物必须与当前原生源码一致，否则构建直接失败。
// 校验逻辑在 tools/verify_native_prebuilts.py，清单在 gradle/native-prebuilt.json。
tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(rootProject.tasks.named("verifyNativePrebuilts"))
}

dependencies {
    implementation(libs.androidx.appcompat)
    // Installs the bundled baseline profile (src/main/baseline-prof.txt) so ART AOT-compiles
    // the startup/library paths at install time instead of JIT-compiling them on first launch.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.media3.exoplayer)
    // media3 的 MediaExtractorCompat 走的是 media3 自有解封装器（不是平台 MediaExtractor），
    // 在平台认不出 ALAC 的设备上仍能取到轨道与 csd；R8 后整个 media3 只有约 80 KB，
    // 保留它换来的是格式覆盖而不是体积。
    implementation("androidx.media3:media3-inspector:${libs.versions.media3.get()}")
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    // 车机版裁剪：只用到音频转码、CUE 切片与频谱图（showspectrumpic 出 PNG），
    // 换 audio 包：去掉视频解码器 / 视频编码器 / libass 字幕栈，
    // 体积从约 12.5 MB 压缩后降到约 4 MB，APK 明显变小。
    implementation(libs.ffmpeg.kit.audio)
    implementation(libs.reorderable)
    implementation(project(":lyrico-audiotag"))
    implementation(project(":ffmpeg-decoder"))
    // 分辨率智能适配：运行时按物理分辨率重算 Density，并下发屏幕画像与安全区。
    implementation(project(":core-density-adapter"))
    // 音乐模式音频焦点：接管焦点申请与导航/语音助手播报的压低音量处理。
    implementation(project(":core-audio-focus"))
    implementation(libs.oboe)

    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.material)
    implementation(libs.miuix.preference)
    implementation(libs.androidx.webkit)

    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.json.test)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
