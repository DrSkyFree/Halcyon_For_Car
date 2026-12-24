package com.ella.music.data.model

import org.json.JSONArray
import org.json.JSONObject

const val FAVORITES_PLAYLIST_ID = "favorites"
const val FIVE_STAR_PLAYLIST_ID = "five_star_rating"

data class UserPlaylist(
    val id: String,
    val name: String,
    val songs: List<PlaylistSong> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
    val remoteSource: String = "",
    val remoteServerId: String = "",
    val remotePlaylistId: String = "",
    val remoteWritable: Boolean = false
) {
    val isFavorites: Boolean get() = id == FAVORITES_PLAYLIST_ID
    val isFiveStarRating: Boolean get() = id == FIVE_STAR_PLAYLIST_ID
    val isRemote: Boolean get() = remoteSource.isNotBlank() && remotePlaylistId.isNotBlank()
}

data class PlaylistSong(
    val key: String,
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val duration: Long,
    val path: String,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val dateAdded: Long,
    val dateModified: Long,
    val trackNumber: Int,
    val discNumber: Int = 0,
    val albumArtist: String = "",
    val genre: String = "",
    val year: String = "",
    val composer: String = "",
    val arranger: String = "",
    val lyricist: String = "",
    val producer: String = "",
    val coverUrl: String,
    val onlineSource: String,
    val onlineId: String,
    val onlineMvId: String = "",
    val onlineLyrics: String,
    val onlineLyricTranslation: String,
    val onlineLyricPronunciation: String = "",
    val addedAt: Long
)

/**
 * 播放列表身份的无分配哈希。
 *
 * [playlistIdentityKey] 每次调用都会新建一个字符串；播放页的队列面板在每次重组时
 * 都要给整条队列（车机实测 1169 首）算一遍快照键，用字符串版等于每秒制造几十万个
 * 短命小对象，正是车机 GC 风暴（每次回收 7-17MB、耗时 250-580ms）的来源。
 *
 * 字段与 playlistIdentityKey 完全一致，只是只算哈希、不建字符串：
 * String.hashCode() 会把结果缓存进 String 自身，不产生新对象。
 */
internal fun Song.playlistIdentityHash(): Int {
    var hash = 17
    hash = hash * 31 + if (onlineSource.isNotBlank() || onlineId.isNotBlank()) 1 else 0
    hash = hash * 31 + onlineSource.hashCode()
    hash = hash * 31 + onlineId.hashCode()
    hash = hash * 31 + path.hashCode()
    hash = hash * 31 + title.hashCode()
    hash = hash * 31 + artist.hashCode()
    hash = hash * 31 + album.hashCode()
    hash = hash * 31 + id.hashCode()
    hash = hash * 31 + duration.hashCode()
    return hash
}

fun Song.playlistIdentityKey(): String = when {
    onlineSource.isNotBlank() || onlineId.isNotBlank() -> {
        listOf("online", onlineSource, onlineId, path, title, artist).joinToString("|")
    }
    path.isNotBlank() -> "path|${path.trim().lowercase()}"
    else -> listOf("media", id, title, artist, album, duration).joinToString("|")
}

fun Song.toPlaylistSong(addedAt: Long = System.currentTimeMillis()): PlaylistSong =
    PlaylistSong(
        key = playlistIdentityKey(),
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        duration = duration,
        path = path,
        fileName = fileName,
        fileSize = fileSize,
        mimeType = mimeType,
        dateAdded = dateAdded,
        dateModified = dateModified,
        trackNumber = trackNumber,
        discNumber = discNumber,
        albumArtist = albumArtist,
        genre = genre,
        year = year,
        composer = composer,
        arranger = arranger,
        lyricist = lyricist,
        producer = producer,
        coverUrl = coverUrl,
        onlineSource = onlineSource,
        onlineId = onlineId,
        onlineMvId = onlineMvId,
        onlineLyrics = onlineLyrics,
        onlineLyricTranslation = onlineLyricTranslation,
        onlineLyricPronunciation = onlineLyricPronunciation,
        addedAt = addedAt
    )

