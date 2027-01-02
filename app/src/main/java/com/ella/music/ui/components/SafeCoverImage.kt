package com.ella.music.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size

/**
 * Provided true on player surfaces: while the next track's artwork is still decoding the
 * previous track's painter stays visible instead of dropping to the default cover.
 */
val LocalRetainCoverArtwork = compositionLocalOf { false }

@Composable
fun SafeCoverImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    sizePx: Int = 1200,
    loadOriginal: Boolean = false,
    showDefaultPlaceholder: Boolean = true,
    artworkIdentity: String? = null
) {
    val context = LocalContext.current
    val lane = LocalLibraryMorphLane.current
    val artworkKey = artworkIdentity?.let { song -> lane?.let { LibraryArtworkKey(it.id, song) } }
    val retainArtwork = LocalRetainCoverArtwork.current
    var artworkReady by remember(model, sizePx, loadOriginal) {
        mutableStateOf(model is Bitmap && !model.isRecycled)
    }
    var retainedPainter by remember { mutableStateOf<Painter?>(null) }
    // 上一张已经画过的位图：下一张封面还没解好时先留住它，封面就不会闪一下再出现。
    var retainedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val retainedImage = remember(retainedBitmap) { retainedBitmap?.asImageBitmap() }
    if (lane != null && artworkKey != null) {
        SideEffect { lane.scene.artworkReady[artworkKey] = artworkReady }
        DisposableEffect(lane.scene, artworkKey) {
            onDispose { lane.scene.artworkReady.remove(artworkKey) }
        }
    }
    // 已解码好的位图直接画，不再交给 Coil。
    //
    // 换歌时封面短暂消失再出现一次的根因就在这里：位图原先仍被交给 Coil，
    // 而 Coil 在拿到新请求后会先给出空画笔，直到解码完成才补上真正的图，
    // 中间那一帧就是空白。封面墙没有 morph lane（artworkKey 为 null），
    // 因此这条路径必然被走到。位图直接画就没有这个空档。
    val bitmapModel = (model as? Bitmap)?.takeIf { !it.isRecycled }
    val effectiveModel: Any? = if (model is Bitmap) bitmapModel else model
    val bitmapImage = remember(bitmapModel) { bitmapModel?.asImageBitmap() }
    // 封面加载埋点用的标识：尽量用稳定的歌曲键，避免每次重组重新拼字符串。
    val coverKey = remember(artworkIdentity, effectiveModel) {
        artworkIdentity ?: effectiveModel?.toString() ?: "none"
    }
    val viaCoil = effectiveModel != null && effectiveModel !is Bitmap
    LaunchedEffect(bitmapModel) {
        if (bitmapModel != null) retainedBitmap = bitmapModel
    }
    val request = remember(context, effectiveModel, sizePx, loadOriginal) {
        if (effectiveModel is Bitmap) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(effectiveModel)
                .apply {
                    if (loadOriginal) {
                        size(Size.ORIGINAL)
                    } else {
                        size(sizePx)
                    }
                }
                .build()
        }
    }
    // 封面加载埋点：记下走的是位图直画还是 Coil 解码，以及解码耗时。
    // 「封面闪一下」只能来自 Coil 这条路（解码完成前没有画面），
    // 日志里有这几行，排查时就不用再靠读代码去猜。
    LaunchedEffect(coverKey, viaCoil, sizePx) {
        if (effectiveModel == null) return@LaunchedEffect
        CoverLoadDiagnostics.recordRequest(key = coverKey, viaCoil = viaCoil, sizePx = sizePx)
        // 位图直画没有解码等待，请求与完成在同一协程里紧接着记，保证配对顺序。
        if (!viaCoil) {
            CoverLoadDiagnostics.recordDecoded(key = coverKey, viaCoil = false)
        }
    }

    Box(modifier = modifier) {
        if (showDefaultPlaceholder && effectiveModel == null) {
            DefaultAlbumCover(modifier = Modifier.fillMaxSize())
        } else if (retainArtwork && !artworkReady) {
            // 下一张封面还没解好时，先留住上一张：画面不会整块空掉一帧。
            if (retainedImage != null) {
                Image(
                    bitmap = retainedImage,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale
                )
            } else {
                retainedPainter?.let {
                    Image(
                        painter = it,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale
                    )
                }
            }
        }
        if (bitmapImage != null) {
            Image(
                bitmap = bitmapImage,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        } else if (effectiveModel != null) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onSuccess = { state ->
                    artworkReady = true
                    retainedPainter = state.painter
                    CoverLoadDiagnostics.recordDecoded(key = coverKey, viaCoil = true)
                },
                onError = { state ->
                    CoverLoadDiagnostics.recordFailed(
                        key = coverKey,
                        reason = "coil: " + state.result.throwable.javaClass.simpleName
                    )
                }
            )
        }
    }
}
