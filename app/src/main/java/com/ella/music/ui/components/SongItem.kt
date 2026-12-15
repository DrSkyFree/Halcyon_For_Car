package com.ella.music.ui.components

import com.ella.music.data.model.playlistIdentityKey

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.DOLBY_MARK
import com.ella.music.data.SettingsManager
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.data.model.SongTagInfo
import com.ella.music.ui.display.DeviceProfileTable
import com.ella.music.ui.display.LocalDisplaySettings
import com.ella.music.ui.display.touchTargetSize
import com.ella.music.ui.display.touchTargetTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Lazily loaded per-row extras (audio quality + rating) resolved in a single IO pass. */
internal data class RowExtras(
    val audioInfo: AudioInfo? = null,
    val rating: Int = 0
)

@Composable
fun SongItem(
    song: Song,
    isPlaying: Boolean = false,
    isCurrent: Boolean = false,
    albumArtUri: Uri? = null,
    loadCoverArt: ((Song) -> Bitmap?)? = null,
    loadAudioInfo: ((Song) -> AudioInfo)? = null,
    loadSongTagInfo: ((Song) -> SongTagInfo)? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onPlayNext: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    titleOverride: String? = null,
    leadingLabel: String? = null,
    leadingLabelBeforeCover: Boolean = false,
    showAlbumInSubtitle: Boolean = true,
    isFavorite: Boolean = false,
    loadSongRating: ((Song) -> Int)? = null,
    ratingRevision: Int = 0,
    ratingDisplayMode: Int? = null,
    titleMarqueeEnabledOverride: Boolean? = null,
    showPlayNextInLists: Boolean = false,
    compactMultiRow: Boolean = false,
    detailed: Boolean = false,
    loadOriginalCoverArt: ((Song) -> Any?)? = null,
    dragSelectedSongs: List<Song> = emptyList(),
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    showTrailingContentInSelectionMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val unknown = stringResource(R.string.common_unknown)
    val unknownArtist = stringResource(R.string.player_unknown_artist)
    val context = androidx.compose.ui.platform.LocalContext.current
    val televisionDevice = remember(context) {
        com.ella.music.util.isTelevisionDevice(context)
    }
    val sourceView = LocalView.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    // Large library screens can contain dozens of visible rows. Let their parent collect these
    // stable display preferences once and pass them down; other callers keep the self-contained
    // fallback collection for backwards-compatible behavior.
    val effectiveRatingDisplayMode = ratingDisplayMode ?: settingsManager.songRatingDisplayMode
        .collectAsState(initial = SettingsManager.SONG_RATING_DISPLAY_STAR_NUMBER)
        .value
    val titleMarqueeEnabled = titleMarqueeEnabledOverride ?: settingsManager.librarySongTitleMarquee
        .collectAsState(initial = true)
        .value
    val compactTitleMarquee = compactMultiRow && titleMarqueeEnabled
    val coverState = rememberSongArtworkState(
        song = song,
        albumArtUri = albumArtUri,
        loadCoverArt = loadCoverArt,
        usage = if (detailed) ArtworkUsage.LibraryDetail else ArtworkUsage.ListThumbnail,
        showDefaultWhenMissing = false,
        loadOriginalCoverArt = if (detailed) loadOriginalCoverArt else null
    )
    // One loader instead of two: every visible row used to start two coroutines, so a scrolling
    // library kept dozens of short-lived IO jobs alive at the same time.
    val rowExtras by produceState<RowExtras>(initialValue = RowExtras(), song.id, song.dateModified, ratingRevision, loadAudioInfo, loadSongRating) {
        value = withContext(Dispatchers.IO) {
            RowDataLimiter.run {
                RowExtras(
                    audioInfo = loadAudioInfo?.invoke(song),
                    rating = loadSongRating?.invoke(song) ?: 0
                )
            }
        }
    }
    val audioInfo = rowExtras.audioInfo
    val qualityTag = audioInfo?.let { audioQualitySummary(it).listTag }
    val rating = rowExtras.rating
    val coverModel = coverState.model
    // playlistIdentityKey() allocates a fresh string on every call (path trim + lowercase).
    // A visible list holds dozens of rows and each row used it five times, so scrolling
    // allocated hundreds of identical strings per frame. Resolve it once per song instead.
    val identityKey = remember(
        song.id,
        song.path,
        song.title,
        song.artist,
        song.album,
        song.duration,
        song.onlineSource,
        song.onlineId
    ) { song.playlistIdentityKey() }
    var focused by remember { mutableStateOf(false) }
    val itemShape = remember { RoundedCornerShape(14.dp) }
    // 车机形态：封面、行高与字号整体放大（曲库行高基线 84dp），
    // 驾驶中一眼能看清曲目名，不必凑近屏幕。
    // 行高以形态基线为准：DeviceProfileTable.listRowHeight（车机 84dp）。
    val carListRowHeight = DeviceProfileTable
        .of(LocalDisplaySettings.current.deviceProfile)
        .listRowHeight
        .dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (televisionDevice) {
                    Modifier
                        .clip(itemShape)
                        .onFocusChanged { focused = it.hasFocus }
                        .border(
                            width = if (focused) 3.dp else 0.dp,
                            color = if (focused) MiuixTheme.colorScheme.primary else Color.Transparent,
                            shape = itemShape
                        )
                } else {
                    Modifier
                }
            )
            .background(
                when {
                    televisionDevice && focused -> MiuixTheme.colorScheme.primary.copy(alpha = 0.20f)
                    selected -> MiuixTheme.colorScheme.primary.copy(alpha = 0.10f)
                    else -> Color.Transparent
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    val dragStarted = if (selectionMode && selected && dragSelectedSongs.isNotEmpty()) {
                        startDraggingLocalSongs(sourceView, context, dragSelectedSongs)
                    } else {
                        false
                    }
                    if (!dragStarted) onLongClick()
                }
            )
            .then(
                Modifier.heightIn(min = carListRowHeight)
            )
            .padding(
                horizontal = if (compactMultiRow) 10.dp else 20.dp,
                vertical = if (compactMultiRow) 8.dp else 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            SelectionCheck(
                selected = selected,
                checkColor = Color.White
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        if (leadingLabelBeforeCover && !leadingLabel.isNullOrBlank()) {
            Text(
                text = leadingLabel,
                fontSize = 14.sp,
                color = if (isCurrent) MiuixTheme.colorScheme.primary
                else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.width(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        // 车机形态：封面与行高一起放大（曲库行高基线 84dp），
        // 驾驶中一眼能看清曲目名，不必凑近屏幕。
        val coverSize = when {
            detailed -> 120.dp
            compactMultiRow -> 96.dp
            else -> 56.dp
        }
        Box(
            modifier = Modifier
                .size(coverSize)
                .libraryMorphPart(identityKey, "cover")
                .clip(RoundedCornerShape(8.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            if (coverModel != null) {
                SafeCoverImage(
                    model = coverModel,
                    artworkIdentity = identityKey,
                    contentDescription = null,
                    modifier = Modifier.size(coverSize),
                    contentScale = ContentScale.Crop,
                    // Detailed rows use the same original source/request as the full-size cover.
                    // Small rows retain their bounded thumbnail decode.
                    sizePx = if (detailed) 2048 else if (compactMultiRow) 320 else 256,
                    loadOriginal = detailed,
                    showDefaultPlaceholder = false
                )
            } else {
                DefaultAlbumCover(modifier = Modifier.size(coverSize))
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (!leadingLabelBeforeCover && !leadingLabel.isNullOrBlank()) {
            Text(
                text = leadingLabel,
                fontSize = 14.sp,
                color = if (isCurrent) MiuixTheme.colorScheme.primary
                else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.width(28.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().libraryMorphPart(identityKey, "title"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExplicitSongTitle(
                    title = titleOverride?.takeIf { it.isNotBlank() } ?: song.title,
                    fontSize = 19.sp,
                    fontWeight = if (isCurrent) androidx.compose.ui.text.font.FontWeight.Bold else null,
                    color = if (isCurrent) MiuixTheme.colorScheme.primary
                    else MiuixTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = if (compactTitleMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                    titleModifier = if (compactTitleMarquee) {
                        // A bounded number of loops instead of Int.MAX_VALUE: an endless marquee
                        // keeps a per-row animation alive forever, so every visible row repaints
                        // itself on every frame even while the list is idle.
                        Modifier.basicMarquee(
                            iterations = 20,
                            animationMode = MarqueeAnimationMode.Immediately
                        )
                    } else {
                        Modifier
                    },
                    titleFillMaxWidth = compactTitleMarquee
                )
                if (isFavorite) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_notification_favorite_filled),
                        contentDescription = stringResource(R.string.common_favorite),
                        tint = Color(0xFFFF4D6D),
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (rating > 0) {
                    Spacer(modifier = Modifier.width(5.dp))
                    SongRatingIndicator(
                        rating = rating,
                        displayMode = effectiveRatingDisplayMode
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth().libraryMorphPart(identityKey, "subtitle"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (qualityTag != null) {
                    AudioQualityListBadge(qualityTag)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (showAlbumInSubtitle) {
                        listOf(song.artist, song.album)
                            .map { it.ifBlank { unknown } }
                            .joinToString(" · ")
                    } else {
                        song.artist.ifBlank { unknownArtist }
                    },
                    fontSize = 15.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = if (compactTitleMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                    softWrap = false,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (compactTitleMarquee) {
                                // Bounded loops: an endless marquee keeps a per-row animation
                                // running forever, so every visible row repaints every frame.
                                Modifier.basicMarquee(
                                    iterations = 20,
                                    animationMode = MarqueeAnimationMode.Immediately
                                )
                            } else {
                                Modifier
                            }
                        )
                )
            }
            if (detailed) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = song.album.ifBlank { unknown },
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                audioInfo?.let { info ->
                    Text(
                        text = audioQualitySummary(info).detailLabel,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
            if (compactMultiRow) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.durationText,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (!selectionMode && showPlayNextInLists && onPlayNext != null) {
                        PlayNextQuickButton(onClick = onPlayNext)
                    }
                    if (!selectionMode && onMore != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(touchTargetSize(28.dp, 44.dp))
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(onClick = onMore),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Regular.More,
                                contentDescription = stringResource(R.string.player_quick_more),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(touchTargetSize(18.dp, 22.dp))
                            )
                        }
                    }
                }
            }
        }

        if (!compactMultiRow) Spacer(modifier = Modifier.width(8.dp))

        if (!compactMultiRow) Text(
            text = song.durationText,
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
        if (!compactMultiRow && !selectionMode && showPlayNextInLists && onPlayNext != null) {
            Spacer(modifier = Modifier.width(8.dp))
            PlayNextQuickButton(onClick = onPlayNext)
        }
        if (!selectionMode && onRemove != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(touchTargetSize(28.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×",
                    fontSize = touchTargetTextSize(16, 22).sp,
                    color = MiuixTheme.colorScheme.error
                )
            }
        }
        if (!compactMultiRow && !selectionMode && onMore != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(touchTargetSize(32.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onMore),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = MiuixIcons.Regular.More,
                    contentDescription = stringResource(R.string.player_quick_more),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(touchTargetSize(20.dp, 24.dp))
                )
            }
        }
        if ((showTrailingContentInSelectionMode || !selectionMode) && trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
    }
}

internal fun openSongExternalUrl(context: android.content.Context, url: String) {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

@Composable
fun PlayNextQuickButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playNextDescription = stringResource(R.string.song_more_play_next)
    Text(
        text = "+",
        fontSize = 24.sp,
        color = MiuixTheme.colorScheme.primary,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics {
                contentDescription = playNextDescription
                role = Role.Button
            }
            .clickable(onClick = onClick)
            // 命中区域撑到 48dp 以上，驾驶中不必精确点按这个小加号。
            .padding(
                horizontal = 20.dp,
                vertical = 12.dp
            )
    )
}

@Composable
internal fun AudioQualityListBadge(tag: String) {
    val color = audioQualityTagColor(tag)
    val isDolby = tag == DOLBY_MARK
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(
                horizontal = if (isDolby) 3.dp else 4.dp,
                vertical = if (isDolby) 2.dp else 1.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isDolby) {
            Icon(
                painter = painterResource(R.drawable.ic_dolby),
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .height(8.dp)
                    .aspectRatio(85f / 52f)
            )
        } else {
            Text(
                text = tag,
                fontSize = 9.sp,
                color = color
            )
        }
    }
}

internal fun audioQualityTagColor(tag: String): Color {
    return when (tag) {
        "AC3", "EC3", "EAC3", "SUR", DOLBY_MARK -> Color(0xFF6EE7FF)
        "MQ" -> Color(0xFFFF8F3D)
        "HR" -> Color(0xFFFFC23A)
        "SQ" -> Color(0xFF9B59FF)
        "HQ" -> Color(0xFF3D83FF)
        "LQ" -> Color(0xFF34C56E)
        else -> Color(0xFF9E9E9E)
    }
}
