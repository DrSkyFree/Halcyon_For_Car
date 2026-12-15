package com.ella.music.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 车机版曲库筛选：只保留「红心」一档。
 *
 * 原实现按 0-5 星分档过滤并要求读每首歌的评级标签；评级功能已整体下线，
 * 这里退化为一个布尔开关，滚动与筛选都不再触碰任何标签读取。
 */
internal data class HomeRatingFilterSelection(
    val favoriteOnly: Boolean = false
) {
    fun isUnfiltered(): Boolean = !favoriteOnly

    fun hasFavoriteFilter(): Boolean = favoriteOnly

    fun requiresFavoriteKeys(): Boolean = favoriteOnly

    fun hasAnyFilter(): Boolean = favoriteOnly

    fun matches(isFavorite: Boolean): Boolean = if (favoriteOnly) isFavorite else true

    fun toggleFavoriteFilter(): HomeRatingFilterSelection = copy(favoriteOnly = !favoriteOnly)

    fun summaryLabel(): String? = if (favoriteOnly) "红心" else null
}

internal object HomeRatingFilterUiState {
    /** Keeps the choice while moving between library tabs. */
    var selection by mutableStateOf(HomeRatingFilterSelection())
}
