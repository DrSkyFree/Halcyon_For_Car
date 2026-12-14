package com.ella.music.ui.analytics

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.ella.music.R
import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.artistNamesForSong
import com.ella.music.data.normalizedAudioFormat
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.data.model.albumIdentityId
import com.ella.music.data.splitArtistNames
import com.ella.music.data.splitGenreNames
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.ui.search.searchIdentityKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
enum class AnalysisDimension(val labelRes: Int) {
    FORMAT(R.string.analytics_dimension_format),
    QUALITY(R.string.analytics_dimension_quality),
    SAMPLE_RATE(R.string.analytics_dimension_sample_rate),
    BIT_DEPTH(R.string.analytics_dimension_bit_depth)
}

enum class AnalysisMetric(val labelRes: Int) {
    SIZE(R.string.analytics_metric_size),
    COUNT(R.string.analytics_metric_count)
}

internal data class LibraryAnalysis(
    val formatBuckets: List<AnalysisBucket>,
    val qualityBuckets: List<AnalysisBucket>,
    val sampleRateBuckets: List<AnalysisBucket> = emptyList(),
    val bitDepthBuckets: List<AnalysisBucket> = emptyList(),
    val totalCount: Int,
    val totalSizeBytes: Long
) {
    fun getBuckets(dimension: AnalysisDimension): List<AnalysisBucket> = when (dimension) {
        AnalysisDimension.FORMAT -> formatBuckets
        AnalysisDimension.QUALITY -> qualityBuckets
        AnalysisDimension.SAMPLE_RATE -> sampleRateBuckets
        AnalysisDimension.BIT_DEPTH -> bitDepthBuckets
    }
}

internal data class AnalysisBucket(
    val label: String,
    val count: Int,
    val sizeBytes: Long,
    val songKeys: List<String> = emptyList()
)

internal data class SongWithInfo(
    val song: Song,
    val info: AudioInfo
)

internal suspend fun buildLibraryAnalysis(
    songs: List<Song>,
    mainViewModel: MainViewModel
): LibraryAnalysis {
    val rows = loadLibraryQualityRows(songs, mainViewModel::getAudioQualityInfo)
    return LibraryAnalysis(
        formatBuckets = rows.toBuckets { formatLabel(it.song, it.info) },
        qualityBuckets = rows.toBuckets { qualityLabel(it.song, it.info) }
            .sortedWith(compareBy<AnalysisBucket> { qualityOrder.indexOf(it.label).let { index -> if (index < 0) Int.MAX_VALUE else index } }
                .thenByDescending { it.count }),
        sampleRateBuckets = rows.toBuckets { sampleRateLabel(it.info) }
            .sortedWith(compareByDescending<AnalysisBucket> { parseSampleRateKhz(it.label) }
                .thenByDescending { it.count }),
        bitDepthBuckets = rows.toBuckets { bitDepthLabel(it.info) }
            .sortedWith(compareByDescending<AnalysisBucket> { parseBitDepth(it.label) }
                .thenByDescending { it.count }),
        totalCount = songs.size,
        totalSizeBytes = songs.sumOf { it.fileSize }
    )
}

internal fun readCachedLibraryAnalysis(
    context: Context,
    songs: List<Song>
): LibraryAnalysis? {
    if (songs.isEmpty()) return LibraryAnalysis(emptyList(), emptyList(), emptyList(), emptyList(), 0, 0L)
    val cacheKey = songs.libraryAnalysisCacheKey()
    LibraryAnalysisSessionCache.get(cacheKey)?.let { return it }
    return runCatching {
        val file = libraryAnalysisCacheFile(context)
        if (!file.exists()) return@runCatching null
        val root = JSONObject(file.readText())
        if (root.optInt("version", 1) != 4) return@runCatching null
        if (root.optString("key") != cacheKey) return@runCatching null
        root.optJSONObject("analysis")?.toLibraryAnalysis()
    }.getOrNull()?.also { LibraryAnalysisSessionCache.put(cacheKey, it) }
}

internal fun writeCachedLibraryAnalysis(
    context: Context,
    songs: List<Song>,
    analysis: LibraryAnalysis
) {
    runCatching {
        val file = libraryAnalysisCacheFile(context)
        val root = JSONObject()
            .put("version", 4)
            .put("key", songs.libraryAnalysisCacheKey())
            .put("updatedAt", System.currentTimeMillis())
            .put("analysis", analysis.toJson())
        file.parentFile?.mkdirs()
        file.writeText(root.toString())
        LibraryAnalysisSessionCache.put(songs.libraryAnalysisCacheKey(), analysis)
    }
}

internal suspend fun prewarmLibraryAnalysisCache(
    context: Context,
    songs: List<Song>,
    mainViewModel: MainViewModel
) {
    if (songs.isNotEmpty()) getOrBuildLibraryAnalysis(context, songs, mainViewModel)
}