fun PlaylistSong.toSong(): Song =
    Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        duration = duration,
        path = path,
        fileName = fileName,
        fileSize = fileSize,
        mimeType = mimeType,
        dateAdded = dateAdded,
        dateModified = dateModified,
        trackNumber = trackNumber,
        discNumber = discNumber,
        albumArtist = albumArtist,
        genre = genre,
        year = year,
        composer = composer,
        arranger = arranger,
        lyricist = lyricist,
        producer = producer,
        coverUrl = coverUrl,
        onlineSource = onlineSource,
        onlineId = onlineId,
        onlineMvId = onlineMvId,
        onlineLyrics = onlineLyrics,
        onlineLyricTranslation = onlineLyricTranslation,
        onlineLyricPronunciation = onlineLyricPronunciation
    )

fun UserPlaylist.toJson(): JSONObject =
    JSONObject()
        .put("id", id)
        .put("name", name)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)
        .put("remoteSource", remoteSource)
        .put("remoteServerId", remoteServerId)
        .put("remotePlaylistId", remotePlaylistId)
        .put("remoteWritable", remoteWritable)
        .put("songs", JSONArray().also { array ->
            songs.forEach { array.put(it.toJson()) }
        })

fun JSONObject.toUserPlaylist(): UserPlaylist =
    UserPlaylist(
        id = optString("id"),
        name = optString("name"),
        createdAt = optLong("createdAt"),
        updatedAt = optLong("updatedAt"),
        remoteSource = optString("remoteSource"),
        remoteServerId = optString("remoteServerId"),
        remotePlaylistId = optString("remotePlaylistId"),
        remoteWritable = optBoolean("remoteWritable", false),
        songs = optJSONArray("songs").toPlaylistSongs()
    )

fun PlaylistSong.toJson(): JSONObject =
    JSONObject()
        .put("key", key)
        .put("id", id)
        .put("title", title)
        .put("artist", artist)
        .put("album", album)
        .put("albumId", albumId)
        .put("duration", duration)
        .put("path", path)
        .put("fileName", fileName)
        .put("fileSize", fileSize)
        .put("mimeType", mimeType)
        .put("dateAdded", dateAdded)
        .put("dateModified", dateModified)
        .put("trackNumber", trackNumber)
        .put("discNumber", discNumber)
        .put("albumArtist", albumArtist)
        .put("genre", genre)
        .put("year", year)
        .put("composer", composer)
        .put("arranger", arranger)
        .put("lyricist", lyricist)
        .put("producer", producer)
        .put("coverUrl", coverUrl)
        .put("onlineSource", onlineSource)
        .put("onlineId", onlineId)
    .put("onlineMvId", onlineMvId)
        .put("onlineLyrics", onlineLyrics)
        .put("onlineLyricTranslation", onlineLyricTranslation)
        .put("onlineLyricPronunciation", onlineLyricPronunciation)
        .put("addedAt", addedAt)

fun JSONObject.toPlaylistSong(): PlaylistSong =
    PlaylistSong(
        key = optString("key"),
        id = optLong("id"),
        title = optString("title"),
        artist = optString("artist"),
        album = optString("album"),
        albumId = optLong("albumId"),
        duration = optLong("duration"),
        path = optString("path"),
        fileName = optString("fileName"),
        fileSize = optLong("fileSize"),
        mimeType = optString("mimeType"),
        dateAdded = optLong("dateAdded"),
        dateModified = optLong("dateModified"),
        trackNumber = optInt("trackNumber"),
        discNumber = optInt("discNumber"),
        albumArtist = optString("albumArtist"),
        genre = optString("genre"),
        year = optString("year"),
        composer = optString("composer"),
        arranger = optString("arranger"),
        lyricist = optString("lyricist"),
        producer = optString("producer"),
        coverUrl = optString("coverUrl"),
        onlineSource = optString("onlineSource"),
        onlineId = optString("onlineId"),
        onlineMvId = optString("onlineMvId"),
        onlineLyrics = optString("onlineLyrics"),
        onlineLyricTranslation = optString("onlineLyricTranslation"),
        onlineLyricPronunciation = optString("onlineLyricPronunciation"),
        addedAt = optLong("addedAt")
    )

private fun JSONArray?.toPlaylistSongs(): List<PlaylistSong> {
    if (this == null) return emptyList()
    return List(length()) { index -> optJSONObject(index)?.toPlaylistSong() }
        .filterNotNull()
        .filter { it.key.isNotBlank() && it.title.isNotBlank() }
}
