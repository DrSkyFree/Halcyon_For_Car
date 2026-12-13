plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.composeMultiplatform) apply false
}

// 预编译原生产物清单：TagLib、FFmpeg JNI 桥、应用自身的 Oboe 通道，
// 三个模块的编译产物都随仓库分发（src/main/jniLibs），发行流水线因此不再需要
// NDK 与 CMake。清单是唯一事实源：模块脚本从这里读「哪些架构已有预编译产物」，
// 校验脚本从这里读「产物与源码的对应关系」。
val nativePrebuiltManifest = groovy.json.JsonSlurper()
    .parse(rootProject.file("gradle/native-prebuilt.json")) as Map<*, *>
extra["nativePrebuiltModules"] = nativePrebuiltManifest["modules"]

// 预编译产物的来源校验。
// 预编译的代价是：源码改了、预编译产物没改时，构建不会报错，旧二进制会一路带到
// 用户设备上。这个任务在应用构建前比对清单里登记的哈希，对不上就直接失败，
// 并提示用 -PellaBuildNative=true 重新编译后刷新清单。
tasks.register("verifyNativePrebuilts") {
    description = "校验预编译原生产物与当前原生源码是否一致"
    group = "verification"
    val pythonCommand =
        if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3"
    val scriptPath = rootProject.file("tools/verify_native_prebuilts.py").absolutePath
    val workingDirectory = rootProject.projectDir.absolutePath
    // 显式要求现场编译时说明开发者正在重编，源码与产物本来就可能不一致，
    // 这时只校验产物本身是否完好。
    val skipSourceCheck = providers.gradleProperty("ellaBuildNative")
        .map { it.toBoolean() }
        .getOrElse(false)
    inputs.file(rootProject.file("tools/verify_native_prebuilts.py"))
    inputs.file(rootProject.file("gradle/native-prebuilt.json"))
    // 哈希比对在执行期做，任务每次都重新执行。
    outputs.upToDateWhen { false }
    doLast {
        val command = mutableListOf(pythonCommand, scriptPath)
        if (skipSourceCheck) {
            command += "--skip-source-check"
        }
        val process = ProcessBuilder(command)
            .directory(File(workingDirectory))
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText().trim()
        val exitCode = process.waitFor()
        if (output.isNotEmpty()) {
            logger.lifecycle(output)
        }
        if (exitCode != 0) {
            throw GradleException("预编译原生产物校验失败，构建已中止。")
        }
    }
}
