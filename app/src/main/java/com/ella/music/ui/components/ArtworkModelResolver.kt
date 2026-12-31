package com.ella.music.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.ella.music.data.isMediaStoreAlbumArtworkUri
import com.ella.music.data.model.Song
import com.ella.music.data.repository.audioExtension
import com.ella.music.data.repository.embeddedArtworkFileExtensions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

enum class ArtworkUsage {
    ListThumbnail,
    LibraryDetail,
    LibraryGrid,
    ArtistImage,
    MiniPlayer
}

/**
 * Library layouts are different presentations of the same song artwork.  Keep them in one
 * cache family so a list -> two-column -> grid transition can reuse the already-resolved model
 * instead of briefly falling back to a placeholder while the new presentation resolves it again.
 */
private val ArtworkUsage.cacheFamily: String
    get() = when (this) {
        ArtworkUsage.ListThumbnail,
        ArtworkUsage.LibraryGrid -> "library"
        ArtworkUsage.LibraryDetail -> "library-original"
        ArtworkUsage.ArtistImage -> "artist"
        ArtworkUsage.MiniPlayer -> "mini-player"
    }

data class SongArtworkState(
    val model: Any?,
    val showDefaultCover: Boolean
)

internal val artworkResolutionGeneration = MutableStateFlow(0L)

