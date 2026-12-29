package com.ella.music.ui.components

import com.ella.music.ui.player.miniPlayerOpeningGesture
import com.ella.music.ui.display.LocalDisplaySettings
import com.ella.music.ui.player.miniMorphAnchor

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.BottomBarGlassEffect
import com.ella.music.data.model.Song
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    progress: Float = 0f,
    coverRotationEnabled: Boolean = true,
    albumArtUri: Uri? = null,
    loadCoverArt: ((Song) -> Bitmap?)? = null,
    backdrop: Backdrop? = null,
    liquidGlass: Boolean = false,
    surfaceColor: Color? = null,
    glassEffect: BottomBarGlassEffect = BottomBarGlassEffect.Blur,
    disableRefraction: Boolean = false,
    cornerRadiusDp: Float? = null,
    liquidGlassConfig: BottomBarLiquidGlassConfig? = null,
    compactProgress: Float = 0f,
    showQueueButton: Boolean = false,
    swipeUpToOpenPlayer: Boolean = true,
    isFloating: Boolean = true,
    dockedAtBottom: Boolean = false,
    // HyperOS-4 capsule bottom bar is 54.dp tall; match it so the pill aligns with the dock.
    os4Style: Boolean = false,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipPrevious: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    previousSongTitle: String? = null,
    nextSongTitle: String? = null,
    onShowQueue: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    /** 当前歌曲是否已收藏（实心心形）。 */
    isFavorite: Boolean = false,
    /** 点击心形收藏按钮。 */
    onToggleFavorite: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coverState = rememberMiniPlayerCoverModel(song, albumArtUri, loadCoverArt)
    // 流光进度环的配色基准：取封面代表色，色相在它附近偏移，
    // 于是进度环跟随封面动态变化，又不会和封面本身混成一片。
    val coverSeedColor by produceState<androidx.compose.ui.graphics.Color?>(initialValue = null, song.id) {
        value = withContext(Dispatchers.Default) {
            val bitmap = loadCoverArt?.invoke(song)
            if (bitmap != null) com.ella.music.ui.player.PlayerPalette.seedColor(bitmap) else null
        }
    }
    val songInfoTextState = rememberMiniPlayerSongInfoTextState(song)
    // 车机拟物质感令牌：面板渐变、键井、按键色、收藏红等，统一在此生成。
    val material = rememberMiniBarMaterial()
    // 车机：浮条圆角弧度与内部圆形封面保持一致（封面直径 76dp -> 半径 38dp），
    // 两者的圆弧视觉上连成一体。
    val resolvedCornerRadiusDp = (cornerRadiusDp ?: LocalBottomBarCornerRadiusDp.current)
        .coerceIn(0f, 38f)
    val liquidConfig = liquidGlassConfig ?: LocalBottomBarLiquidGlassConfig.current
    val glassBackdrop = backdrop
    val useGlassLayout = liquidGlass
    val compact = compactProgress.coerceIn(0f, 1f)
    // Keep the surface itself centred while it collapses, matching iOS/MeiloX's mini-player
    // transition.  The hit target remains the caller-provided layout bounds; only the drawn
    // surface and its contents move inward.
    val glassHorizontalPadding = androidx.compose.ui.unit.lerp(16.dp, 72.dp, compact)
    val isLight = MiuixTheme.colorScheme.background.simpleLuminance() > 0.5f
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    // 车机形态：mini 播放器需要与页面背景明显区分，单独用一档浮层色。
    val carSurfaceColor = carMiniPlayerSurfaceColor(isLight)

    var transitionDirection by remember { mutableIntStateOf(1) }
    val interactionSource = remember { MutableInteractionSource() }

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var travelPx by remember { mutableFloatStateOf(0f) }
    var hintStrength by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val previousLabel = stringResource(R.string.common_previous)
    val nextLabel = stringResource(R.string.common_next)
    val measurer = rememberTextMeasurer()
    val onSurfaceColor = MiuixTheme.colorScheme.onSurface
    val globalFontFamily = MiuixTheme.textStyles.main.fontFamily
    val hintStyle = remember(onSurfaceColor, globalFontFamily) {
        TextStyle(
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = onSurfaceColor,
            fontFamily = globalFontFamily
        )
    }
    val accentColor = MiuixTheme.colorScheme.primary
    val titleStyle = remember(accentColor, globalFontFamily) {
        TextStyle(
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            fontFamily = globalFontFamily
        )
    }
    val maxTitleWidthPx = with(LocalDensity.current) { 92.dp.toPx() }.toInt()
    val previousHint = remember(previousLabel, hintStyle) { measurer.measure(previousLabel, hintStyle) }
    val nextHint = remember(nextLabel, hintStyle) { measurer.measure(nextLabel, hintStyle) }
    val previousTitleHint = remember(previousSongTitle, titleStyle, maxTitleWidthPx) {
        previousSongTitle?.takeIf { it.isNotBlank() }?.let {
            measurer.measure(
                text = it,
                style = titleStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = maxTitleWidthPx)
            )
        }
    }
    val nextTitleHint = remember(nextSongTitle, titleStyle, maxTitleWidthPx) {
        nextSongTitle?.takeIf { it.isNotBlank() }?.let {
            measurer.measure(
                text = it,
                style = titleStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = maxTitleWidthPx)
            )
        }
    }
    val currentSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val currentSkipNext by rememberUpdatedState(onSkipNext)
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val maxTravelPx = with(LocalDensity.current) { 108.dp.toPx() }

    // 车机横屏：浮条收窄后需要在整行内居中，否则会贴到左侧。
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    ExpandedMiniPlayerSurface(
        glass = useGlassLayout || glassBackdrop != null || true,
        backdrop = glassBackdrop,
        cornerRadius = when {
            useGlassLayout -> resolvedCornerRadiusDp
            // 车机浮条做成胶囊：圆角接近圆形封面的半径，线条更优雅。
            else -> 48f
        },
        glassEffect = glassEffect,
        disableRefraction = disableRefraction,
        liquidConfig = liquidConfig,
        surfaceColor = surfaceColor ?: carSurfaceColor,
        containerColor = carSurfaceColor,
        opaqueSurface = true,
        // 车机形态：浮条必须明显浮在页面之上，否则浅色页面上几乎没有投影。
        // 但强度刻意收敛——侧栏与右侧列表都是扁平 MIUIX 风格，
        // 投影过重会让浮条变成孤立的实体浮雕，与整页割裂。
        // 贴身 32dp 中距阴影，配合外层环境光晕形成柔和双层。
        // 边界羽化之后阴影容易被化开的边缘吃掉，所以这里略加强，
        // 让浮条既有柔边、又有明确的悬浮感。
        shadowRadius = 32.dp,
        // 投影整体下移：浮条是压在上方，而不是对称发光。
        shadowOffsetY = 8.dp,
        shadowAlphaLight = carMiniPlayerShadowAlpha(isLight),
        shadowAlphaDark = carMiniPlayerShadowAlpha(isLight),
        edgeAlphaLight = carMiniPlayerEdgeAlpha(isLight),
        edgeAlphaDark = carMiniPlayerEdgeAlpha(isLight),
        // 拟物面板材质：上亮下暗渐变 + 顶棱高光 + 底缘暗边，与预览图一致。
        // 面板留一点通透：实心到底会显得死板，让底下的页面隐约透上来，
        // 配合磨砂颗粒才有"玻璃"的错觉。夜间再透一点，深色下磨砂感更明显。
        // 日间透得太多、底下的列表透上来太干扰，收一点；夜间保持通透。
        panelTopColor = material.topColor.copy(alpha = if (isLight) 0.92f else 0.80f),
        panelBottomColor = material.bottomColor.copy(alpha = if (isLight) 0.92f else 0.80f),
        panelTopHighlight = material.topEdgeHighlight,
        panelBottomEdge = material.bottomEdgeShade,
        // 柔和双层投影：贴身层表达接触感，外层环境光晕表达悬浮感。
        // 两层都要淡，避免与扁平侧栏割裂（预览图即此效果）。
        ambientShadowRadius = 56.dp,
        ambientShadowAlpha = carMiniPlayerGlowAlpha(isLight),
        // 阴影与边缘光晕画在裁剪之外，否则会被面板形状裁掉、等于没画。
        outerShadow = true,
        // 边缘柔光：内侧一圈递减的半透明描边，把硬边化成向外淡出的光晕；
        // 磨砂颗粒：细噪声覆盖，让实色面板不再是死色（Android 9 无 RenderEffect 时尤其需要）。
        // 玻璃光晕：一次真模糊的柔光，边缘不再有描边叠出来的毛刺。
        // 夜间是中性灰白（不再冷蓝），日间是偏冷的玻璃色，白底上也读得出通透感。
        edgeGlowColor = if (isLight) Color(0xFFB7C6DC) else Color(0xFFE9EDF6),
        // 烘成位图后模糊会把能量摊开，峰值比描边叠加低，透明度相应提高一档。
        edgeGlowAlpha = if (isLight) 0.42f else 0.40f,
        // 夜间光晕收窄一档：白天的深色背景上太宽的光晕会显得臃肿。
        // 仍然是真模糊，不会出现硬边；日间保持原样不动。
        edgeGlowRadius = if (isLight) 22.dp else 9.dp,
        frostGrainAlpha = if (isLight) 0.13f else 0.15f,
        // 车机横屏：mini 播放器是贴底的横向浮条，但需要更舒适的高度——
        // 不再只是刚好包住圆形封面，而是留出上下呼吸空间，视觉更舒展优雅。
        // 128dp 高度上限：容纳放大的封面与 68dp 按钮命中区，上下各留充足留白。
        modifier = modifier
            // 车机横屏：浮条横向加长（原 0.66 屏宽偏短，控件与信息挤在中段）。
            // 0.66 → 0.78 让浮条占据内容区更大的比例，横向更舒展。
            .fillMaxWidth(0.78f)
            // 车机：浮条高度略大于圆形封面直径（87dp），上下留出呼吸空间，
            // 视觉上更优雅从容，不再只是刚好裹住封面。
            .height(104.dp)
            .padding(horizontal = 16.dp)
            .miniMorphAnchor(radius = if (liquidGlass) resolvedCornerRadiusDp.dp else 0.dp)
            .pointerInput(song.id) {
                var dragAmount = 0f
                var passedThreshold = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAmount = 0f
                        passedThreshold = false
                    },
                    onHorizontalDrag = { change, amount ->
                        dragAmount += amount
                        change.consume()
                        settleJob?.cancel()
                        travelPx = sign(dragAmount) * maxTravelPx * (1f - exp(-abs(dragAmount) / maxTravelPx))
                        hintStrength = (abs(dragAmount) / swipeThresholdPx).coerceIn(0f, 1f)
                        val nowPassed = abs(dragAmount) >= swipeThresholdPx
                        if (nowPassed != passedThreshold) {
                            passedThreshold = nowPassed
                            if (nowPassed) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    },
                    onDragEnd = {
                        val commit = when {
                            dragAmount <= -swipeThresholdPx -> -1
                            dragAmount >= swipeThresholdPx -> 1
                            else -> 0
                        }
                        if (commit < 0) {
                            transitionDirection = 1
                            currentSkipNext()
                        } else if (commit > 0) {
                            transitionDirection = -1
                            currentSkipPrevious()
                        }
                        settleJob?.cancel()
                        settleJob = scope.launch {
                            animate(
                                initialValue = travelPx,
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 200)
                            ) { value, _ ->
                                travelPx = value
                                hintStrength = hintStrength * 0.86f
                            }
                            travelPx = 0f
                            hintStrength = 0f
                        }
                        dragAmount = 0f
                    },
                    onDragCancel = {
                        settleJob?.cancel()
                        settleJob = scope.launch {
                            animate(
                                initialValue = travelPx,
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 200)
                            ) { value, _ ->
                                travelPx = value
                                hintStrength = hintStrength * 0.86f
                            }
                            travelPx = 0f
                            hintStrength = 0f
                        }
                        dragAmount = 0f
                    }
                )
            }
            .miniPlayerOpeningGesture(song.id, swipeUpToOpenPlayer, onClick)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                }
            )
            .drawWithCache {
                val chevron = 4.5.dp.toPx()
                val chevronGap = 5.dp.toPx()
                val edgePadding = 14.dp.toPx()
                onDrawWithContent {
                    drawContent()
                    val travel = travelPx
                    val strength = hintStrength
                    if (strength <= 0.02f || travel == 0f) return@onDrawWithContent
                    val towardsPrevious = travel > 0f
                    val hint = if (towardsPrevious) previousHint else nextHint
                    val eased = (strength * strength * (3f - 2f * strength)).coerceIn(0f, 1f)
                    val textAlpha = 0.95f * eased
                    val midY = size.height / 2f
                    val direction = if (towardsPrevious) -1f else 1f

                    val chevronX = if (towardsPrevious) {
                        edgePadding + chevron
                    } else {
                        size.width - edgePadding - chevron
                    }

                    listOf(-chevron, chevron).forEach { dy ->
                        drawLine(
                            color = onSurfaceColor.copy(alpha = textAlpha),
                            start = Offset(chevronX - direction * chevron, midY + dy),
                            end = Offset(chevronX, midY),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    val titleHint = if (towardsPrevious) previousTitleHint else nextTitleHint
                    val lineGap = 1.5.dp.toPx()
                    if (titleHint != null) {
                        val totalHeight = hint.size.height + titleHint.size.height + lineGap
                        val startY = midY - totalHeight / 2f
                        if (towardsPrevious) {
                            val textX = chevronX + chevronGap + chevron
                            drawText(
                                textLayoutResult = hint,
                                color = onSurfaceColor.copy(alpha = textAlpha),
                                topLeft = Offset(textX, startY)
                            )
                            drawText(
                                textLayoutResult = titleHint,
                                color = accentColor.copy(alpha = textAlpha),
                                topLeft = Offset(textX, startY + hint.size.height + lineGap)
                            )
                        } else {
                            val textRight = chevronX - chevronGap - chevron
                            drawText(
                                textLayoutResult = hint,
                                color = onSurfaceColor.copy(alpha = textAlpha),
                                topLeft = Offset(textRight - hint.size.width, startY)
                            )
                            drawText(
                                textLayoutResult = titleHint,
                                color = accentColor.copy(alpha = textAlpha),
                                topLeft = Offset(textRight - titleHint.size.width, startY + hint.size.height + lineGap)
                            )
                        }
                    } else {
                        val textX = if (towardsPrevious) {
                            chevronX + chevronGap + chevron
                        } else {
                            chevronX - chevronGap - chevron - hint.size.width
                        }
                        drawText(
                            textLayoutResult = hint,
                            color = onSurfaceColor.copy(alpha = textAlpha),
                            topLeft = Offset(textX, midY - hint.size.height / 2f)
                        )
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 车机：撑满浮条高度，让 Row 内的按钮、文字与封面真正竖向居中，
                // 否则内容会贴着浮条上沿，看起来图标偏上。
                .fillMaxHeight()
                .graphicsLayer { translationX = travelPx }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 车机形态：歌名/歌手在左，四个控制按钮分散居中，圆形封面贴近右侧。
                // mini 播放器歌词功能已整体移除，右侧空间交给圆形封面。
                val carCover: @Composable () -> Unit = {
                    if (isFloating) {
                        // 玻璃唱片窗：外圈沟槽 + 细彩虹流光进度环，进度不再用细环表达。
                        MiniCoverDisc(
                            material = material,
                            progress = progress,
                            coverSeedColor = coverSeedColor,
                            isPlaying = isPlaying,
                            isDark = !isLight,
                            discSize = 87.dp,
                            coverSize = 79.dp,
                            coverContent = {
                                MiniPlayerCoverProgress(
                                    coverState = coverState,
                                    isPlaying = isPlaying,
                                    progress = progress,
                                    coverRotationEnabled = coverRotationEnabled,
                                    coverSize = 79.dp,
                                    ringSize = 87.dp,
                                    drawProgressRing = false
                                )
                            }
                        )                    } else {
                        MiniPlayerSquareCover(
                            coverState = coverState,
                            size = 79.dp,
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                }

                // 车机形态顺序：播放列表 / 上一曲 / 播放 / 下一曲 / 心形收藏 / 歌名（歌手）。
                // 圆形封面固定在最右侧，浮条整体从左到右依次排开。
                // 拟物按键：次级键为浅凹井，播放键为微凸球面实体键。
                // 播放列表按钮：自绘「播放三角 + 三条横线」，用品牌强调色着色（随日夜自适应），
                // 描边加粗且不套任何遮罩底板，一眼能认出是播放列表；点击行为不变。
                IconButton(
                    onClick = onShowQueue,
                    modifier = Modifier
                        .size(44.dp)
                        .offset(x = (-4).dp)
                ) {
                    val queueTitle = stringResource(R.string.player_queue_title)
                    val queueIconPath = remember { Path() }
                    Canvas(
                        modifier = Modifier
                            .size(30.dp)
                            .semantics { contentDescription = queueTitle }
                    ) {
                        val queueColor = material.queueIcon
                        val strokeWidth = 3.4.dp.toPx()
                        val centerY = size.height / 2f
                        // 左侧播放三角
                        val triangleHeight = size.height * 0.52f
                        val triangleWidth = triangleHeight * 0.88f
                        val triangleCenterX = size.width * 0.16f
                        // 复用路径：以前每帧新建一个 Path，mini 播放器常驻可见，车机小堆上很致命。
                        queueIconPath.reset()
                        val playTriangle = queueIconPath.apply {
                            moveTo(triangleCenterX - triangleWidth / 2f, centerY - triangleHeight / 2f)
                            lineTo(triangleCenterX - triangleWidth / 2f, centerY + triangleHeight / 2f)
                            lineTo(triangleCenterX + triangleWidth / 2f, centerY)
                            close()
                        }
                        drawPath(playTriangle, color = queueColor)
                        // 右侧三条横线
                        val lineStart = size.width * 0.34f
                        val lineEnd = size.width * 0.98f
                        val lineGap = size.height * 0.26f
                        for (index in 0..2) {
                            val lineY = centerY - lineGap + index * lineGap
                            drawLine(
                                color = queueColor,
                                start = Offset(lineStart, lineY),
                                end = Offset(lineEnd, lineY),
                                strokeWidth = strokeWidth,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                MiniPlayerTransportControls(
                    isPlaying = isPlaying,
                    showPrevious = !showQueueButton,
                    onPlayPause = onPlayPause,
                    onPrevious = { onSkipPrevious() },
                    onNext = { onSkipNext() }
                )
                Spacer(modifier = Modifier.width(12.dp))

                // 心形收藏按钮：未收藏为空心红，已收藏为实心红。
                MiniFavoriteKey(
                    material = material,
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(72.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))

                // 歌名/歌手：紧贴右侧圆形封面，右对齐显示；
                // 长歌名自动向左延伸（受 weight 约束，不会压到心形收藏按钮），
                // 仍放不下时自动换行，最多两行。
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center
                ) {
                    top.yukonga.miuix.kmp.basic.Text(
                        text = songInfoTextState.primary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    top.yukonga.miuix.kmp.basic.Text(
                        text = songInfoTextState.secondary,
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showQueueButton) {
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onShowQueue, modifier = Modifier.size(44.dp)) {
                        PlayerQueueListIcon(
                            contentDescription = stringResource(R.string.player_queue_title),
                            color = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                // 歌名与封面之间的浅刻隔断，分区更清晰。
                MiniMetaDivider(material = material)
                Spacer(modifier = Modifier.width(16.dp))
                // 圆形封面贴右；上滑/点击打开播放页。
                Box(modifier = Modifier.miniPlayerOpeningGesture(song.id, swipeUpToOpenPlayer, onClick)) {
                    carCover()
                }
            }


        if (dockedAtBottom) {
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
    }

    if (!isFloating) {
        val clampedProgress = progress.coerceIn(0f, 1f)
        val trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        val progressColor = MiuixTheme.colorScheme.primary
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.TopCenter)
        ) {
            drawRect(color = trackColor)
            if (clampedProgress > 0f) {
                drawRect(
                    color = progressColor,
                    size = size.copy(width = size.width * clampedProgress)
                )
            }
        }
    }
}
}
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun CompactMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    progress: Float = 0f,
    coverRotationEnabled: Boolean = true,
    albumArtUri: Uri? = null,
    loadCoverArt: ((Song) -> Bitmap?)? = null,
    backdrop: Backdrop? = null,
    glassEffect: BottomBarGlassEffect = BottomBarGlassEffect.Blur,
    disableRefraction: Boolean = false,
    cornerRadiusDp: Float? = null,
    liquidGlassConfig: BottomBarLiquidGlassConfig? = null,
    compactProgress: Float = 0f,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    previousSongTitle: String? = null,
    nextSongTitle: String? = null,
    showSkipButton: Boolean = true,
    swipeUpToOpenPlayer: Boolean = true,
    os4Style: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val coverState = rememberMiniPlayerCoverModel(song, albumArtUri, loadCoverArt)
    val songInfoState = rememberMiniPlayerSongInfoTextState(song)
    var transitionDirection by remember { mutableIntStateOf(1) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var travelPx by remember { mutableFloatStateOf(0f) }
    var hintStrength by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val previousLabel = stringResource(R.string.common_previous)
    val nextLabel = stringResource(R.string.common_next)
    val measurer = rememberTextMeasurer()
    val onSurfaceColor = MiuixTheme.colorScheme.onSurface
    val globalFontFamily = MiuixTheme.textStyles.main.fontFamily
    val hintStyle = remember(onSurfaceColor, globalFontFamily) {
        TextStyle(
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = onSurfaceColor,
            fontFamily = globalFontFamily
        )
    }
    val accentColor = MiuixTheme.colorScheme.primary
    val titleStyle = remember(accentColor, globalFontFamily) {
        TextStyle(
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            fontFamily = globalFontFamily
        )
    }
    val maxTitleWidthPx = with(LocalDensity.current) { 92.dp.toPx() }.toInt()
    val previousHint = remember(previousLabel, hintStyle) { measurer.measure(previousLabel, hintStyle) }
    val nextHint = remember(nextLabel, hintStyle) { measurer.measure(nextLabel, hintStyle) }
    val previousTitleHint = remember(previousSongTitle, titleStyle, maxTitleWidthPx) {
        previousSongTitle?.takeIf { it.isNotBlank() }?.let {
            measurer.measure(
                text = it,
                style = titleStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = maxTitleWidthPx)
            )
        }
    }
    val nextTitleHint = remember(nextSongTitle, titleStyle, maxTitleWidthPx) {
        nextSongTitle?.takeIf { it.isNotBlank() }?.let {
            measurer.measure(
                text = it,
                style = titleStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = maxTitleWidthPx)
            )
        }
    }
    val maxTravelPx = with(LocalDensity.current) { 96.dp.toPx() }
    val skipNextState by androidx.compose.runtime.rememberUpdatedState(onSkipNext)
    val skipPreviousState by androidx.compose.runtime.rememberUpdatedState(onSkipPrevious)
    val swipeThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.toPx() }
    val compact = compactProgress.coerceIn(0f, 1f)
    // HyperOS-4 capsule bottom bar is 54.dp tall; match it so the collapsed player stays
    // flush with the capsule row.
    val compactHeight = 68.dp
    val coverSize = 48.dp
    val ringSize = 54.dp
    val startPadding = 12.dp

    GlassPill(
        backdrop = backdrop,
        modifier = modifier
            .miniMorphAnchor(radius = (cornerRadiusDp ?: LocalBottomBarCornerRadiusDp.current).dp)
            .fillMaxWidth()
            .height(compactHeight)
            .pointerInput(song.id, swipeThreshold) {
                var dragAmount = 0f
                var passedThreshold = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAmount = 0f
                        passedThreshold = false
                    },
                    onHorizontalDrag = { change, amount ->
                        dragAmount += amount
                        change.consume()
                        settleJob?.cancel()
                        travelPx = sign(dragAmount) * maxTravelPx * (1f - exp(-abs(dragAmount) / maxTravelPx))
                        hintStrength = (abs(dragAmount) / swipeThreshold).coerceIn(0f, 1f)
                        val nowPassed = abs(dragAmount) >= swipeThreshold
                        if (nowPassed != passedThreshold) {
                            passedThreshold = nowPassed
                            if (nowPassed) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    },
                    onDragEnd = {
                        val commit = when {
                            dragAmount <= -swipeThreshold -> -1
                            dragAmount >= swipeThreshold -> 1
                            else -> 0
                        }
                        if (commit < 0) {
                            transitionDirection = 1
                            skipNextState()
                        } else if (commit > 0) {
                            transitionDirection = -1
                            skipPreviousState()
                        }
                        settleJob?.cancel()
                        settleJob = scope.launch {
                            animate(
                                initialValue = travelPx,
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 200)
                            ) { value, _ ->
                                travelPx = value
                                hintStrength = hintStrength * 0.86f
                            }
                            travelPx = 0f
                            hintStrength = 0f
                        }
                        dragAmount = 0f
                    },
                    onDragCancel = {
                        settleJob?.cancel()
                        settleJob = scope.launch {
                            animate(
                                initialValue = travelPx,
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 200)
                            ) { value, _ ->
                                travelPx = value
                                hintStrength = hintStrength * 0.86f
                            }
                            travelPx = 0f
                            hintStrength = 0f
                        }
                        dragAmount = 0f
                    }
                )
            }
            .drawWithCache {
                val chevron = 4.5.dp.toPx()
                val chevronGap = 5.dp.toPx()
                val edgePadding = 14.dp.toPx()
                onDrawWithContent {
                    drawContent()
                    val travel = travelPx
                    val strength = hintStrength
                    if (strength <= 0.02f || travel == 0f) return@onDrawWithContent
                    val towardsPrevious = travel > 0f
                    val hint = if (towardsPrevious) previousHint else nextHint
                    val eased = (strength * strength * (3f - 2f * strength)).coerceIn(0f, 1f)
                    val textAlpha = 0.95f * eased
                    val midY = size.height / 2f
                    val direction = if (towardsPrevious) -1f else 1f

                    val chevronX = if (towardsPrevious) {
                        edgePadding + chevron
                    } else {
                        size.width - edgePadding - chevron
                    }

                    listOf(-chevron, chevron).forEach { dy ->
                        drawLine(
                            color = onSurfaceColor.copy(alpha = textAlpha),
                            start = Offset(chevronX - direction * chevron, midY + dy),
                            end = Offset(chevronX, midY),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    val titleHint = if (towardsPrevious) previousTitleHint else nextTitleHint
                    val lineGap = 1.5.dp.toPx()
                    if (titleHint != null) {
                        val totalHeight = hint.size.height + titleHint.size.height + lineGap
                        val startY = midY - totalHeight / 2f
                        if (towardsPrevious) {
                            val textX = chevronX + chevronGap + chevron
                            drawText(
                                textLayoutResult = hint,
                                color = onSurfaceColor.copy(alpha = textAlpha),
                                topLeft = Offset(textX, startY)
                            )
                            drawText(
                                textLayoutResult = titleHint,
                                color = accentColor.copy(alpha = textAlpha),
                                topLeft = Offset(textX, startY + hint.size.height + lineGap)
                            )
                        } else {
                            val textRight = chevronX - chevronGap - chevron
                            drawText(
                                textLayoutResult = hint,
                                color = onSurfaceColor.copy(alpha = textAlpha),
                                topLeft = Offset(textRight - hint.size.width, startY)
                            )
                            drawText(
                                textLayoutResult = titleHint,
                                color = accentColor.copy(alpha = textAlpha),
                                topLeft = Offset(textRight - titleHint.size.width, startY + hint.size.height + lineGap)
                            )
                        }
                    } else {
                        val textX = if (towardsPrevious) {
                            chevronX + chevronGap + chevron
                        } else {
                            chevronX - chevronGap - chevron - hint.size.width
                        }
                        drawText(
                            textLayoutResult = hint,
                            color = onSurfaceColor.copy(alpha = textAlpha),
                            topLeft = Offset(textX, midY - hint.size.height / 2f)
                        )
                    }
                }
            },
        cornerRadiusDp = cornerRadiusDp,
        glassEffect = glassEffect,
        disableRefraction = disableRefraction,
        liquidGlassConfig = liquidGlassConfig,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(compactHeight)
                .padding(start = startPadding, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(compactHeight)
                    .graphicsLayer { translationX = travelPx; alpha = 1f - hintStrength * 0.55f }
                    .miniPlayerOpeningGesture(song.id, swipeUpToOpenPlayer, onClick)

                    .then(
                        if (onLongClick != null) {
                            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                        } else {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClick
                            )
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniPlayerCoverProgress(
                    coverState = coverState,
                    isPlaying = isPlaying,
                    progress = progress,
                    coverRotationEnabled = coverRotationEnabled,
                    coverSize = coverSize,
                    ringSize = ringSize
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    top.yukonga.miuix.kmp.basic.Text(
                        text = songInfoState.primary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    top.yukonga.miuix.kmp.basic.Text(
                        text = songInfoState.secondary,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier.size(36.dp).graphicsLayer { alpha = 1f - hintStrength }
            ) {
                Icon(
                    painter = painterResource(id = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play_legacy),
                    contentDescription = if (isPlaying) stringResource(R.string.common_pause) else stringResource(R.string.common_play),
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            if (showSkipButton) {
                IconButton(
                    onClick = {
                        transitionDirection = 1
                        onSkipNext()
                    },
                    modifier = Modifier.size(36.dp).graphicsLayer { alpha = 1f - hintStrength }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_skip_next),
                        contentDescription = stringResource(R.string.common_next),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * 迷你播放器的三个播放操作按钮。
 *
 * 车机形态：按钮整体放到最左侧（驾驶员一侧），按钮之间拉开间距，
 * 按钮与图标都放大，触屏与旋钮操作都更从容。
 *
 * 视觉上采用克制的拟物：次级键为浅凹键井，播放键为微凸球面实体键。
 * 深度刻意压低——侧栏与右侧列表是扁平 MIUIX 风格，
 * 浮条若做成实体浮雕会与整页视觉体系割裂。
 */
@Composable
private fun MiniPlayerTransportControls(
    isPlaying: Boolean,
    showPrevious: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val material = rememberMiniBarMaterial()
    val buttonSize = 72.dp
    val gap = 8.dp
    if (showPrevious) {
        Box(modifier = Modifier.size(buttonSize), contentAlignment = Alignment.Center) {
            MiniKeyWell(material = material, size = buttonSize)
            IconButton(onClick = onPrevious, modifier = Modifier.size(buttonSize)) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_skip_previous),
                    contentDescription = stringResource(R.string.common_previous),
                    tint = material.iconSolid,
                    modifier = Modifier.size(35.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(gap))
    }
    // 播放键：唯一的凸起实体键，也是视觉焦点。
    Box(modifier = Modifier.size(buttonSize), contentAlignment = Alignment.Center) {
        MiniKeyWell(material = material, size = buttonSize)
        MiniPlayKey(
            material = material,
            isPlaying = isPlaying,
            onClick = onPlayPause,
            modifier = Modifier.size(buttonSize),
            keySize = 62.dp,
            iconSize = 54.dp
        )
    }
    Spacer(modifier = Modifier.width(gap))
    Box(modifier = Modifier.size(buttonSize), contentAlignment = Alignment.Center) {
        MiniKeyWell(material = material, size = buttonSize)
        IconButton(onClick = onNext, modifier = Modifier.size(buttonSize)) {
            Icon(
                painter = painterResource(id = R.drawable.ic_skip_next),
                contentDescription = stringResource(R.string.common_next),
                tint = material.iconSolid,
                modifier = Modifier.size(35.dp)
            )
        }
    }
}

/** Expanded and compact players share the same glass drawing/capture order. */
@Composable
private fun ExpandedMiniPlayerSurface(
    glass: Boolean,
    backdrop: Backdrop?,
    cornerRadius: Float,
    glassEffect: BottomBarGlassEffect,
    disableRefraction: Boolean,
    liquidConfig: BottomBarLiquidGlassConfig,
    surfaceColor: Color,
    containerColor: Color? = null,
    opaqueSurface: Boolean = false,
    shadowRadius: androidx.compose.ui.unit.Dp = 10.dp,
    shadowAlphaLight: Float = 0.1f,
    shadowAlphaDark: Float = 0.2f,
    edgeAlphaLight: Float? = null,
    edgeAlphaDark: Float? = null,
    ambientShadowRadius: androidx.compose.ui.unit.Dp = 0.dp,
    ambientShadowAlpha: Float = 0f,
    // 拟物增强：投影下移 + 边缘柔光 + 磨砂颗粒（默认关闭，透传给 GlassPill）。
    shadowOffsetY: androidx.compose.ui.unit.Dp = 0.dp,
    edgeGlowColor: androidx.compose.ui.graphics.Color? = null,
    edgeGlowAlpha: Float = 0f,
    frostGrainAlpha: Float = 0f,
    edgeGlowRadius: androidx.compose.ui.unit.Dp = 0.dp,
    outerShadow: Boolean = false,
    panelTopColor: Color? = null,
    panelBottomColor: Color? = null,
    panelTopHighlight: Color? = null,
    panelBottomEdge: Color? = null,
    modifier: Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    if (glass) {
        GlassPill(
            backdrop = backdrop,
            modifier = modifier,
            cornerRadiusDp = cornerRadius,
            // 车机 mini：上限跟随传入圆角本身，避免 GlassPill 默认 32f 把 38f 封面弧度压回。
            maxCornerRadiusDp = cornerRadius,
            glassEffect = glassEffect,
            disableRefraction = disableRefraction,
            liquidGlassConfig = liquidConfig,
            opaqueSurface = opaqueSurface,
            touchHighlight = true,
            containerColor = containerColor,
            shadowRadius = shadowRadius,
            shadowAlphaLight = shadowAlphaLight,
            shadowAlphaDark = shadowAlphaDark,
            edgeAlphaLight = edgeAlphaLight,
            edgeAlphaDark = edgeAlphaDark,
            ambientShadowRadius = ambientShadowRadius,
            ambientShadowAlpha = ambientShadowAlpha,
            shadowOffsetY = shadowOffsetY,
            edgeGlowColor = edgeGlowColor,
            edgeGlowAlpha = edgeGlowAlpha,
            frostGrainAlpha = frostGrainAlpha,
            edgeGlowRadius = edgeGlowRadius,
            outerShadow = outerShadow,
            panelTopColor = panelTopColor,
            panelBottomColor = panelBottomColor,
            panelTopHighlight = panelTopHighlight,
            panelBottomEdge = panelBottomEdge,
            content = content
        )
    } else {
        Box(modifier = modifier.background(surfaceColor), content = content)
    }
}
