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
internal val MiniIconSolidDark = Color(0xFFCFD6E4)

/**
 * 日间的品牌蓝：比夜间版更深更饱和。
 *
 * 白天环境光强，浅色面板上的按钮必须够"抓眼"才认得出；
 * 但饱和度仍留有余地，避免在阳光下显脏。
 */
internal val MiniAccentLight = Color(0xFF3C6AD8)

/**
 * 夜间的品牌蓝：提亮到能看清，但压住饱和与亮度，不做荧光蓝。
 *
 * 夜里蓝色越亮越刺眼，这一档只保证"看得见"。
 */
internal val MiniAccentDark = Color(0xFF7FA4EC)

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
                topColor = Color(0xFF3A4252),
                bottomColor = Color(0xFF2D3441),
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
                accentDeep = Color(0xFF45639E),
                playIcon = Color(0xFFE9EEFB),
                queueIcon = Color(0xFF8AAEF0),
                accentShadow = Color(0x70000000),
                accentInnerLight = Color(0x47FFFFFF),
                accentInnerShade = Color(0x57102048),
                keyOutline = Color(0x42FFFFFF),
                keySheen = Color(0x47FFFFFF),
                ringTrack = Color(0x26FFFFFF),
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
                    // 白色描边：键与面板之间的分界。
                    drawCircle(
                        color = outline,
                        radius = this.size.minDimension / 2f - 0.75.dp.toPx(),
                        style = Stroke(width = 1.5.dp.toPx())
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
    /** 封面代表色：流光进度环据此调整色相，既跟随封面又与封面本身区分开。 */
    coverSeedColor: Color? = null,
    /** 是否正在播放：进度头部的彩虹微光只在播放时闪动。 */
    isPlaying: Boolean = false
) {
    // 微光相位：播放中推进，暂停时冻结。
    // 一个来回约 2.4 秒——彩虹要"慢慢流动"，跳太快反而像信号灯。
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
                    if (acc >= 32f) {
                        shimmerPhase = (shimmerPhase + acc / 1000f * 0.42f) % 1f
                        acc = 0f
                    }
                }
                lastNanos = now
            }
        }
    }
    // 流光色带：跟着封面主色变化，组合阶段算一次即可，逐帧只重画不重建。
    val flowColors = remember(coverSeedColor, material.ringBar) {
        flowSpectrum(coverSeedColor ?: material.ringBar)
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
        // 进度环：细轨道 + 柔和彩虹流光。流光头在已播过的弧尾追赶，
        // 颜色由封面主色做色相偏移得到——跟随封面变化，但与封面本身明显区分。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val stroke = 2.6.dp.toPx()
                    val inset = stroke / 2f + 1.dp.toPx()
                    val arcSize = androidx.compose.ui.geometry.Size(
                        size.width - inset * 2,
                        size.height - inset * 2
                    )
                    val p = progress.coerceIn(0f, 1f)
                    val playedSweep = 360f * p
                    // 色带停靠点：整条彩虹的中段最实、两端渐隐，过渡因此更柔。
                    val ringStops = flowColors.mapIndexed { i, c ->
                        val t = i / (flowColors.size - 1f)
                        val env = 0.28f + 0.72f * sin(t * PI.toFloat())
                        t to c.copy(alpha = env)
                    }
                    // 彩虹色带：围绕封面主色做 ±50° 色相偏移，形成柔和的彩色渐变。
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
                        // 已播过的弧：柔和彩虹渐变，端点带一点透明，避免生硬截断。
                        drawArc(
                            brush = Brush.sweepGradient(
                                *ringStops.toTypedArray(),
                                center = center,
                            ),
                            startAngle = 0f,
                            sweepAngle = playedSweep,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        )
                        // 追赶光头：一小段更亮更实的弧紧跟进度端点，营造「流光在追」的感觉。
                        val headSweep = (playedSweep - 14f).coerceAtLeast(6f)
                        drawArc(
                            brush = Brush.sweepGradient(
                                0f to Color.Transparent,
                                1f to flowColors.last().copy(alpha = 0.95f),
                                center = center,
                            ),
                            startAngle = playedSweep - headSweep,
                            sweepAngle = headSweep,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = stroke + 1.1.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                        )
                    }
                }
        )
        // 进度头部的彩虹微光：缓慢呼吸的彩虹辉光 + 三段闪动的彩虹色带。
        // 头部随播放进度慢慢推进，走满一圈正好构成一个完整的彩虹环。
        // 单独一层绘制：微光逐帧变化，若塞进进度环的 drawWithCache，
        // 彩虹渐变画刷会每帧重建，白白吃掉车机 CPU。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val phase = shimmerPhase
                    val p = progress.coerceIn(0f, 1f)
                    if (p <= 0.001f) return@drawBehind
                    val stroke = 2.6.dp.toPx()
                    val inset = stroke / 2f + 1.dp.toPx()
                    val arcSize = androidx.compose.ui.geometry.Size(
                        size.width - inset * 2,
                        size.height - inset * 2
                    )
                    val playedSweep = 360f * p
                    val headRad = playedSweep * PI.toFloat() / 180f
                    val headRadius = arcSize.width / 2f
                    val hx = center.x + cos(headRad) * headRadius
                    val hy = center.y + sin(headRad) * headRadius
                    // 呼吸：整圈约 2.4 秒一个来回，越到后面越明显但绝不刺眼。
                    val pulse = 0.62f + 0.38f * sin(phase * 2f * PI.toFloat())
                    // 头部辉光：三层同心圆，透明度逐层更实，近似柔和的彩虹晕开。
                    val glowColor = flowColors.last()
                    drawCircle(
                        color = glowColor.copy(alpha = 0.06f * pulse),
                        radius = stroke * 4.4f,
                        center = Offset(hx, hy)
                    )
                    drawCircle(
                        color = glowColor.copy(alpha = 0.08f * pulse),
                        radius = stroke * 3.0f,
                        center = Offset(hx, hy)
                    )
                    drawCircle(
                        color = glowColor.copy(alpha = 0.11f * pulse),
                        radius = stroke * 1.9f,
                        center = Offset(hx, hy)
                    )
                    // 闪动的彩虹色带：五段色带依次明灭，色相随相位缓慢轮换，
                    // 头部因此像一小段流动的光谱，而不是固定的一根亮线。
                    val headSweep = 40f
                    val seg = headSweep / 5f
                    val start = playedSweep - headSweep
                    val hueShift = (phase * 9f).toInt()
                    for (i in 0 until 5) {
                        val c = flowColors[(flowColors.size - 5 + i + hueShift) % flowColors.size]
                        val wave = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat() + i * 0.85f)
                        drawArc(
                            color = c.copy(alpha = 0.20f + 0.50f * wave),
                            startAngle = start + i * seg,
                            sweepAngle = seg * 1.45f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = stroke + 1.8f * pulse,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                        )
                    }
                }
        )
    }
}