@Composable
fun rememberSongArtworkState(
    song: Song?,
    albumArtUri: Uri?,
    loadCoverArt: ((Song) -> Bitmap?)?,
    usage: ArtworkUsage,
    showDefaultWhenMissing: Boolean = true,
    loadOriginalCoverArt: ((Song) -> Any?)? = null,
    cacheVariant: String? = null
): SongArtworkState {
    val coverUrl = song?.coverUrl?.takeIf {
        it.isNotBlank() && !it.isMediaStoreAlbumArtworkUri()
    }
    val cacheFamily = usage.cacheFamily
    val cacheKey = remember(
        song?.id,
        song?.path,
        song?.title,
        song?.artist,
        song?.album,
        song?.albumArtist,
        song?.dateModified,
        song?.fileSize,
        coverUrl,
        albumArtUri,
        cacheFamily,
        cacheVariant
    ) {
        song?.let { current ->
            listOf(
                cacheFamily,
                "v2",
                current.id.toString(),
                current.path,
                current.dateModified.toString(),
                current.fileSize.toString(),
                coverUrl.orEmpty(),
                albumArtUri?.toString().orEmpty()
            ).let { parts -> if (cacheVariant == null) parts else parts + cacheVariant }.joinToString("|")
        }
    }
    val shouldTryEmbedded = song != null &&
        coverUrl == null &&
        (loadCoverArt != null || loadOriginalCoverArt != null) &&
        when (usage) {
            ArtworkUsage.ListThumbnail, ArtworkUsage.LibraryDetail -> true
            // Library grid cards are much larger than list thumbnails and must resolve through
            // their own high-resolution loader/cache entry instead of upscaling the 128 px model.
            ArtworkUsage.LibraryGrid -> true
            // Artist/album detail headers need the song's embedded cover even when MediaStore
            // exposes an album-art URI.  Several providers return no artwork for mp3/ogg there.
            ArtworkUsage.ArtistImage -> true
            // The mini-player is song-specific. MediaStore's album URI is only a fallback;
            // otherwise two tracks from one album with different embedded covers look identical.
            ArtworkUsage.MiniPlayer -> true
        }
    val cachedModel = remember(cacheKey) {
        cacheKey?.let(ArtworkModelMemoryCache::get)
    }
    // Deliberately NOT subscribed to [artworkResolutionGeneration]: that global counter used to
    // be collected by every visible list row, so clearing the artwork cache (which happens on
    // every Activity ON_RESUME) recomposed the whole library and re-decoded every visible cover.
    // Rows keep their already-resolved model instead; rows that scroll in later find the cache
    // empty and resolve on their own.
    // Song-specific surfaces must not flash a different track's album-level artwork while the
    // embedded picture is being extracted.  Use the shared album URI only after that lookup has
    // completed and confirmed that this song has no readable cover of its own.
    val initialModel = cachedModel ?: when {
        shouldTryEmbedded -> coverUrl
        else -> coverUrl ?: albumArtUri
    }

    // The loader lambdas must NOT take part in produceState's keys: a lambda literal is a new
    // instance on every recomposition, so the loader restarted on every frame. That reset the
    // resolved cover (the cover blanked and reappeared) and re-ran the IO decode each time,
    // which is exactly the short-lived-object storm seen on the head unit.
    // rememberUpdatedState keeps one stable holder whose value always points at the latest
    // lambda, so the loader identity stays constant while the song changes.
    val stableLoadCoverArt = rememberUpdatedState(loadCoverArt)
    val stableLoadOriginalCoverArt = rememberUpdatedState(loadOriginalCoverArt)

    // Changing produceState's inputs restarts its loader but retains the remembered value.
    // A different song needs a fresh state before the mini player paints its next frame.
    val state = androidx.compose.runtime.key(cacheKey) {
        val resolvedState by produceState(
            initialValue = SongArtworkState(
                model = initialModel,
                showDefaultCover = showDefaultWhenMissing && initialModel == null && !shouldTryEmbedded
            ),
            song?.id,
            song?.path,
            song?.title,
            song?.artist,
            song?.album,
            song?.albumArtist,
            song?.dateModified,
            song?.fileSize,
            coverUrl,
            albumArtUri,
            cacheFamily,
            shouldTryEmbedded,
            cacheVariant
        ) {
            val currentSong = song
            value = if (currentSong == null) {
                SongArtworkState(null, showDefaultWhenMissing)
            } else if (!shouldTryEmbedded) {
                SongArtworkState(initialModel, showDefaultWhenMissing && initialModel == null)
            } else {
                val embeddedCover = withContext(Dispatchers.IO) {
                    runCatching {
                        // 迷你播放器 / 播放页的封面必须立刻出现，不能排在
                        // 滚动与扫描的闸门后面；曲库列表的小图则可以等。
                        val originalLoader = stableLoadOriginalCoverArt.value
                        val coverLoader = stableLoadCoverArt.value
                        if (usage == ArtworkUsage.MiniPlayer) {
                            CoverLoadLimiter.runPriority {
                                originalLoader?.invoke(currentSong) ?: coverLoader?.invoke(currentSong)
                            }
                        } else {
                            CoverLoadLimiter.run {
                                originalLoader?.invoke(currentSong) ?: coverLoader?.invoke(currentSong)
                            }
                        }
                    }.getOrNull()
                }
                val resolved: Any? = coverUrl ?: embeddedCover ?: albumArtUri
                // Bitmap models are cached too: keeping them alive lets a layout switch (list /
                // two-column / grid) display instantly instead of flashing placeholders and
                // re-running the async cover load.
                if (resolved != null && cacheKey != null) {
                    ArtworkModelMemoryCache.put(cacheKey, resolved)
                }
                SongArtworkState(
                    model = resolved,
                    showDefaultCover = showDefaultWhenMissing && resolved == null
                )
            }
        }
        resolvedState
    }
    return state
}

fun Song.prefersEmbeddedArtwork(): Boolean =
    audioExtension() in embeddedArtworkFileExtensions

private object ArtworkModelMemoryCache {
    // Budgeted by bytes so cached Bitmap models (covers resolved from embedded artwork) cannot
    // balloon while still keeping recent artwork alive across layout switches and long lists,
    // so library cells do not fall back to DefaultAlbumCover on return.
    private val cache = object : LruCache<String, Any>(32 * 1024) {
        override fun sizeOf(key: String, value: Any): Int = when (value) {
            is Bitmap -> (value.byteCount / 1024).coerceAtLeast(1)
            is ByteArray -> (value.size / 1024).coerceAtLeast(1)
            else -> 1
        }
    }

    // LruCache already synchronizes its own access; an extra @Synchronized here only added
    // lock contention while a list was scrolling.
    fun get(key: String): Any? = cache.get(key)

    fun put(key: String, model: Any) {
        cache.put(key, model)
    }

    fun clear() {
        cache.evictAll()
    }
}

internal fun clearArtworkModelMemoryCache() {
    ArtworkModelMemoryCache.clear()
    artworkResolutionGeneration.value += 1L
}
