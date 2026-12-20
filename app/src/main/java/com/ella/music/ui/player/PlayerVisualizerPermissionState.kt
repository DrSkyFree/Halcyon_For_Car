package com.ella.music.ui.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ella.music.R
import com.ella.music.data.SettingsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal data class PlayerVisualizerPermissionState(
    val effectiveEnabled: Boolean,
    val setEnabled: (Boolean) -> Unit
)

@Composable
internal fun rememberPlayerVisualizerPermissionState(
    context: Context,
    scope: CoroutineScope,
    settingsManager: SettingsManager,
    audioVisualizerEnabled: Boolean,
    isPlaying: Boolean
): PlayerVisualizerPermissionState {
    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    var hasVisualizerPermission by remember {
        mutableStateOf(hasRecordAudioPermission())
    }
    // Permission can be granted or revoked outside this screen: refresh it on resume and
    // whenever the visualizer/playback state changes so enabling from settings takes effect.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasVisualizerPermission = hasRecordAudioPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(audioVisualizerEnabled, isPlaying) {
        hasVisualizerPermission = hasRecordAudioPermission()
    }
    val visualizerPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasVisualizerPermission = granted
        scope.launch {
            settingsManager.setAudioVisualizerEnabled(granted)
        }
        if (!granted) {
            Toast.makeText(
                context,
                context.getString(R.string.player_need_record_audio_permission),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    return PlayerVisualizerPermissionState(
        effectiveEnabled = audioVisualizerEnabled &&
            hasVisualizerPermission &&
            isPlaying,
        setEnabled = { enabled ->
            if (enabled && !hasVisualizerPermission) {
                visualizerPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                scope.launch {
                    settingsManager.setAudioVisualizerEnabled(enabled)
                }
            }
        }
    )
}
