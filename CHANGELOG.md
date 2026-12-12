# 0.2.11

车机版下线 USB DAC 独占模式，并取消听歌统计两项阈值的手动调整入口。

中文更新日志

### 变更

- **USB DAC 独占模式整体下线**：设置里的「USB DAC 独占模式」开关删除，
  随之清掉的是整条独占链路——USB 设备路由控制器、AAudio Exclusive 会话与状态、
  渲染层的独占开流分支，以及原生 Oboe 层里"请求 Exclusive + 绑定设备 +
  禁止重采样"的那套参数（JNI 签名同步收窄为共享模式）。
  音频输出后端（系统 / AAudio / OpenSL ES）、位深与采样率设置全部保留，
  车机常用的这些能力不受影响。
- **听歌统计的「播放比例」与「播放时长」不再可调**：「音频」页里这两个滑杆删除，
  对应的持久化键与备份恢复项一并移除。
  计入判定逻辑本身不变——仍是"达到 50% 或达到 3 分钟，满足其一即计入一次"，
  只是不再让用户手动改这两个数。

English changelog

### Changes

- **The USB DAC exclusive mode is gone**: the "USB DAC exclusive mode" switch is removed from
  the audio settings, and with it the whole exclusive chain — the USB device routing
  controller, the AAudio exclusive session and its status, the exclusive branch of the
  renderer's open path, and the native Oboe layer's "request Exclusive + pin the device +
  forbid resampling" parameters (the JNI signature is narrowed to shared mode accordingly).
  The audio output backend (system / AAudio / OpenSL ES), bit depth and sample rate
  settings are all kept, so what a head unit actually uses is unaffected.
- **The listening-stats "play ratio" and "play duration" are no longer adjustable**: both
  sliders are removed from the audio page, together with their persisted keys and their
  backup/restore entries. The counting rule itself is unchanged — a play still counts
  once it reaches 50% or 3 minutes, whichever comes first — users just cannot change
  those two numbers anymore.