internal fun invalidateLibraryAnalysisCache(context: Context) {
    LibraryAnalysisSessionCache.clear()
    libraryAnalysisCacheFile(context).delete()
}

private fun libraryAnalysisCacheFile(context: Context): File =
    File(context.applicationContext.filesDir, "library_analysis_cache.json")

internal object LibraryAnalysisSessionCache {
    @Volatile private var snapshot: Pair<String, LibraryAnalysis>? = null
    fun get(cacheKey: String): LibraryAnalysis? = snapshot?.takeIf { it.first == cacheKey }?.second
    fun clear() { snapshot = null }
    fun put(cacheKey: String, value: LibraryAnalysis) { snapshot = cacheKey to value }
}

internal fun List<Song>.libraryAnalysisCacheKey(): String {
    var sum = 0L
    var xor = 0L
    for (song in this) {
        var hash = 1469598103934665603L
        fun mix(value: Long) { hash = (hash xor value) * 1099511628211L }
        mix(song.id); mix(song.dateModified); mix(song.fileSize); mix(song.duration)
        song.path.forEach { mix(it.code.toLong()) }
        mix(-1L)
        song.mimeType.forEach { mix(it.code.toLong()) }
        sum += hash
        xor = xor xor java.lang.Long.rotateLeft(hash, (song.id and 63L).toInt())
    }
    return "$size:$sum:$xor"
}

private val libraryAnalysisBuildMutex = kotlinx.coroutines.sync.Mutex()

internal suspend fun getOrBuildLibraryAnalysis(context: Context, songs: List<Song>, mainViewModel: MainViewModel): LibraryAnalysis {
    libraryAnalysisBuildMutex.lock()
    try {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            readCachedLibraryAnalysis(context, songs) ?: buildLibraryAnalysis(songs, mainViewModel).also {
                writeCachedLibraryAnalysis(context, songs, it)
            }
        }
    } finally { libraryAnalysisBuildMutex.unlock() }
}

private fun LibraryAnalysis.toJson(): JSONObject =
    JSONObject()
        .put("formatBuckets", formatBuckets.toJson())
        .put("qualityBuckets", qualityBuckets.toJson())
        .put("sampleRateBuckets", sampleRateBuckets.toJson())
        .put("bitDepthBuckets", bitDepthBuckets.toJson())
        .put("totalCount", totalCount)
        .put("totalSizeBytes", totalSizeBytes)

private fun List<AnalysisBucket>.toJson(): JSONArray =
    JSONArray().also { array ->
        forEach { bucket ->
            array.put(
                JSONObject()
                    .put("label", bucket.label)
                    .put("count", bucket.count)
                    .put("sizeBytes", bucket.sizeBytes)
                    .put("songKeys", JSONArray(bucket.songKeys))
            )
        }
    }

private fun JSONObject.toLibraryAnalysis(): LibraryAnalysis =
    LibraryAnalysis(
        formatBuckets = optJSONArray("formatBuckets").toAnalysisBuckets(),
        qualityBuckets = optJSONArray("qualityBuckets").toAnalysisBuckets(),
        sampleRateBuckets = optJSONArray("sampleRateBuckets").toAnalysisBuckets(),
        bitDepthBuckets = optJSONArray("bitDepthBuckets").toAnalysisBuckets(),
        totalCount = optInt("totalCount", 0),
        totalSizeBytes = optLong("totalSizeBytes", 0L)
    )

private fun JSONArray?.toAnalysisBuckets(): List<AnalysisBucket> {
    if (this == null) return emptyList()
    return List(length()) { index ->
        val obj = optJSONObject(index) ?: JSONObject()
        AnalysisBucket(
            label = obj.optString("label"),
            count = obj.optInt("count", 0),
            sizeBytes = obj.optLong("sizeBytes", 0L),
            songKeys = obj.optJSONArray("songKeys").toStringList()
        )
    }.filter { it.label.isNotBlank() }
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { index -> optString(index) }.filter { it.isNotBlank() }
}

internal fun List<SongWithInfo>.toBuckets(labelOf: (SongWithInfo) -> String): List<AnalysisBucket> {
    return groupBy(labelOf)
        .map { (label, rows) ->
            AnalysisBucket(
                label = label,
                count = rows.size,
                sizeBytes = rows.sumOf { it.song.fileSize },
                songKeys = rows.map { it.song.searchIdentityKey() }
            )
        }
        .sortedByDescending { it.count }
}

