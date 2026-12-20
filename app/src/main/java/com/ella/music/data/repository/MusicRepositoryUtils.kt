package com.ella.music.data.repository

import android.media.MediaFormat
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.SettingsManager
import com.ella.music.data.dolbyAtmosVariant
import com.ella.music.data.isContentAudioSource
import com.ella.music.data.isHttpAudioSource
import com.ella.music.data.looksLikeNeteaseKeyValue
import com.ella.music.data.model.Song
import com.ella.music.data.metadata.AudioTagInfo
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

internal fun String.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

internal fun Song.metadataCachePrefix(): String {
    val source = when {
        path.isNotBlank() -> "path:$path"
        onlineSource.isNotBlank() || onlineId.isNotBlank() -> "online:$onlineSource:$onlineId:$path"
        else -> "media:$id:$title:$artist:$album:$duration"
    }
    return source.sha256()
}

internal fun Song.metadataCacheKey(): String =
    "${metadataCachePrefix()}:$dateModified:$fileSize"

internal fun Song.coverCacheKey(): String {
    val source = when {
        path.isNotBlank() -> path
        onlineSource.isNotBlank() || onlineId.isNotBlank() -> "$onlineSource:$onlineId"
        else -> "$id:$title:$artist:$album"
    }
    return source.sha256()
}

internal fun Song.coverDataCacheKey(): String =
    "${coverCacheKey()}:$dateModified:$fileSize"

internal fun Song.searchSnapshotKey(): String =
    "${id}|${path.sha256()}"

internal fun Song.isWebDavRemoteSong(): Boolean =
    path.isHttpAudioSource() && onlineSource.isBlank()

internal fun Song.isFileLibraryRemoteSong(): Boolean = isWebDavRemoteSong() ||
    path.startsWith("smb://", true) || path.startsWith("ftp://", true) ||
    path.startsWith("ftps://", true) || path.startsWith("sftp://", true)


/**
 * 车机版裁剪（D-02）：远程曲库（Navidrome / Emby / WebDAV 曲库 / SMB / FTP / SFTP）下线后，
 * 元数据只从本地文件读取，签名保留以兼容现有调用点。
 */
internal fun Song.effectiveLocalPathForMetadataBlocking(
    settingsManager: SettingsManager,
    httpClient: OkHttpClient,
    remoteAudioCacheDir: File,
    remoteMetadataHeaderCacheDir: File,
    allowFullDownload: Boolean = false
): String = path


internal fun AudioTagInfo.embeddedLyricsContent(preferTtml: Boolean): String? {
    if (preferTtml) {
        ttmlLyrics?.takeIf { it.isNotBlank() && it.looksLikeTtmlLyrics() }?.let { return it }
        val names = listOf(
            "TTML LYRICS", "TTML LYRIC", "TTMLLYRICS", "TTMLLYRIC", "TTML",
            "SYNCEDLYRICS", "LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS",
            "USLT", "SYLT", "LYRIC", "LYR",
            // iTunes / M4A extended lyric tags
            "----:com.apple.iTunes:Lyrics", "ITUNESLYRICS"
        )
        names.forEach { target ->
            customTags.firstMatchingTagValue(target)?.takeIf { it.looksLikeTtmlLyrics() }?.let { return it }
        }
        return lyrics?.takeIf { it.isNotBlank() && it.looksLikeTtmlLyrics() }
    } else {
        val names = listOf(
            "SYNCEDLYRICS", "LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS",
            "USLT", "SYLT", "LYRIC", "LYR",
            // iTunes / M4A extended lyric tags
            "----:com.apple.iTunes:Lyrics", "ITUNESLYRICS"
        )
        names.forEach { target ->
            customTags.firstMatchingTagValue(target)?.takeIf { !it.looksLikeTtmlLyrics() }?.let { return it }
        }
        return lyrics?.takeIf { it.isNotBlank() && !it.looksLikeTtmlLyrics() }
    }
}

internal fun Map<String, List<String>>.firstMatchingTagValue(target: String): String? {
    val normalizedTarget = target.normalizedTagName()
    return entries.firstOrNull { (key, values) ->
        key.normalizedTagName() == normalizedTarget && values.any { it.isNotBlank() }
    }?.value?.firstOrNull { it.isNotBlank() }
}

