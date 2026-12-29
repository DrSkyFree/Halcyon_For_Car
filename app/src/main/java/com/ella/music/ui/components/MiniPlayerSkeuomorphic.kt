package com.ella.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ella.music.R
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 车机横屏 Mini 播放器的拟物视觉零件。
 *
 * 设计约束（三条，均来自实际落地要求）：
 * 1. **拟物强度克制**：侧栏与右侧列表是扁平 MIUIX 风格，浮条只做「略微浮起」，
 *    键位只做「浅凹 / 微凸」，不做实体浮雕，否则整页视觉体系会被撕裂。
 * 2. **图标降饱和但可辨**：纯黑 / 纯白图标在车机大屏上过于刺眼，
 *    改用带一点冷灰的中性色，播放键用柔化后的品牌蓝。
 * 3. **Android 9.0 兼容**：只用基础绘制 + 渐变 + Canvas，
 *    避开 API 31+ 的 RenderEffect / RuntimeShader / BlurModifier。
 */

/**
 * 浅色主题下的次级键图标色。
 *
 * 日间要求"看得清但不突兀"：接近黑的冷灰蓝，在浅色面板上对比足够强，
 * 又不像纯黑那样在阳光下显脏发闷。
 */
internal val MiniIconSolidLight = Color(0xFF1E2333)

/**
 * 夜间主题下的次级键图标色。
 *
 * 夜间要求"看得见但不刺眼"：比纯白暗两档的冷灰，夜里读得出，
 * 但暗处长时间盯也不会觉得屏幕发亮。
 */
internal val MiniIconSolidDark = Color(0xFFD4D4D6)

/**
 * 日间的莫兰迪蓝：低饱和的灰蓝，白天环境光强也够抓眼，又不刺眼。
 *
 * 彩度压低的好处是亮度不低但刺眼度低，长时间看不累，
 * 也不会在浅色面板上显脏。
 */
internal val MiniAccentLight = Color(0xFF3C6AD8)

/**
 * 夜间的莫兰迪绿：比日间更柔更暗，深色底上不刺眼。
 *
 * 夜里高饱和的按键会显得"发亮"、抢戏；
 * 这一档把彩度和亮度都压下来，只留一点柔和的绿意。
 */
internal val MiniAccentDark = Color(0xFF8FA795)

/**
 * 车机浮条的材质参数。
 *
 * 阴影刻意只用两层（贴身 + 中距），比原实现少得多：
 * 拟物过强会让浮条与扁平侧栏脱节，两层已足够表达「浮在页面之上」。
 */
internal data class MiniBarMaterial(
    val topColor: Color,
    val bottomColor: Color,
    val topEdgeHighlight: Color,
    val bottomEdgeShade: Color,
    val outline: Color,
    val innerTopHighlight: Color,
    val shadowNear: Color,
    val shadowFar: Color,
    val wellTopShade: Color,
    val wellBottomLight: Color,
    val wellSheen: Color,
    val iconSolid: Color,
    val accent: Color,
    val accentDeep: Color,
    /** 播放键里的图标色：日间纯白拉满对比，夜间柔白避免发光。 */
    val playIcon: Color,
    /** 播放列表按钮的图标色：与播放键同族但略浅，主次分明。 */
    val queueIcon: Color,
    val accentShadow: Color,
    val accentInnerLight: Color,
    val accentInnerShade: Color,
    val keyOutline: Color,
    val keySheen: Color,
    val ringTrack: Color,
    val ringBar: Color,
    val artSheenTop: Color,
    val artSheenBottom: Color,
    val favoriteLine: Color,
    val favoriteFill: Color,
    val favoriteGlow: Color,
    val groove: Color
)

