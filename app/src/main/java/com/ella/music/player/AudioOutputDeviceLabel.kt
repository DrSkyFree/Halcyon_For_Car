package com.ella.music.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * 当前实际输出设备的名字（用于诊断包）。
 *
 * 与 UI 的 [currentOutputDisplayName] 同一套判定，只是返回原始设备名，
 * 不做本地化，方便在日志里直接看出是哪个设备。
 */
internal fun Context.currentAudioDeviceLabel(): String {
    val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val devices = runCatching {
        audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
    }.getOrDefault(emptyArray())
    val bluetooth = devices.firstOrNull(::isBluetoothOutputDevice)
    val headphones = devices.firstOrNull { device ->
        device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
    }
    val usb = devices.firstOrNull { device ->
        device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            device.type == AudioDeviceInfo.TYPE_USB_HEADSET
    }
    val speaker = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
    val device = bluetooth ?: headphones ?: usb ?: speaker ?: return ""
    val name = device.productName?.toString()?.trim().orEmpty()
    val type = when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "蓝牙"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "有线耳机"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "内置扬声器"
        else -> "其他"
    }
    return (if (name.isBlank()) type else "$name($type)").ifBlank { type }
}

/** 蓝牙类输出设备的判定（与播放页 UI 保持一致）。 */
private fun isBluetoothOutputDevice(device: AudioDeviceInfo): Boolean =
    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
