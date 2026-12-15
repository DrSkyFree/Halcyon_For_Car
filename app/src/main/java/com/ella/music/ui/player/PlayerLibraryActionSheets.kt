package com.ella.music.ui.player

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.exception.WritePermissionRequiredException
import com.ella.music.data.model.Song
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun PlayerLibraryActionSheets(
    context: Context,
    scope: CoroutineScope,
    mainViewModel: MainViewModel,
    ratingSheetSong: Song?,
    onRatingSheetSongChange: (Song?) -> Unit,
    deleteConfirmSong: Song?,
    onDeleteConfirmSongChange: (Song?) -> Unit,
    onWritePermissionRequired: (WritePermissionRequiredException, suspend () -> Unit) -> Unit
) {

    ConfirmDangerDialog(
        show = deleteConfirmSong != null,
        title = stringResource(R.string.song_more_delete_song_title),
        message = deleteConfirmSong?.let {
            context.getString(
                R.string.song_more_delete_song_message,
                it.title.ifBlank { it.fileName.ifBlank { context.getString(R.string.common_this_song) } }
            )
        }.orEmpty(),
        confirmText = stringResource(R.string.song_more_delete_permanently),
        onDismiss = { onDeleteConfirmSongChange(null) },
        onConfirm = {
            val currentSong = deleteConfirmSong ?: return@ConfirmDangerDialog
            onDeleteConfirmSongChange(null)
            scope.launch {
                val result = mainViewModel.deleteSongsResult(listOf(currentSong))
                if (result.isSuccess) {
                    Toast.makeText(context, context.getString(R.string.library_deleted_songs, 1), Toast.LENGTH_SHORT).show()
                } else {
                    val error = result.exceptionOrNull()
                    if (error is WritePermissionRequiredException) {
                        onWritePermissionRequired(error) {
                            mainViewModel.removeSongsFromLibrary(listOf(currentSong))
                            Toast.makeText(context, context.getString(R.string.library_deleted_songs, 1), Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(
                            context,
                            error?.localizedMessage ?: context.getString(R.string.song_more_metadata_save_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    )
}