/** 按当前主题生成浮条材质。 */
@Composable
internal fun rememberMiniBarMaterial(): MiniBarMaterial {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    return remember(isDark) {
        if (isDark) {
            MiniBarMaterial(
                // 夜间浮条：中性质朴灰，不再带蓝调。
                topColor = Color(0xFF3E3E40),
                bottomColor = Color(0xFF2B2B2D),
                topEdgeHighlight = Color(0x1FFFFFFF),
                bottomEdgeShade = Color(0x47000000),
                outline = Color(0x28FFFFFF),
                innerTopHighlight = Color(0x0DFFFFFF),
                shadowNear = Color(0x6B000000),
                shadowFar = Color(0x48000000),
                wellTopShade = Color(0x4D000000),
                wellBottomLight = Color(0x0DFFFFFF),
                wellSheen = Color(0x12FFFFFF),
                iconSolid = MiniIconSolidDark,
                accent = MiniAccentDark,
                accentDeep = Color(0xFF5F7266),
                playIcon = Color(0xFFEEF2EC),
                queueIcon = Color(0xFF9BAEA6),
                accentShadow = Color(0x70000000),
                accentInnerLight = Color(0x47FFFFFF),
                accentInnerShade = Color(0x571A241D),
                keyOutline = Color(0x42FFFFFF),
                keySheen = Color(0x47FFFFFF),
                ringTrack = Color(0x30FFFFFF),
                ringBar = MiniAccentDark,
                artSheenTop = Color(0x2EFFFFFF),
                artSheenBottom = Color(0x57000000),
                favoriteLine = Color(0xFFD9637A),
                favoriteFill = Color(0xFFEA7A8E),
                favoriteGlow = Color(0x4DEA7A8E),
                groove = Color(0x33000000)
            )
        } else {
            MiniBarMaterial(
                topColor = Color(0xFFF2F4FA),
                bottomColor = Color(0xFFE6EAF4),
                topEdgeHighlight = Color(0xCCFFFFFF),
                bottomEdgeShade = Color(0x1F0A0E1C),
                outline = Color(0x85FFFFFF),
                innerTopHighlight = Color(0x47FFFFFF),
                shadowNear = Color(0x12141A30),
                shadowFar = Color(0x0F141A30),
                wellTopShade = Color(0x1710162C),
                wellBottomLight = Color(0x9EFFFFFF),
                wellSheen = Color(0x9EFFFFFF),
                iconSolid = MiniIconSolidLight,
                accent = MiniAccentLight,
                accentDeep = Color(0xFF24439B),
                playIcon = Color(0xFFFFFFFF),
                queueIcon = Color(0xFF4A78E0),
                accentShadow = Color(0x3D283E69),
                accentInnerLight = Color(0x57FFFFFF),
                accentInnerShade = Color(0x4D10224C),
                keyOutline = Color(0x57FFFFFF),
                keySheen = Color(0x57FFFFFF),
                ringTrack = Color(0x211C1C1E),
                ringBar = MiniAccentLight,
                artSheenTop = Color(0x73FFFFFF),
                artSheenBottom = Color(0x38000000),
                favoriteLine = Color(0xFFD23B54),
                favoriteFill = Color(0xFFE34A63),
                favoriteGlow = Color(0x24E34A63),
                groove = Color(0x09141A30)
            )
        }
    }
}

/**
 * 次级按键的浅凹键井。
 *
 * 深度刻意压低：只做「按下去一点」的暗示，配合顶光高光，
 * 不足以成为独立视觉实体，与扁平侧栏保持同一体系。
 */
@Composable
internal fun MiniKeyWell(
    material: MiniBarMaterial,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(material.wellSheen, Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.value * 0.5f, size.value * 0.26f),
                    radius = size.value * 0.58f
                )
            )
            .drawWithCache {
                val shade = material.wellTopShade
                val light = material.wellBottomLight
                onDrawBehind {
                    // 顶部内阴影：模拟凹陷上沿的暗部。
                    drawCircle(
                        brush = Brush.verticalGradient(
                            0f to shade,
                            0.55f to Color.Transparent,
                            startY = 0f,
                            endY = this.size.height * 0.55f
                        ),
                        radius = this.size.minDimension / 2f
                    )
                    // 底部内反光：凹陷下沿的亮边。
                    drawCircle(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to light,
                            startY = this.size.height * 0.72f,
                            endY = this.size.height
                        ),
                        radius = this.size.minDimension / 2f
                    )
                }
            }
    )
}

/**
 * 播放键：微凸的球面实体键。
 *
 * 径向渐变模拟受顶光的球面，白色描边把键从面板中「抬」起来，
 * 三层轻投影（贴身 / 中距 / 远距）表达悬浮，强度远低于实体浮雕。
 */