internal fun String.normalizedTagName(): String {
    var s = uppercase()
    if (s.startsWith("TXXX/") || s.startsWith("TXXX:") || s.startsWith("TXXX.") || s.startsWith("TXXX ")) {
        s = s.substring(4).trimStart('/', ':', '.', ' ')
    } else if (s.startsWith("TXXX") && s.length > 4) {
        s = s.substring(4)
    } else if (s.startsWith("----:COM.APPLE.ITUNES:")) {
        s = s.removePrefix("----:COM.APPLE.ITUNES:")
    }
    return s.filter { it.isLetterOrDigit() }
}

internal fun String.looksLikeTtmlLyrics(): Boolean =
    contains("<tt", ignoreCase = true) && contains("</tt", ignoreCase = true)

internal fun findExternalLyricContentByFormat(songPath: String, preferTtml: Boolean): String? {
    val extensions = if (preferTtml) listOf("ttml") else listOf("lrc", "elrc")
    val baseName = songPath.substringBeforeLast('.')
    extensions.forEach { ext ->
        readTextIfExists("$baseName.$ext")?.let { return it }
    }
    val parentDir = File(songPath).parentFile ?: return null
    val songName = File(songPath).nameWithoutExtension
    return runCatching {
        parentDir.listFiles()
            ?.filter { file -> extensions.any { file.extension.equals(it, ignoreCase = true) } }
            ?.sortedWith(compareBy<File> { extensions.indexOf(it.extension.lowercase()) }.thenBy { it.name })
            ?.firstOrNull { it.nameWithoutExtension.contains(songName, ignoreCase = true) }
            ?.let { readTextIfExists(it.absolutePath) }
    }.getOrNull()
}

internal fun readTextIfExists(path: String): String? =
    runCatching {
        val file = File(path)
        if (!file.exists()) return null
        file.readText()
    }.getOrNull()

internal fun String?.usableTagText(): String =
    LibraryNormalizer.cleanedTagText(this)

internal fun String?.usableArtistText(): String =
    LibraryNormalizer.cleanedArtistText(this)

internal fun String?.usableAlbumText(): String =
    LibraryNormalizer.cleanedAlbumText(this)

internal fun String?.isUsableTagText(): Boolean =
    usableTagText().isNotBlank()

internal fun String?.isUsableArtistText(): Boolean =
    usableArtistText().isNotBlank()

internal fun String?.isUsableAlbumText(): Boolean =
    usableAlbumText().isNotBlank()

internal fun String.looksLikeLastFolderName(path: String): Boolean =
    LibraryNormalizer.looksLikeLastFolderName(this, path)

internal fun AudioTagInfo.toSongTagInfo(): com.ella.music.data.model.SongTagInfo =
    com.ella.music.data.model.SongTagInfo(
        title = title.orEmpty(),
        artist = artist.orEmpty(),
        album = album.orEmpty(),
        albumArtist = albumArtist.orEmpty(),
        genre = genre.orEmpty(),
        year = year.orEmpty(),
        composer = composer.orEmpty(),
        arranger = arranger.orEmpty(),
        lyricist = lyricist.orEmpty(),
        producer = producer.orEmpty(),
        language = language.orEmpty(),
        track = trackNumber?.toString().orEmpty(),
        comment = comment.orEmpty(),
        copyright = copyright.orEmpty(),
        neteaseKey = neteaseKey.orEmpty(),
        lyrics = lyrics.orEmpty(),
        ttmlLyrics = ttmlLyrics.orEmpty().ifBlank { customTags.firstMatchingTagValue("TTMLLYRIC") ?: "" },
        songwriters = songwriters.orEmpty().ifBlank { customTags.firstMatchingTagValue("SONGWRITERS") ?: customTags.firstMatchingTagValue("SONGWRITER").orEmpty() },
        customTagText = customTags.flattenForSearch(),
        customTags = customTags,
        durationMs = durationMs
    )

internal fun Map<String, List<String>>.flattenForSearch(): String =
    entries.asSequence()
        .filterNot { (key, _) -> key.isIgnoredSearchTagKey() }
        .flatMap { (key, values) ->
            sequence {
                yield(key)
                values.forEach { value ->
                    val text = value.trim()
                    if (text.isNotBlank() && !text.looksLikeNeteaseKeyValue()) yield(text)
                }
            }
        }
        .distinct()
        .take(80)
        .joinToString(" ")

