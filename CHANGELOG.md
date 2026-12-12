# 0.2.12

车机版接入 Car-Music 的音乐模式音频焦点方案：导航播报与语音助手播报不再打断音乐，
来电临时暂停、挂断自动续播。

中文更新日志

### 变更

- **接入车机音频焦点方案（音乐模式）**：新增 `core-audio-focus` 模块，
  由它统一申请与释放系统音频焦点，并感知焦点回调、来电状态、系统活跃播放流三类事件。
  Media3 自带的焦点处理同步关闭，避免两个焦点客户端互相抢占、播放被随机打断。
- **导航播报与语音助手播报只压低音量，不再打断播放**：
  车机的语音助手根本不走 Android 音频焦点，导航播报又常用"允许 duck"的方式抢焦点，
  被 duck 的一方收不到任何焦点事件——这些场景过去只能靠猜。
  新方案改为直接看系统活跃播放流的 usage，
  命中语音助手（usage=ASSISTANT）与导航播报（usage=ASSISTANCE_NAVIGATION_GUIDANCE）时
  把音乐压低到 30%，播报结束后再还原；多个来源同时压低时会逐一配对释放。
- **来电临时暂停、挂断自动续播**：焦点被临时抢占时先压低音量，
  3 秒内拿不回来才升级为暂停；焦点永久丢失则暂停且不自动恢复。
  用户自己按下的暂停不会被焦点事件重新拉起。
- **焦点只在播放时占用**：开始播放才申请焦点，停止播放立即释放，
  不再常驻占用焦点去影响导航、电话等车机系统应用。
- **「关闭音频焦点」开关实时生效**：该开关现在直接门控新模块的申请与事件消费，
  切换后立即生效，不再需要重启播放服务。

English changelog

### Changes

- **Car audio focus handling (music mode) is now in place**: a new `core-audio-focus` module
  owns requesting and releasing the system audio focus and senses three kinds of external
  events — focus callbacks, call state, and the system's active playback streams. Media3's
  built-in focus handling is switched off accordingly, so the two focus clients no longer
  fight each other and interrupt playback at random.
- **Navigation guidance and voice-assistant announcements duck the music instead of
  interrupting it**: a car voice assistant does not go through the Android audio focus API at
  all, and navigation guidance usually grabs focus in a "duck is allowed" way that leaves the
  ducked app completely blind. Those cases used to be guesswork. The new module watches the
  usage of the system's active playback streams instead and ducks the music to 30% when it
  sees assistant TTS (usage=ASSISTANT) or navigation guidance
  (usage=ASSISTANCE_NAVIGATION_GUIDANCE), restoring the level once the announcement ends.
  Several simultaneous sources are tracked and released one by one.
- **Incoming calls pause temporarily and resume afterwards**: a transient focus loss ducks
  first and only escalates to a pause if the focus is not back within 3 seconds; a permanent
  focus loss pauses without auto-resuming. A pause the user triggered themselves is never
  undone by a focus event.
- **The focus is held only while music plays**: it is requested when playback starts and
  released as soon as playback stops, instead of being held permanently and getting in the way
  of navigation or phone apps on the head unit.
- **The "disable audio focus" switch now takes effect immediately**: it gates the new module's
  focus requests and event consumption directly and no longer needs the playback service to
  restart.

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