@Composable
internal fun MiniPlayKey(
    material: MiniBarMaterial,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 62.dp,
    iconSize: Dp = 54.dp
) {
    Box(
        modifier = modifier
            .size(keySize)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        material.accent,
                        material.accent,
                        material.accentDeep
                    ),
                    center = androidx.compose.ui.geometry.Offset(keySize.value * 0.5f, keySize.value * 0.24f),
                    radius = keySize.value * 0.78f
                )
            )
            .drawWithCache {
                val innerLight = material.accentInnerLight
                val innerShade = material.accentInnerShade
                val outline = material.keyOutline
                onDrawBehind {
                    // 顶部内高光：球面上沿受光。
                    drawCircle(
                        brush = Brush.verticalGradient(
                            0f to innerLight,
                            0.42f to Color.Transparent,
                            startY = 0f,
                            endY = this.size.height * 0.42f
                        ),
                        radius = this.size.minDimension / 2f
                    )
                    // 底部内暗边：球面下沿背光。
                    drawCircle(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to innerShade,
                            startY = this.size.height * 0.66f,
                            endY = this.size.height
                        ),
                        radius = this.size.minDimension / 2f
                    )
                    // 白色描边太生硬：一圈实线套在球体上像贴了张纸。
                    // 改成外侧两圈极淡的柔光，按键与面板之间是"化开"的，不是切出来的一道线。
                    val edge = this.size.minDimension / 2f
                    drawCircle(
                        color = outline.copy(alpha = 0.10f),
                        radius = edge,
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    drawCircle(
                        color = outline.copy(alpha = 0.05f),
                        radius = edge + 1.4.dp.toPx(),
                        style = Stroke(width = 3.6.dp.toPx())
                    )
                }
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play_legacy
            ),
            contentDescription = stringResource(
                if (isPlaying) R.string.common_pause else R.string.common_play
            ),
            tint = material.playIcon,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 心形收藏键。
 *
 * 未收藏为红色空心描边，已收藏为红色实心并带轻微外发光，
 * 两种状态在颜色上保持同一红色家族，切换时不会跳色。
 */
