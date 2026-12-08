package com.ella.music

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Guard tests that catch resource and backup coverage regressions when new features are added:
 *  - a new DataStore setting that is exported but never re-applied by restoreSettingsJson, and
 *  - a new language resource directory that would break the Chinese-only shipping rule, or
 *  - Chinese fallback text copied into a non-CJK locale.
 *
 * They parse the source/resource files directly (no instrumentation) so they run as plain JVM
 * unit tests on CI.
 */
class SettingsCoverageTest {

    private fun moduleFile(relative: String): File {
        // Gradle runs unit tests with the module dir as the working dir; fall back to repo-root.
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Cannot locate $relative from ${File(".").absolutePath}")
    }

    @Test
    fun everyPreferenceKeyIsRestoredFromBackup() {
        val source = moduleFile("src/main/java/com/ella/music/data/SettingsManager.kt").readText()

        val declared = Regex("""val\s+(KEY_[A-Za-z0-9_]+)\s*=\s*\w*[Pp]referencesKey\(""")
            .findAll(source)
            .map { it.groupValues[1] }
            .toSortedSet()

        val restoreStart = source.indexOf("fun restoreSettingsJson")
        val restoreEnd = source.indexOf("fun isRestoredCustomImageAvailable")
        assertTrue("restoreSettingsJson not found", restoreStart in 0 until restoreEnd)
        val restoreBody = source.substring(restoreStart, restoreEnd)
        val referenced = Regex("""KEY_[A-Za-z0-9_]+""")
            .findAll(restoreBody)
            .map { it.value }
            .toHashSet()

        // Device-local acknowledgement watermarks must never move between devices with a backup.
        // The home feature image is restorable only through the ZIP asset path; legacy JSON still
        // excludes its device-local URI.
        val intentionallyExcluded = setOf(
            "KEY_WEBDAV_RESTORE_LAST_SEEN_AT",
        )

        val missing = declared - referenced - intentionallyExcluded
        assertTrue(
            "These preference keys are exported but never restored by restoreSettingsJson — " +
                "add a set*/setString/setInt/setBoolean call for each (or list them as intentionally " +
                "excluded): $missing",
            missing.isEmpty()
        )
    }

    @Test
    fun appShipsSimplifiedChineseOnly() {
        val resDir = moduleFile("src/main/res")
        val nameRegex = Regex("""<string\s+name="([^"]+)"""")
        val defaultNames = nameRegex.findAll(File(resDir, "values/strings.xml").readText())
            .map { it.groupValues[1] }
            .toHashSet()
        assertTrue("default strings.xml is empty/missing", defaultNames.isNotEmpty())

        // 车机版只随包发布简体中文：除夜间主题外不再有其它语言目录。
        // 英文等设备会回落到中文文案，语言包还会白白占掉安装包体积。
        val localeDirs = resDir.listFiles { f ->
            f.isDirectory && f.name.startsWith("values-") &&
                f.name != "values-night" && File(f, "strings.xml").exists()
        }.orEmpty()
        assertTrue(
            "Unexpected locale resource directories: ${localeDirs.map { it.name }.sorted()}",
            localeDirs.isEmpty()
        )
    }

    @Test
    fun nonCjkLocalesDoNotContainChineseFallbackText() {
        val resDir = moduleFile("src/main/res")
        // 车机版只发布简体中文，这里动态扫描现存的非中文语言目录，
        // 避免以后新增语言时测试里残留过期的硬编码路径。
        val checkedLocales = resDir.listFiles { f ->
            f.isDirectory && f.name.startsWith("values-") &&
                f.name != "values-night" && File(f, "strings.xml").exists()
        }.orEmpty().map { it.name }.sorted()
        val hanRegex = Regex("[\\u3400-\\u4DBF\\u4E00-\\u9FFF]")
        val factory = DocumentBuilderFactory.newInstance()

        val problems = buildString {
            for (locale in checkedLocales) {
                val file = File(resDir, "$locale/strings.xml")
                val strings = factory.newDocumentBuilder().parse(file).getElementsByTagName("string")
                for (index in 0 until strings.length) {
                    val element = strings.item(index)
                    val name = element.attributes.getNamedItem("name").nodeValue
                    val value = element.textContent
                    if (name.startsWith("artist_biography_lang_")) continue
                    if (hanRegex.containsMatchIn(value)) {
                        appendLine("$locale: $name -> $value")
                    }
                }
            }
        }

        assertTrue("Chinese fallback text found in non-CJK locales:\n$problems", problems.isBlank())
    }
}
