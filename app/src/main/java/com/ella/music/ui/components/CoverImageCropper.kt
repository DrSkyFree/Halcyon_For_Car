package com.ella.music.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.ella.music.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownItem
import com.ella.music.ui.components.EllaSpinnerPreference
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    TOP, BOTTOM, LEFT, RIGHT, CENTER, NONE
}

internal fun initialSquareCropRect(imageBounds: Rect, aspectRatio: Float?): Rect {
    val initSize = min(imageBounds.width, imageBounds.height)
    val ratio = aspectRatio ?: 1f
    val (width, height) = if (ratio >= 1f) {
        val width = initSize
        width to width / ratio
    } else {
        val height = initSize
        (height * ratio) to height
    }
    val left = imageBounds.left + (imageBounds.width - width) / 2f
    val top = imageBounds.top + (imageBounds.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

internal fun hitCropHandle(touch: Offset, rect: Rect, tolerance: Float): CropHandle {
    val leftHit = touch.x in (rect.left - tolerance)..(rect.left + tolerance)
    val rightHit = touch.x in (rect.right - tolerance)..(rect.right + tolerance)
    val topHit = touch.y in (rect.top - tolerance)..(rect.top + tolerance)
    val bottomHit = touch.y in (rect.bottom - tolerance)..(rect.bottom + tolerance)
    return when {
        leftHit && topHit -> CropHandle.TOP_LEFT
        rightHit && topHit -> CropHandle.TOP_RIGHT
        leftHit && bottomHit -> CropHandle.BOTTOM_LEFT
        rightHit && bottomHit -> CropHandle.BOTTOM_RIGHT
        leftHit && touch.y in rect.top..rect.bottom -> CropHandle.LEFT
        rightHit && touch.y in rect.top..rect.bottom -> CropHandle.RIGHT
        topHit && touch.x in rect.left..rect.right -> CropHandle.TOP
        bottomHit && touch.x in rect.left..rect.right -> CropHandle.BOTTOM
        touch.x in rect.left..rect.right && touch.y in rect.top..rect.bottom -> CropHandle.CENTER
        else -> CropHandle.NONE
    }
}

internal fun moveCropRect(
    handle: CropHandle,
    oldRect: Rect,
    dragAmount: Offset,
    bounds: Rect,
    minSize: Float,
    aspectRatio: Float?
): Rect {
    if (handle == CropHandle.NONE) return oldRect
    val safeMinW = min(minSize, bounds.width)
    val safeMinH = min(minSize, bounds.height)
    if (handle == CropHandle.CENTER) {
        val maxDx = (bounds.right - oldRect.right).coerceAtLeast(0f)
        val minDx = (bounds.left - oldRect.left).coerceAtMost(0f)
        val maxDy = (bounds.bottom - oldRect.bottom).coerceAtLeast(0f)
        val minDy = (bounds.top - oldRect.top).coerceAtMost(0f)
        return oldRect.translate(
            dragAmount.x.coerceIn(minDx, maxDx),
            dragAmount.y.coerceIn(minDy, maxDy)
        )
    }

    var left = oldRect.left
    var top = oldRect.top
    var right = oldRect.right
    var bottom = oldRect.bottom
    when (handle) {
        CropHandle.TOP_LEFT -> { left += dragAmount.x; top += dragAmount.y }
        CropHandle.TOP_RIGHT -> { right += dragAmount.x; top += dragAmount.y }
        CropHandle.BOTTOM_LEFT -> { left += dragAmount.x; bottom += dragAmount.y }
        CropHandle.BOTTOM_RIGHT -> { right += dragAmount.x; bottom += dragAmount.y }
        CropHandle.LEFT -> left += dragAmount.x
        CropHandle.RIGHT -> right += dragAmount.x
        CropHandle.TOP -> top += dragAmount.y
        CropHandle.BOTTOM -> bottom += dragAmount.y
        CropHandle.CENTER, CropHandle.NONE -> Unit
    }
    left = left.coerceIn(bounds.left, maxOf(bounds.left, right - safeMinW))
    right = right.coerceIn(minOf(bounds.right, left + safeMinW), bounds.right)
    top = top.coerceIn(bounds.top, maxOf(bounds.top, bottom - safeMinH))
    bottom = bottom.coerceIn(minOf(bounds.bottom, top + safeMinH), bounds.bottom)
    if (aspectRatio == null) return Rect(left, top, right, bottom)

    var width = right - left
    var height = bottom - top
    val useWidthAsBasis = when (handle) {
        CropHandle.LEFT, CropHandle.RIGHT -> true
        CropHandle.TOP, CropHandle.BOTTOM -> false
        else -> abs(dragAmount.x) >= abs(dragAmount.y)
    }
    if (useWidthAsBasis) {
        height = width / aspectRatio
        if (height > bounds.height) {
            height = bounds.height
            width = height * aspectRatio
        }
        if (height < safeMinH) {
            height = safeMinH
            width = height * aspectRatio
        }
    } else {
        width = height * aspectRatio
        if (width > bounds.width) {
            width = bounds.width
            height = width / aspectRatio
        }
        if (width < safeMinW) {
            width = safeMinW
            height = width / aspectRatio
        }
    }
    when (handle) {
        CropHandle.TOP_LEFT -> { left = right - width; top = bottom - height }
        CropHandle.TOP_RIGHT -> { right = left + width; top = bottom - height }
        CropHandle.BOTTOM_LEFT -> { left = right - width; bottom = top + height }
        CropHandle.BOTTOM_RIGHT -> { right = left + width; bottom = top + height }
        CropHandle.LEFT -> {
            left = right - width
            val cy = (top + bottom) / 2f
            top = cy - height / 2f
            bottom = cy + height / 2f
        }
        CropHandle.RIGHT -> {
            right = left + width
            val cy = (top + bottom) / 2f
            top = cy - height / 2f
            bottom = cy + height / 2f
        }
        CropHandle.TOP -> {
            top = bottom - height
            val cx = (left + right) / 2f
            left = cx - width / 2f
            right = cx + width / 2f
        }
        CropHandle.BOTTOM -> {
            bottom = top + height
            val cx = (left + right) / 2f
            left = cx - width / 2f
            right = cx + width / 2f
        }
        CropHandle.CENTER, CropHandle.NONE -> Unit
    }
    if (left < bounds.left) {
        val offset = bounds.left - left
        left += offset
        right += offset
    }
    if (right > bounds.right) {
        val offset = right - bounds.right
        left -= offset
        right -= offset
    }
    if (top < bounds.top) {
        val offset = bounds.top - top
        top += offset
        bottom += offset
    }
    if (bottom > bounds.bottom) {
        val offset = bottom - bounds.bottom
        top -= offset
        bottom -= offset
    }
    return Rect(left, top, right, bottom)
}