@Composable
internal fun MiniFavoriteKey(
    material: MiniBarMaterial,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 72.dp,
    iconSize: Dp = 38.dp
) {
    Box(
        modifier = modifier
            .size(keySize)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isFavorite) {
            // 已收藏：键井透出一点红晕，暗示状态已激活。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(material.favoriteGlow, Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(keySize.value * 0.5f, keySize.value * 0.28f),
                            radius = keySize.value * 0.62f
                        )
                    )
            )
        }
        Icon(
            painter = painterResource(
                if (isFavorite) R.drawable.ic_notification_favorite_filled
                else R.drawable.ic_notification_favorite
            ),
            contentDescription = stringResource(
                if (isFavorite) R.string.common_unfavorite else R.string.common_favorite
            ),
            tint = if (isFavorite) material.favoriteFill else material.favoriteLine,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 玻璃唱片窗：封面 + 内圈沟槽 + 环形进度。
 *
 * 进度用封面外圈的粗弧表达，不再额外增加时间进度条；
 * 沟槽纹理提供一点「唱片」的实体暗示，但幅度控制在不抢眼。
 */
@Composable
internal fun MiniCoverDisc(
    material: MiniBarMaterial,
    progress: Float,
    coverContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    discSize: Dp = 87.dp,
    coverSize: Dp = 79.dp,
    /** 封面代表色：进度环据此分析配色，既跟随封面又与封面明显区分开。 */
    coverSeedColor: Color? = null,
    /** 是否正在播放：流光只在播放时流动。 */
    isPlaying: Boolean = false,
    /** 夜间模式：进度环的亮度策略不同（夜里要更亮，白天要更艳）。 */
    isDark: Boolean = false
) {
    // 流光相位：播放中推进，暂停时冻结。
    // 亮光绕环一圈约 6 秒——慢而连续，看得出在流动，又不晃眼。
    var shimmerPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        var acc = 0f
        while (isActive) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    // 约 30fps 更新一次：车机 CPU 紧张，重绘频率压一半更稳。
                    acc += (now - lastNanos) / 1_000_000f
                    if (acc >= 50f) {
                        // 流光绕环一圈约 8 秒：慢下来才看得出是「流」而不是闪。
                        shimmerPhase = (shimmerPhase + acc / 1000f * 0.125f) % 1f
                        acc = 0f
                    }
                }
                lastNanos = now
            }
        }
    }
    // 进度环配色：跟着封面主色变化，组合阶段算一次即可，逐帧只重画不重建。
    val ringPalette = remember(coverSeedColor, material.ringBar, isDark) {
        progressRingPalette(coverSeedColor ?: material.ringBar, isDark)
    }
    Box(
        modifier = modifier.size(discSize),
        contentAlignment = Alignment.Center
    ) {
        // 底盘：极浅的径向高光 + 柔和投影，充当玻璃窗的底。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(material.topEdgeHighlight, Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(discSize.value * 0.5f, discSize.value * 0.30f),
                        radius = discSize.value * 0.62f
                    )
                )
        )
        // 沟槽纹理：只在内圈与封面之间的一小段环带出现。
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grooveColor = material.groove
            val outerRadius = size.minDimension / 2f
            val innerRadius = outerRadius * 0.90f
            drawCircle(
                color = grooveColor,
                radius = (outerRadius + innerRadius) / 2f,
                style = Stroke(width = outerRadius - innerRadius)
            )
        }
        Box(
            modifier = Modifier.size(coverSize),
            contentAlignment = Alignment.Center
        ) {
            coverContent()
        }
        // 进度环：暗轨道 + 高对比度的「流光溢彩」已播弧 + 持续流动的亮光。
        //
        // 配色不是固定彩虹：先分析封面主色，取它的近互补色相（+165°），
        // 再把饱和度与亮度顶到最高——封面是蓝是绿是黑，进度环都跳得出来。
        // 环身三个色相只相差 ±26°，是流动的「溢彩」，不是彩虹条。
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 同理：彩虹环单独成层，进度变化时只重绘环本身。
                .graphicsLayer()
                .drawWithCache {
                    val stroke = 2.6.dp.toPx()
                    val inset = stroke / 2f + 1.dp.toPx()
                    val arcSize = androidx.compose.ui.geometry.Size(
                        size.width - inset * 2,
                        size.height - inset * 2
                    )
                    val p = progress.coerceIn(0f, 1f)
                    val playedSweep = 360f * p
                    // 已播弧：颜色由封面主色分析而来——
                    // 跳过封面主色所在的那段色相，其余整圈铺满真彩虹，
                    // 于是既是多色的，又永远不会和封面撞色，怎么换歌都跳得出来。
                    // 渐变按环上的绝对角度取色，因此色带是连续的，不会被截成几截色阶。
                    val arcSegments = 30
                    onDrawBehind {
                        // 轨道：极淡，只作为进度位置的静默参照。
                        drawArc(
                            color = material.ringTrack,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke)
                        )
                        if (p <= 0.001f) return@onDrawBehind
                        // 已播过的弧：连续彩虹带（逐段按角度取色，段与段之间没有色阶断层）。
                        val segSweep = playedSweep / arcSegments
                        for (i in 0 until arcSegments) {
                            val angle = (i + 0.5f) * segSweep
                            drawArc(
                                color = ringPalette.colorAt(angle / 360f),
                                startAngle = i * segSweep,
                                sweepAngle = segSweep + 0.9f,
                                useCenter = false,
                                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(
                                    width = stroke + 1.2f,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            )
                        }
                        // 进度端点：同粗细的一段微亮，只让末端"亮起来"，
                        // 不再额外加粗——粗一截的端点在小圆环上非常突兀。
                        val tipSweep = 8f.coerceAtMost(playedSweep)
                        drawArc(
                            color = blendColors(
                                ringPalette.colorAt(playedSweep / 360f),
                                Color(0xFFFFFFFF),
                                0.12f
                            ),
                            startAngle = (playedSweep - tipSweep).coerceAtLeast(0f),
                            sweepAngle = tipSweep,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = stroke + 1.2f,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        )
                    }
                }
        )
        // 流光层：一道绕环滑行的柔光，头部最亮最粗，越往尾部越细越淡。
        //
        // 用连续的多段弧插值出粗细与明暗的渐变（而不是几层固定的描边），
        // 这样线条是匀的、色是连的，看上去是一条柔美的流光，而不是几截拼起来的色块。
        // 全程不新建画刷，逐帧只重画，车机小堆不添负担。
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 独立图层：流光每帧变化，隔离之后只重绘这个小环，
                // 不会连带整条浮条（封面、按钮、标题）一起重画。
                .graphicsLayer()
                .drawBehind {
                    val phase = shimmerPhase
                    val stroke = 2.6.dp.toPx()
                    val inset = stroke / 2f + 1.dp.toPx()
                    val arcSize = androidx.compose.ui.geometry.Size(
                        size.width - inset * 2,
                        size.height - inset * 2
                    )
                    // 亮光顺时针绕环流动。
                    val streak = (phase * 360f) % 360f
                    // 流光的颜色直接取自进度条在对应角度上的颜色：
                    // 光环带着环的色一起走，视觉上就是同一条彩虹在流动。
                    val headColor = ringPalette.colorAt(streak / 360f)
                    val tailLength = 54f
                    // 12 段足够平滑；段数越少，每帧的绘制与分配越省。
                    val segments = 12
                    for (i in 0 until segments) {
                        val t0 = i / segments.toFloat()
                        val t1 = (i + 1) / segments.toFloat()
                        val mid = (t0 + t1) * 0.5f
                        // 从头部到尾部的衰减：越靠尾部越细、越淡。
                        val fade = 1f - mid
                        // 明暗按三次方收敛：亮点集中在头部一小段，往外迅速化开，
                        // 不会糊成一整块钝色。
                        val alpha = 0.04f + 0.78f * fade * fade * fade
                        // 头部粗细与进度条一致（不能比环身粗，否则像戴了个套），
                        // 往尾部再逐渐收细，保留流光的锥形。
                        val width = (stroke + 1.2f) * (0.5f + 0.5f * fade * fade)
                        val color = ringPalette.colorAt(
                            ((streak - tailLength * mid) / 360f + 1f) % 1f
                        )
                        drawArc(
                            color = color.copy(alpha = alpha),
                            startAngle = streak - tailLength * t1,
                            sweepAngle = tailLength * (t1 - t0) + 0.8f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = width,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        )
                    }
                    // 头部不再额外加光斑：光斑在深色封面上会糊成一块脏色，
                    // 头部只要靠流光本身的"最亮最粗"就够了。
                }
        )
    }
}

