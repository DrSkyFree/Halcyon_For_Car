package com.ella.music.ui.about

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.BuildConfig
import com.ella.music.R
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size

/**
 * 关于页：只保留 APP 名称、版本号与本机硬件信息。
 *
 * 车机版刻意去掉了联网检查更新、开源许可清单、致谢列表与 GPU 着色器磨砂效果：
 * 这些内容在车机上既无用，又是闪退风险点（部分车机 GPU 不支持 RuntimeShader，
 * 联网检查在无网络或响应异常时也会抛出）。
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onNavigateToUpdate: () -> Unit = {},
) {
    @Suppress("UNUSED_PARAMETER") val unusedNavigate = onNavigateToUpdate
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val configuration = LocalConfiguration.current
    val hardware = remember(context) { collectHardwareFacts(context, configuration) }

    Scaffold(
        containerColor = colorScheme.surface,
        topBar = {
            EllaSmallTopAppBar(
                title = stringResource(R.string.about),
                scrollBehavior = scrollBehavior,
                color = colorScheme.surface,
                defaultWindowInsetsPadding = true,
                centeredTitle = true,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = GlassChevronBackwardIcon,
                            contentDescription = stringResource(R.string.common_back),
                            tint = colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding,
            overscrollEffect = null,
        ) {
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.size(96.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.about_app_name),
                        color = colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        color = colorScheme.onSurfaceVariantSummary,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item(key = "hardware") {
                SmallTitle(text = stringResource(R.string.about_device_info))
                InfoCard {
                    hardware.forEach { (label, value) ->
                        InfoRow(label = label, value = value)
                    }
                }
            }
            item(key = "bottomSpacer") { Spacer(Modifier.height(32.dp)) }
        }
    }
}

/** 屏幕 / 内存 / 系统 / 硬件标识，全部取自本机，不做任何联网。 */
private fun collectHardwareFacts(
    context: android.content.Context,
    configuration: android.content.res.Configuration,
): List<Pair<String, String>> {
    val metrics = context.resources.displayMetrics
    val density = metrics.density.takeIf { it > 0f } ?: 1f
    val widthDp = (metrics.widthPixels / density).toInt()
    val heightDp = (metrics.heightPixels / density).toInt()
    val smallerDp = minOf(widthDp, heightDp)
    val sizeClass = when {
        smallerDp >= 960 -> "超大屏"
        smallerDp >= 600 -> "大屏"
        else -> "常规"
    }
    val activity = android.app.ActivityManager.MemoryInfo().also { info ->
        (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)
            ?.getMemoryInfo(info)
    }
    val totalRamMb = activity.totalMem / (1024L * 1024L)
    val orientation = if (configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
        "横屏" else "竖屏"
    return listOf(
        context.getString(R.string.about_device_model) to
            "${Build.MANUFACTURER.orEmpty().trim()} ${Build.MODEL.orEmpty().trim()}".trim(),
        context.getString(R.string.about_device_android) to
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        context.getString(R.string.about_device_screen) to
            "${metrics.widthPixels} × ${metrics.heightPixels} · ${density}x · ${sizeClass} · $orientation",
        context.getString(R.string.about_device_ram) to "$totalRamMb MB",
        context.getString(R.string.about_device_cpu) to
            "${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()} · ${Build.SUPPORTED_ABIS.size} ABI",
    )
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        colors = CardDefaults.defaultColors(
            color = colorScheme.surfaceContainer,
            contentColor = colorScheme.onSurface,
        ),
    ) {
        Column { content() }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = colorScheme.onSurface,
            fontSize = 17.sp,
        )
        Spacer(Modifier.fillMaxWidth(0.04f))
        Text(
            text = value,
            color = colorScheme.onSurfaceVariantSummary,
            fontSize = 15.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
