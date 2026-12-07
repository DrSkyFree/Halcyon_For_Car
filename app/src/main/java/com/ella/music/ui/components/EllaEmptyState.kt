package com.ella.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.ui.theme.ellaTokens
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Album
import top.yukonga.miuix.kmp.icon.extended.ContactsCircle
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Playlist

/**
 * The glyphs the shared empty states use, so every page shows the same picture for the same
 * kind of content.
 *
 * They live here instead of being imported per page because the miuix icon extensions share
 * their names with the data-model classes (`Album`, ...) of some library pages.
 */
object EllaEmptyStateIcons {
    val album = MiuixIcons.Regular.Album
    val artist = MiuixIcons.Regular.ContactsCircle
    val folder = MiuixIcons.Regular.Folder
    val music = MiuixIcons.Regular.Music
    val playlist = MiuixIcons.Regular.Playlist
}

/** Visual variants of [EllaEmptyState]. */
enum class EllaEmptyStateStyle {
    /** Icon on a rounded tile, title and optional subtitle — for a full-page empty state. */
    Full,

    /** A single secondary line — for an empty inline section such as a home dashboard row. */
    Inline
}

/**
 * The one empty-state component of the app.
 *
 * Colours come from the global token layer (see `com.ella.music.ui.theme.EllaTokens`), never
 * from literals, so an empty state looks the same on every page and in both themes.
 * The icon tile reuses the card corner radius (16 dp) and the 8 / 12 / 16 dp spacing rhythm
 * already used across the library pages.
 *
 * @param title the primary line of the empty state.
 * @param subtitle an optional second line below the title.
 * @param icon an optional leading glyph; ignored in [EllaEmptyStateStyle.Inline].
 * @param action an optional custom action slot (retry, go to settings, ...).
 * @param actionText label of the built-in action button; ignored when [action] is given.
 * @param onActionClick callback of the built-in action button.
 */
@Composable
fun EllaEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    style: EllaEmptyStateStyle = EllaEmptyStateStyle.Full,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    val tokens = ellaTokens()

    if (style == EllaEmptyStateStyle.Inline) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = tokens.textSecondary,
                fontSize = 14.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = tokens.textTertiary,
                    fontSize = 12.sp
                )
            }
        }
        return
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tokens.textTertiary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = title,
            color = tokens.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = tokens.textSecondary,
                fontSize = 13.sp
            )
        }
        when {
            action != null -> action()
            actionText != null && onActionClick != null -> TextButton(
                text = actionText,
                onClick = onActionClick,
                colors = ButtonDefaults.textButtonColorsPrimary()
            )
        }
    }
}
