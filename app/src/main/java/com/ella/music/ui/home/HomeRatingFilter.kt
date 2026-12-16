package com.ella.music.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 车机版曲库筛选：红心 + 歌手 + 专辑三个维度，可任意组合。
 * 空集合表示该维度不筛选；三维全空即未筛选。
 */
internal data class HomeRatingFilterSelection(
    val favoriteOnly: Boolean = false,
    val artists: Set<String> = emptySet(),
    val albums: Set<String> = emptySet()
) {
    fun isUnfiltered(): Boolean = !favoriteOnly && artists.isEmpty() && albums.isEmpty()

    fun hasFavoriteFilter(): Boolean = favoriteOnly

    fun requiresFavoriteKeys(): Boolean = favoriteOnly || artists.isNotEmpty() || albums.isNotEmpty()

    fun hasAnyFilter(): Boolean = !isUnfiltered()

    fun summaryLabel(): String? {
        val parts = buildList {
            if (favoriteOnly) add("红心")
            if (artists.isNotEmpty()) add("歌手×${artists.size}")
            if (albums.isNotEmpty()) add("专辑×${albums.size}")
        }
        return parts.joinToString(" · ").ifBlank { null }
    }

    fun matches(artist: String, album: String, isFavorite: Boolean): Boolean {
        if (favoriteOnly && !isFavorite) return false
        if (artists.isNotEmpty() && artist !in artists) return false
        if (albums.isNotEmpty() && album !in albums) return false
        return true
    }

    fun toggleFavoriteFilter(): HomeRatingFilterSelection = copy(favoriteOnly = !favoriteOnly)

    fun toggleArtist(artist: String): HomeRatingFilterSelection = copy(
        artists = if (artist in artists) artists - artist else artists + artist
    )

    fun toggleAlbum(album: String): HomeRatingFilterSelection = copy(
        albums = if (album in albums) albums - album else albums + album
    )

    fun clear(): HomeRatingFilterSelection = HomeRatingFilterSelection()
}

internal object HomeRatingFilterUiState {
    /** Keeps the choice while moving between library tabs. */
    var selection by mutableStateOf(HomeRatingFilterSelection())
}