internal fun formatLabel(song: Song, info: AudioInfo): String {
    val parsedFormat = normalizedAudioFormat(info.format)
    if (parsedFormat in setOf("ALAC", "AAC", "AC3", "EC3", "EAC3", "AC4")) return parsedFormat
    val extension = song.fileExtension()
    return when {
        extension == "mp3" -> "MP3"
        extension == "m4a" || extension == "mp4" -> "M4A"
        extension == "flac" -> "FLAC"
        extension == "wav" || extension == "wave" -> "WAV"
        extension == "ogg" -> "OGG"
        extension == "opus" -> "OPUS"
        extension == "aac" -> "AAC"
        info.format.equals("ALAC/M4A", ignoreCase = true) -> "ALAC"
        info.format.isNotBlank() -> info.format.uppercase()
        else -> "OTHER"
    }
}

internal fun qualityLabel(song: Song, info: AudioInfo): String {
    val label = audioQualitySummary(info).analyticsLabel
    return when {
        label == "未知" && !song.mimeType.contains("audio", ignoreCase = true) -> "OTHER"
        label == "未知" -> "UNKNOWN"
        label == "无损" -> "LOSSLESS"
        else -> label
    }
}

internal fun sampleRateLabel(info: AudioInfo): String {
    val rate = info.sampleRate
    if (rate <= 0) return "UNKNOWN"
    return if (rate % 1000 == 0) {
        "${rate / 1000} kHz"
    } else {
        "%.1f kHz".format(Locale.US, rate / 1000.0)
    }
}

internal fun bitDepthLabel(info: AudioInfo): String {
    val depth = info.bitDepth
    if (depth <= 0) return "UNKNOWN"
    return "${depth}-bit"
}

internal fun parseSampleRateKhz(label: String): Float =
    label.removeSuffix(" kHz").toFloatOrNull() ?: -1f

internal fun parseBitDepth(label: String): Int =
    label.removeSuffix("-bit").toIntOrNull() ?: -1

internal fun Song.fileExtension(): String {
    val source = fileName.ifBlank { path.substringAfterLast('/') }
    return source.substringAfterLast('.', missingDelimiterValue = "").lowercase()
}

internal fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1024.0) {
        "%.1f GB".format(mb / 1024.0)
    } else {
        "%.1f MB".format(mb)
    }
}

internal fun formatPercent(percent: Float): String {
    return if (percent < 1f && percent > 0f) "<1%" else "${percent.toInt()}%"
}

internal val qualityOrder = listOf("AC3", "EC3", "EAC3", "AC4", "Surround", "MQ", "Hi-Res", "LOSSLESS", "HQ", "LQ", "UNKNOWN", "OTHER")

internal val formatPalette = listOf(
    Color(0xFF4C6F9F),
    Color(0xFFA9B98D),
    Color(0xFFD9B99E),
    Color(0xFFC13561),
    Color(0xFFB97784),
    Color(0xFF6C89C8),
    Color(0xFF8E8E8E)
)

internal val qualityPalette = listOf(
    Color(0xFF2FD8FF),
    Color(0xFFE95D38),
    Color(0xFFFFA21A),
    Color(0xFF9A3AC7),
    Color(0xFF2E6BFF),
    Color(0xFF17B55E),
    Color(0xFF8E8E8E),
    Color(0xFFB0A08F)
)

internal fun qualityBucketColor(label: String): Color = when (label.uppercase()) {
    "LQ" -> Color(0xFF17B55E)
    "HQ" -> Color(0xFF2E6BFF)
    "LOSSLESS" -> Color(0xFF9A3AC7)
    "HI-RES" -> Color(0xFFFFA21A)
    else -> qualityPalette[
        qualityOrder.indexOf(label).takeIf { it >= 0 }?.rem(qualityPalette.size) ?: 6
    ]
}

internal val xiaomiStoragePalette = listOf(
    Color(0xFFFFB300), // Yellow / Gold
    Color(0xFF00B0FF), // Cyan / Sky Blue
    Color(0xFF3D5AFE), // Royal Blue
    Color(0xFFAA00FF), // Violet / Purple
    Color(0xFFFF5252), // Coral / Red
    Color(0xFF00E676), // Bright Green
    Color(0xFF9E9E9E)  // Slate Grey
)

internal val sampleRatePalette = listOf(
    Color(0xFFFFB300), // Amber / Gold (192 kHz+)
    Color(0xFF00B0FF), // Sky Blue (96 kHz)
    Color(0xFF3D5AFE), // Deep Blue (48 kHz)
    Color(0xFF00E676), // Green (44.1 kHz)
    Color(0xFFAA00FF), // Violet (DSD / Other)
    Color(0xFF9E9E9E)  // Grey
)

internal val bitDepthPalette = listOf(
    Color(0xFFAA00FF), // Purple (32-bit)
    Color(0xFFFFB300), // Amber (24-bit)
    Color(0xFF00B0FF), // Cyan (16-bit)
    Color(0xFF9E9E9E)  // Grey
)