/**
 * 以封面主色为基准生成一圈柔和的彩虹色带。
 *
 * 色相在基准色附近做偏移（而不是换成完全无关的彩虹），
 * 因此进度环既跟随封面动态变化，又能与封面本身明显区分开；
 * 夜间模式再整体提亮，保证在深色封面上依然可读。
 */
private fun flowSpectrum(base: Color): List<Color> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val coverHue = hsv[0]
    val coverSat = hsv[1].coerceIn(0f, 1f)
    val coverValue = hsv[2].coerceIn(0f, 1f)
    // 彩虹中心色相取「封面主色 + 165°」（近互补）：
    // 蓝封面配橙紫、绿封面配品红、暖色封面配青蓝——
    // 进度环永远不会和封面糊成一片，再怎么换歌都一眼看得见。
    val ringHue = (coverHue + 165f) % 360f
    // 九段色相：跨度更细、层次更多，彩虹因此过渡得更柔更顺。
    val steps = 9
    return List(steps) { i ->
        val t = i / (steps - 1f)
        val off = -52f + t * 112f
        val h = ((ringHue + off) % 360f + 360f) % 360f
        // 饱和度：封面越灰，环越艳，保证进度环始终是画面里最跳的那个元素。
        val s = (0.70f + 0.16f * (1f - coverSat)).coerceIn(0.62f, 0.86f)
        // 亮度：深封面配更亮的环，浅封面配稍沉的饱和色，两种底色都压得住。
        val d = (t - 0.5f) * 2f
        val v = ((0.95f - 0.12f * coverValue) * (1f - 0.14f * d * d)).coerceIn(0.68f, 0.97f)
        Color.hsv(h, s, v)
    }
}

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

