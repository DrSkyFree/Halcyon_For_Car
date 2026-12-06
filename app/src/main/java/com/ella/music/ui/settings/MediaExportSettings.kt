package com.ella.music.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.SettingsManager
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.DropdownItem
import com.ella.music.ui.components.EllaSpinnerPreference

@Composable
internal fun SettingsMediaExportSection() {
    val context = LocalContext.current
    val settings = remember(context) { SettingsManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    val artistLocation by settings.artistImageSaveLocation.collectAsStateSeeded(initial = "default")
    val artistPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            if (runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }.isSuccess) scope.launch { settings.setArtistImageSaveLocation(uri.toString()) }
            else android.widget.Toast.makeText(context, R.string.cover_preview_save_failed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    SmallTitle(stringResource(R.string.settings_media_export))
    SettingsCardGroup {
        Column {
                // search-anchor:start
                SettingsSearchAnchor(R.string.settings_artist_image_save_location) {
                EllaSpinnerPreference(title = stringResource(R.string.settings_artist_image_save_location),
                    summary = stringResource(R.string.settings_artist_image_save_location_summary),
                    items = listOf(DropdownItem(stringResource(R.string.settings_artist_cover_folder)),
                        DropdownItem(stringResource(R.string.settings_media_export_default)),
                        DropdownItem(stringResource(R.string.settings_artist_cover_custom_storage))),
                    selectedIndex = when (artistLocation) { "cover" -> 0; "default" -> 1; else -> 2 },
                    onSelectedIndexChange = { index -> when (index) {
                        0 -> scope.launch { settings.setArtistImageSaveLocation("cover") }
                        1 -> scope.launch { settings.setArtistImageSaveLocation("default") }
                        else -> artistPicker.launch(null)
                    } })
                } // search-anchor:end
        }
    }
}