/**
 * 进度环调色板。
 *
 * 按封面主色算出整圈彩虹，但**跳过封面主色所在的那一段色相**：
 * 于是色带是真彩虹（多色、连续），又永远不会落在封面自己的颜色上，
 * 封面是蓝是绿是红是黑，进度环都跳得出来。
 *
 * 调色板只算一次（组合阶段），逐帧只按角度取色，不新建任何对象。
 */
private class RingPalette(
    private val startHue: Float,
    private val spanHue: Float,
    private val sat: Float,
    private val value: Float
) {
    /** 环上某个角度（整圈比例 0~1）对应的颜色。 */
    fun colorAt(fraction: Float): Color {
        val t = ((fraction % 1f) + 1f) % 1f
        return Color.hsv(wrapHue(startHue + t * spanHue), sat, value)
    }
}

/**
 * 根据封面主色算出进度环的彩虹调色板。
 *
 * 跳过封面主色 ±42° 的色段，其余 276° 平均铺满整圈。
 */
private fun progressRingPalette(base: Color, isDark: Boolean): RingPalette {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val coverHue = hsv[0]
    val coverSat = hsv[1].coerceIn(0f, 1f)
    val coverValue = hsv[2].coerceIn(0f, 1f)
    val gap = 42f
    val span = 360f - 2f * gap
    // 封面越灰，环越要艳；深封面配更亮的环。
    val sat = (0.80f + 0.16f * (1f - coverSat)).coerceIn(0.80f, 0.96f)
    val value = ((if (isDark) 0.99f else 0.93f) - 0.08f * coverValue).coerceIn(0.84f, 0.99f)
    return RingPalette(
        startHue = coverHue + gap,
        spanHue = span,
        sat = sat,
        value = value
    )
}

/**
 * 两个颜色之间线性插值。
 *
 * 端点微亮、渐变过渡都靠它，避免出现色阶断层。
 */
private fun blendColors(from: Color, to: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * t,
        green = from.green + (to.green - from.green) * t,
        blue = from.blue + (to.blue - from.blue) * t,
        alpha = from.alpha + (to.alpha - from.alpha) * t
    )
}

/** 色相归一化到 0~360。 */
private fun wrapHue(hue: Float): Float = ((hue % 360f) + 360f) % 360f

/** 歌名 / 歌手与封面之间的浅刻隔断线。 */
@Composable
internal fun MiniMetaDivider(
    material: MiniBarMaterial,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    Box(
        modifier = modifier
            .width(1.dp)
            .height(height)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.3f to material.wellTopShade,
                    0.7f to material.wellTopShade,
                    1f to Color.Transparent
                )
            )
    )
}