internal fun String.isIgnoredSearchTagKey(): Boolean {
    val normalized = trim().lowercase()
    return normalized in setOf(
        "apic", "covr", "picture", "metadata_block_picture",
        "unsyncedlyrics", "uslt", "lyrics", "lyric", "syncedlyrics",
        "replaygain_track_gain", "replaygain_track_peak",
        "replaygain_album_gain", "replaygain_album_peak",
        "replaygain_reference_loudness"
    )
}

internal fun String.normalizedLocalFolderPath(): String? {
    val normalized = trim().replace('\\', '/').trimEnd('/').lowercase()
    return normalized.takeIf { it.isNotBlank() }
}

internal fun String.isAllowedByLocalFolderFilters(
    includeFolders: List<String>,
    excludeFolders: List<String>
): Boolean {
    val normalizedPath = replace('\\', '/').lowercase()
    val included = includeFolders.isEmpty() || includeFolders.any { folder ->
        normalizedPath == folder || normalizedPath.startsWith("$folder/")
    }
    if (!included) return false
    return excludeFolders.none { folder ->
        normalizedPath == folder || normalizedPath.startsWith("$folder/")
    }
}

internal fun Song.audioFormatLabel(
    mime: String?,
    bitRate: Int = 0,
    sampleRate: Int = 0,
    bitDepth: Int = 0,
    channels: Int = 0,
    estimatedBitRate: Int = 0
): String {
    val declaredSource = listOf(mime, mimeType)
        .mapNotNull { it?.takeIf(String::isNotBlank) }
        .joinToString(" ")
        .lowercase()
    val fallbackName = path.substringBefore('?').substringBefore('#').substringAfterLast('/')
    val fileNameSource = fileName.ifBlank { fallbackName }.lowercase()
    val extensionSource = fileName.takeIf { it.substringAfterLast('.', "").isNotBlank() } ?: fallbackName
    val extension = extensionSource.substringAfterLast('.', "").lowercase()
    val hintSource = listOf(declaredSource, fileNameSource)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    val effectiveBitRate = bitRate.takeIf { it > 0 } ?: estimatedBitRate
    val isM4aContainer = extension == "m4a" || extension == "mp4" ||
        "audio/mp4" in declaredSource ||
        "audio/x-m4a" in declaredSource ||
        "mp4a" in declaredSource
    val losslessM4a = isM4aContainer && (
        bitDepth >= 16 ||
            (sampleRate >= 44_100 && effectiveBitRate >= 450_000 && (channels == 0 || channels <= 2)) ||
            (sampleRate >= 44_100 && effectiveBitRate >= 850_000)
        )
    return when {
        "flac" in hintSource || extension == "flac" -> "FLAC"
        "wav" in hintSource || extension == "wav" -> "WAV"
        "eac3" in hintSource || "e-ac-3" in hintSource || "ec-3" in hintSource || extension == "ec3" || extension == "eac3" -> "EC3"
        "ac4" in hintSource || "ac-4" in hintSource || extension == "ac4" -> when (dolbyAtmosVariant(hintSource)) {
            "A-JOC" -> "AC4 A-JOC"
            "Immersive Stereo" -> "AC4 Immersive Stereo"
            else -> "AC4"
        }
        "ac3" in hintSource || "ac-3" in hintSource || extension == "ac3" -> "AC3"
        "alac" in hintSource || "apple lossless" in hintSource || losslessM4a -> "ALAC"
        "mpeg" in declaredSource || "mp3" in declaredSource || extension == "mp3" -> "MP3"
        "aac" in hintSource || extension == "aac" -> "AAC"
        extension == "m4a" -> "AAC"
        "mp4" in hintSource || extension == "mp4" -> "M4A"
        "ogg" in hintSource || extension == "ogg" -> "OGG"
        "opus" in hintSource || extension == "opus" -> "OPUS"
        extension.isNotBlank() -> extension.uppercase()
        else -> "Audio"
    }
}

internal fun MediaFormat.getIntOrZero(key: String): Int {
    return if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0
}

internal fun <K, V> java.util.concurrent.ConcurrentHashMap<K, V>.removeKeysMatching(predicate: (K) -> Boolean) {
    keys.toList().forEach { key ->
        if (predicate(key)) remove(key)
    }
}