package com.ella.music.data

/**
 * 文件名解析模式：把「歌手 - 歌名」这类文件名拆成歌手与歌名。
 *
 * 车机 U 盘音乐大量使用这种命名，但很多文件没有内嵌标签（只有封面），
 * 曲库就既没有歌手也没有专辑，所有维度计数都是 0。
 * 顺序在不同来源的音乐里并不统一（主流音乐 App 下载的是「歌手 - 歌名」，
 * 也有按「歌名 - 歌手」整理的），因此把顺序做成可配置项。
 */
enum class FileNameParseMode {
    /** 不解析文件名。 */
    OFF,

    /** 「歌手 - 歌名」。 */
    ARTIST_FIRST,

    /** 「歌名 - 歌手」。 */
    TITLE_FIRST;

    companion object {
        /** 越界或未知的取值一律回落到行业默认的「歌手 - 歌名」。 */
        fun fromOrdinal(value: Int): FileNameParseMode =
            entries.getOrElse(value) { ARTIST_FIRST }
    }
}

/** 文件名解析结果。 */
data class ParsedFileName(
    /** 解析出的歌手；无法判定时为空串。 */
    val artist: String = "",
    /** 解析出的歌名；无法拆分时为去掉扩展名的文件名。 */
    val title: String = ""
)

/**
 * 纯函数形式的文件名解析，不触碰 Android 框架，便于直接单元测试。
 */
object FileNameMetadataParser {

    /** 支持的歌手 / 歌名分隔符，命中第一个即拆分。 */
    private val SEPARATORS = listOf(" - ", " – ", " — ", "－", "·")

    /**
     * 从文件名推导歌手与歌名。
     *
     * @param fileName 带扩展名的文件名
     * @param mode 解析模式；[FileNameParseMode.OFF] 时只返回去掉扩展名的文件名
     * @return 解析结果；文件名里没有分隔符时 artist 为空
     */
    fun parse(fileName: String, mode: FileNameParseMode): ParsedFileName {
        val stem = fileName.trim().substringBeforeLast('.', fileName.trim()).trim()
        if (stem.isBlank() || mode == FileNameParseMode.OFF) {
            return ParsedFileName(title = stem)
        }
        for (separator in SEPARATORS) {
            val index = stem.indexOf(separator)
            if (index <= 0) continue
            val left = stem.substring(0, index).trim()
            val right = stem.substring(index + separator.length).trim()
            if (left.isBlank() || right.isBlank()) continue
            // 纯数字的一侧是音轨号而不是歌手，不做拆分。
            if (left.isPureDigits() || right.isPureDigits()) continue
            return when (mode) {
                FileNameParseMode.ARTIST_FIRST -> ParsedFileName(artist = left, title = right)
                FileNameParseMode.TITLE_FIRST -> ParsedFileName(artist = right, title = left)
                FileNameParseMode.OFF -> ParsedFileName(title = stem)
            }
        }
        return ParsedFileName(title = stem)
    }

    private fun String.isPureDigits(): Boolean = isNotBlank() && all { it.isDigit() }

    /**
     * 文件名在各个解析顺序下可能推导出的歌手与歌名。
     */
    data class FileNameParseVariants(
        val artistByMode: Map<FileNameParseMode, String>,
        val titleByMode: Map<FileNameParseMode, String>
    )

    /** 文件名在各个解析顺序下的候选歌手 / 歌名。 */
    fun variants(fileName: String): FileNameParseVariants {
        val artist = LinkedHashMap<FileNameParseMode, String>(FileNameParseMode.entries.size)
        val title = LinkedHashMap<FileNameParseMode, String>(FileNameParseMode.entries.size)
        for (mode in FileNameParseMode.entries) {
            val parsed = parse(fileName, mode)
            artist[mode] = parsed.artist
            title[mode] = parsed.title
        }
        return FileNameParseVariants(artistByMode = artist, titleByMode = title)
    }

    /**
     * 判断某个歌手 / 歌名是不是「按另一种解析顺序」从文件名推导出来的。
     *
     * 解析顺序变更以后，这类值必须重新推导，否则曲库会一直沿用旧顺序的结果，
     * 用户切换设置也看不到分类变化。
     */
    fun isStaleDerivedValue(
        value: String,
        currentMode: FileNameParseMode,
        variants: Map<FileNameParseMode, String>
    ): Boolean {
        if (value.isBlank()) return false
        val current = variants[currentMode].orEmpty()
        // 与当前顺序一致的值不是陈旧值。
        if (current.isNotBlank() && value.equals(current, ignoreCase = true)) return false
        return variants.any { (mode, candidate) ->
            mode != currentMode &&
                mode != FileNameParseMode.OFF &&
                candidate.isNotBlank() &&
                value.equals(candidate, ignoreCase = true)
        }
    }
}
