package com.ella.music.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.ella.music.data.CoverDecodeGate
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 列表滚动时推迟封面解码。
 *
 * 车机滑动时如果同时在解码封面，CPU 会被抢走，滑动就不跟手（实测帧率掉到 30fps）。
 * 这里的做法是：滚动期间新出现的行先不急着解码，滚动停下来再补上，
 * 所以滑动过程只画已经缓存好的图。
 *
 * 用 [LazyListState.isScrollInProgress] 判断 fling（惯性滚动）也算滚动，
 * 因此快速划动同样受保护。
 */
@Composable
fun CoverDecodeScrollGuard(listState: LazyListState) {
    val token = remember(listState) { Any() }
    LaunchedEffect(listState, token) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) CoverDecodeGate.beginScroll(token)
                else CoverDecodeGate.endScroll(token)
            }
    }
    DisposableEffect(listState, token) {
        onDispose {
            // 列表离开组合时必须注销，否则闸门会被永久关住，封面再也不解码。
            CoverDecodeGate.endScroll(token)
        }
    }
}

/**
 * 网格版本（乐款、分类等）：封面也是在滚动时解码的，同样要推迟。
 */
@Composable
fun CoverDecodeScrollGuard(gridState: LazyGridState) {
    val token = remember(gridState) { Any() }
    LaunchedEffect(gridState, token) {
        snapshotFlow { gridState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) CoverDecodeGate.beginScroll(token)
                else CoverDecodeGate.endScroll(token)
            }
    }
    DisposableEffect(gridState, token) {
        onDispose { CoverDecodeGate.endScroll(token) }
    }
}
