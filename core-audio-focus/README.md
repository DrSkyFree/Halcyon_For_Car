# core-audio-focus — 音乐模式音频焦点（上游 v1.4.62 子集）

移植自 Car-Music 的 `core-audio-focus`（上游 HEAD `b1d38ac`，行为矩阵 v1.4.62），
只保留**音乐模式**（`AudioAttributes.CONTENT_TYPE_MUSIC`）真正用到的代码。

## 与上游的裁剪差异

| 上游 | 本模块 | 原因 |
| --- | --- | --- |
| `AudioFocusMode`（MUSIC / LISTEN） | 删除 | 本仓库只有音乐播放一种场景 |
| `resolveAudioAction(mode, event)` | `resolveAudioAction(event)` | 不再需要模式参数 |
| 14 种事件 | 10 种 | 删掉 MusicActive / MusicInactive / MicActive / MicIdle（音乐模式一律 NONE 且无消费方） |
| 7 种动作 | 6 种 | 删掉 RESUME_LATER_5S（听书专属） |
| MediaSession 音乐流轮询 | 删除 | 音乐模式不消费 MusicActive / MusicInactive |
| 麦克风占用探测 | 删除 | 音乐模式不消费 MicActive / MicIdle |
| 听书模式差异化映射 | 删除 | 本仓库无听书场景 |

## 保留的能力

- Android AudioFocus 回调 → 事件流（Lost / Interrupted / Ducked / Gained）
- PhoneStateListener 来电通道（CallStarted / CallEnded）
- `AudioManager.activePlaybackConfigurations` usage 级探测：
  助手 TTS（usage=ASSISTANT / ASSISTANCE_SONIFICATION）与导航播报
  （usage=ASSISTANCE_NAVIGATION_GUIDANCE）
- 防抖参数沿用上游：助手静默 10s、导航静默 3s、轮询 500ms

## 上游修正（本模块一并带上）

- `Interrupted` 在音乐模式下映射为 `DUCK`（v1.4.62 变更），不再直接暂停。
- 来电状态只在"空闲 ↔ 通话"之间切换时才发事件：
  上游在 `RINGING → OFFHOOK` 时会误发一次 `CallEnded`，本模块修正为只在回到空闲时发。

## 权限

- `READ_PHONE_STATE`：**不声明**。车机通常没有电话硬件，
  `TelephonyManager.listen` 会抛异常并被静默跳过，来电通道自动失效。
- `ACTIVE_PLAYBACK_CONFIGURATIONS`：隐式权限，无需声明。

## 用法

```kotlin
val manager = MusicAudioFocusManager(context, scope)
scope.launch {
    manager.events.collect { event ->
        when (resolveAudioAction(event)) {
            AudioAction.DUCK -> player.volume = 0.3f
            AudioAction.RESUME_VOLUME -> player.volume = 1f
            AudioAction.PAUSE_TEMPORARY -> player.pause()
            AudioAction.PAUSE_FOREVER -> player.pause()
            AudioAction.RESUME -> player.play()
            AudioAction.NONE -> Unit
        }
    }
}
manager.requestFocus()   // 开始播放时申请
manager.abandonFocus()   // 停止播放时释放
```

## 构建与测试

```powershell
./gradlew :core-audio-focus:test
```
