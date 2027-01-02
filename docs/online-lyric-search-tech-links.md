# 在线歌词搜索技术链路与可复用代码整理

> **用途**：从 6 个开源仓库中抽取「在线搜索获取歌词」的技术链路与关键代码，筛掉需要私钥、账号登录、Cookie 注入的方案，整理成可直接复用的技术资产，供 Halcyon 车机版在线歌词匹配模块借鉴。
>
> **分析对象**：
> 1. [zhongyang219/MusicPlayer2](https://github.com/zhongyang219/MusicPlayer2)（C++ / MFC，分支 master）
> 2. [a14250/song-keeper](https://github.com/a14250/song-keeper)（Python，分支 main）
> 3. [BoXueDuoCai/MusicDG](https://github.com/BoXueDuoCai/MusicDG)（Python / Flask，分支 main）
> 4. [Shizuku11451/mixyun](https://github.com/Shizuku11451/mixyun)（Go，分支 main）
> 5. [zhangdiandong/UniversalMusicDownload](https://github.com/zhangdiandong/UniversalMusicDownload)（Python / Flask，分支 main）
> 6. [GaBoron/SPW-Lyrics](https://github.com/GaBoron/SPW-Lyrics)（Kotlin，分支 main）
>
> **筛选口径**：只保留「无需私钥、无需登录、无需用户提供 Cookie / token」即可发起搜索并拿到歌词的链路；需要密钥或登录态的接口在文中标注边界，不作为可复用方案。源码位置写作 `仓库/路径`，文末附 GitHub 链接。

---

## 〇、结论速览：最值得复用的链路

| 优先级 | 链路 | 来源仓库 | 免密钥 | 歌词形态 | 推荐理由 |
|---|---|---|---|---|---|
| ★★★ | LRCLIB 开放 API /api/get、/api/search | mixyun lyrics/lyrics.go | 完全开放 | LRC 逐行 / 逐词(TTML) | 协议最干净、有 429 退避与缓存兜底，适合作默认第一源 |
| ★★★ | 网易云 api/search/get + api/song/lyric | MusicPlayer2 NeteaseLyricDownload.cpp、SPW NeteaseMusicProvider.kt | 免登录 | LRC / YRC | 中文曲库覆盖最好；SPW 提供 EAPI 加密 + legacy 双通道兜底 |
| ★★☆ | QQ 音乐 c.y.qq.com 搜索 + lyric_download.fcg | MusicPlayer2 QQMusicLyricDownload.cpp、SPW QqMusicProvider.kt | 免登录 | QRC → 逐词 | 逐词精准；需实现 QRC 解密（DES-like + zlib），有工作量 |
| ★★☆ | 酷狗 lyrics.kugou.com/search、download | SPW KugouMusicProvider.kt | 免登录 | KRC → 逐词 | 搜索/下载两段式，签名算法固定，可复现 |
| ★☆☆ | AMLL TTML DB（GitHub raw 索引 + TTML） | SPW AmllProvider.kt | 静态资源 | TTML | 纯静态、零风控，适合兜底 |
| ★☆☆ | Unison /lyrics | mixyun lyrics/unison.go | 免密钥 | TTML/LRC/plain | 众包开放库；注意署名许可（2027-02-07 起强制） |

> **落地建议**：以 LRCLIB（国际/英文曲）+ 网易云（中文曲）为主源，酷狗/QQ 为逐词增强源，AMLL 静态索引为离线兜底；统一走「搜索候选 → 加权匹配 → 下载 → 解码 → 清洗 → 元信息回填」六段式管线。

---

## 一、通用技术链路模型（六个阶段）

所有仓库的在线歌词获取，本质上都是同一条管线：

```
[曲目元数据 Query]  title / artist / album / duration / fileName
        │
        ▼
① 构造搜索关键字 → ② 发起搜索请求 → ③ 解析候选列表
   artist+title       GET/POST 公开接口     JSON → Candidate`id,title,artist,album`
        │
        ▼
④ 加权匹配选最佳  ←  元数据相似度 + 结果排序 + 时长/文件名加权
        │
        ▼
⑤ 按 ID 下载歌词 → ⑥ 解码/清洗/合并 → 输出标准歌词文档
   lyric?id=xxx       LRC/QRC/KRC/TTML 解析、翻译/音译轨合并
```

- **阶段①②**：关键字构造见 MusicPlayer2 的 `CLyricDownloadCommon::SearchSongAndGetMatched`（LyricDownloadCommon.cpp）——标题为空用文件名（去扩展名）、无 artist 用标题、否则 `artist + " " + title`，再做 URL Encode。
- **阶段③**：各源返回结构不同，统一归一化为 `LyricsCandidate`（SPW `domain/LyricsCandidate`）。
- **阶段④**：MusicPlayer2 给出可量化公式（见第九节），SPW 用 `MatchEngine` + `LyricsSelectionPolicy` 做多源择优（见第五节）。
- **阶段⑤⑥**：各源下载与解码差异最大，是本文整理重点（第二、三、四节）。

---

## 二、网易云音乐链路（免登录，中文覆盖最好）

### 2.1 搜索接口

| 项 | 值 |
|---|---|
| 接口 | `http://music.163.com/api/search/get/` |
| 方法 | POST（MusicPlayer2）/ GET（SPW） |
| 参数 | `s=`URL 编码关键字`&limit=`条数`&type=1&offset=0` |
| 鉴权 | 无（公开接口，type=1 表示单曲） |

MusicPlayer2 的 URL 构造（MusicPlayer2/NeteaseLyricDownload.cpp:7）：

```cpp
std::wstring CNeteaseLyricDownload::GetSearchUrl(const std::wstring& key_words, int result_count)
{
    CString url;
    url.Format(L"http://music.163.com/api/search/get/?s=%s&limit=%d&type=1&offset=0",
               key_words.c_str(), result_count);
    return url.GetString();
}
```

SPW 在 Kotlin 侧加了 **双端点轮换 + 容错**（provider/NeteaseMusicProvider.kt）：

```kotlin
companion object {
    const val CLOUD_SEARCH_URL = "https://music.163.com/api/cloudsearch/pc"
    const val LEGACY_SEARCH_URL = "https://music.163.com/api/search/get"
    private val SEARCH_URLS = listOf(CLOUD_SEARCH_URL, LEGACY_SEARCH_URL)
}
override fun search(query, keywords, limit): List`LyricsCandidate` {
    var validResponse = false
    for (url in SEARCH_URLS) {
        runCatching { search(url, keywords, limit) }
            .onSuccess { rows -> validResponse = true; if (rows.isNotEmpty()) return rows }
    }
    if (validResponse) return emptyList()   // 有效响应但无候选
    throw lastFailure!!                      // 全部失败才抛错
}
private fun search(searchUrl, keywords, limit) {
    val url = "$searchUrl?s=${{encode(keywords)}&type=1&offset=0&total=true&limit=${limit"
    val root = parseToJsonElement(http.get(url, HEADERS)) as JsonObject
    check(root.long("code") == 200L)
    val songs = root.obj("result")!!.array("songs") ?: emptyList()
    // 兼容两套字段命名：artists/ar、album/al、duration/dt
}
```

**可复用点**：新接口 cloudsearch/pc 优先、旧接口 search/get 兜底；解析时同时兼容 `artists|ar`、`album|al`、`duration|dt` 三套字段，抗接口变更。

### 2.2 歌词下载接口

| 形态 | URL | 返回 |
|---|---|---|
| 普通 LRC（MusicPlayer2） | `http://music.163.com/api/song/media?id=`id`` | JSON，含 lrc.lyric |
| 带翻译（MusicPlayer2） | `http://music.163.com/api/song/lyric?os=osx&id=`id`&lv=-1&kv=-1&tv=-1` | JSON，含 lrc / tlyric |
| EAPI 逐词（SPW 优先） | `https://interface3.music.163.com/eapi/song/lyric/v1` | yrc / lrc / ytlrc / yromalrc |
| Legacy 兜底（SPW） | `https://music.163.com/api/song/lyric?id=`id`&lv=-1&kv=-1&tv=-1&yv=-1&rv=-1&ytv=-1&yrv=-1` | 同上 |

请求头统一带 `Referer: https://music.163.com/`。

**EAPI 参数加密（SPW `NeteaseEapi.encrypt`，AES-ECB + MD5 签名）**——拿到逐词 YRC 的关键：

```kotlin
private val key = "e82ckenh8dichen8".toByteArray(US_ASCII)   // 内置固定常量，非用户私钥
fun encrypt(url: String, values: Map`String,String`): Map`String,String` {
    val apiPath = url.replace("https://interface3.music.163.com/e", "/")
                     .replace("https://interface.music.163.com/e", "/")
    val json = buildJsonObject { values.forEach { (k,v) -> put(k,v) } }.toString()
    val digest = MessageDigest.getInstance("MD5")
        .digest("nobody${apiPath${use${json${md5forencrypt".toByteArray(UTF_8))
    val digestHex = HexFormat.of().formatHex(digest)
    val message = "${apiPath-36cd479b6b5-${json-36cd479b6b5-${digestHex"
    val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
    return mapOf("params" to HexFormat.of().withUpperCase()
        .formatHex(cipher.doFinal(message.toByteArray(UTF_8))))
}
fun header() = buildJsonObject {  // 模拟 Android 客户端，全部匿名
    put("__csrf",""); put("appver","8.0.0"); put("os","android")
    put("versioncode","140"); put("MUSIC_U","")  // 空值，不依赖登录
}
```

> **边界**：`e82ckenh8dichen8` 是客户端内置常量（非用户密钥、非登录态），属于逆向出的公开算法参数，符合免私钥口径。EAPI 失败自动降级到 legacy `api/song/lyric`（`fetch()` 的 `runCatching{ fetchEapi } ?: runCatching{ fetchFallback }`）。

### 2.3 歌词清洗（MusicPlayer2 `DisposeLryic`）

JSON 返回里歌词是带字面 `\n`/`\r\n` 转义的字符串，需还原：

```cpp
size_t index1 = lyric_str.find('[');          // 第一个 '[' 即歌词起点
lyric_str = lyric_str.substr(index1, lyric_str.size() - index1 - 13);
if (lyric_str.back() == L'\"') lyric_str.pop_back();
// 逐字符把 \r\n / \n\n → CRLF，\r / \n → CRLF，\" → "
```

### 2.4 逐词轨合并（SPW）

按优先级合并三轨：原词（yrc 优先、lrc 兜底）+ 翻译（ytlrc/tlyric）+ 音译（yromalrc/romalrc），并用 `LyricsContentFilter.clean()` 去广告行/空白行。判断 YRC 的依据是行首匹配 `^\s*[\d+,\d+]`。

---

## 三、QQ 音乐链路（免登录，逐词 QRC）

### 3.1 搜索

MusicPlayer2 用经典 client_search_cp（QQMusicLyricDownload.cpp:6）：

```cpp
url.Format(L"https://c.y.qq.com/soso/fcgi-bin/client_search_cp?p=1&n=%d&w=%s&format=json",
           result_count, key_words.c_str());
// 解析 data.song.list[]: songname / songmid / albumname / interval / singer[].name / cdIdx
```

SPW 实现四种免登录变体并 **对冲式并发**（QqSearchProtocol.kt + QqSearchClient.kt），谁先返回非空结果就用谁：

| 变体 | 端点 | method |
|---|---|---|
| LITE | `https://u.y.qq.com/cgi-bin/musicu.fcg` | DoSearchForQQMusicLite |
| MOBILE | `https://u6.y.qq.com/cgi-bin/musicu.fcg` | DoSearchForQQMusicMobile |
| DESKTOP | `https://shu6.y.qq.com/cgi-bin/musicu.fcg` | DoSearchForQQMusicDesktop |
| LEGACY | `https://c.y.qq.com/soso/fcgi-bin/client_search_cp` | GET |

公共请求体模板（LITE）关键字段：

```json
{"comm":{"ct":11,"cv":1003006,"v":1003006,"os_ver":"15",
"phonetype":"24122RKC7C","tmeAppID":"qqmusiclight","nettype":"NETWORK_WIFI"},
"req_1":{"module":"music.search.SearchCgiService",
"method":"DoSearchForQQMusicLite",
"param":{"query":"关键词","search_type":0,"num_per_page":30,"page_num":1}}}
```

**可复用点**：`comm` 里 `uin=0` / `tmeLoginType=0`，全程匿名；`QqSearchClient` 用 `ExecutorCompletionService` + 虚拟线程，每 900ms 启动一个变体，先到先用，2 分钟 LRU 缓存，超时 5s 全部取消——值得移植的「多端点竞速」模式。

### 3.2 歌词下载与 QRC 解密

MusicPlayer2 简洁版（nobase64=1，直接拿明文 LRC）：

```cpp
lyric_url.Format(L"https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?"
                  L"songmid=%s&format=json&nobase64=1", song_id.c_str());
HttpGet(lyric_url, result, L"Referer: https://y.qq.com/\r\nUser-Agent: Mozilla/5.0 ...");
// JSON: lyric（原文）+ trans（翻译）
```

SPW 逐词版（QqMusicProvider.kt）：

```
GET https://c.y.qq.com/qqmusic/fcgi-bin/lyric_download.fcg
    ?version=15&miniversion=82&lrctype=4&musicid=`musicId`
Header: Referer: https://y.qq.com/
返回 XML：`LyricInfo``Lyric_1``content`...hex...`/content`
          `contentts`译`/contentts``contentroma`音译`/contentroma`
```

`content` 为偶数长度十六进制串 → `QrcCodec.decryptHex()`：

- `HexFormat.parseHex` → 每 8 字节一块，用 `QqDesLike.decrypt`（DES 兼容实现，含两处历史 S-box 偏差，key = `!@#)(*$%123ZXC!@!@#)(NHL` 共 24 字节 = 3 个 DES 子密钥）
- 解密后 `InflaterInputStream`（zlib）解压 → UTF-8 文本，去 BOM。
- 解析 QRC 行：`[start,duration]词(词start,词duration)...`（`QrcCodec.parse`，正则 `^\[(\d+),(\d+)](.*)$` 与 `(.*?)\((\d+),(\d+)\)`）。

> `QqDesLike` 是完整 DES 实现（初始置换 / 16 轮子密钥 / Feistel / 逆置换），源码约 120 行，可直接移植。属公开算法，无私钥。

---


## 四、酷狗音乐链路（免登录，KRC 逐词）

SPW `KugouMusicProvider.kt` + `KugouSearchClient.kt`：

### 4.1 搜索（两段签名）

```
GET https://complexsearch.kugou.com/v2/search/song?`params`&signature=`md5`
params = userid=0, appid=3116, token="", clienttime=`秒级时间戳`,
         iscorrection=1, uuid=-, mid=md5(clienttime), dfid=-, clientver=11070,
         platform=AndroidFilter, keyword=`词`, page=1, pagesize=`limit`
signature = md5( SALT + sorted(params).map{"k=v"}.join("") + SALT )
SALT = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
Header: User-Agent: Android14-1070-11070-201-0-SearchSong-wifi, x-router: complexsearch.kugou.com
```

失败回退 `https://songsearch.kugou.com/song_search_v2?keyword=...&page=1&pagesize=...`。解析 `data.lists[]`，兼容 `Grp|grp|group` 递归展开，`FileHash` 作为候选 ID，`Singers[]`/`SingerName`、`Duration`、`AlbumName`。

### 4.2 歌词下载（两步走）

```
① 搜索定位：
GET https://lyrics.kugou.com/search
    ?ver=1&man=yes&client=pc&keyword=`artist - title`&duration=`ms`&hash=`hash`
→ candidates[0].`id, accesskey`

② 下载：
GET https://lyrics.kugou.com/download
    ?ver=1&client=pc&id=`id`&accesskey=`accesskey`&fmt=krc&charset=utf8
→ JSON.content（base64）
```

### 4.3 KRC 解密（KrcCodec.kt）

```kotlin
val decryptKey = byteArrayOf(0x40,0x47,0x61,0x77,0x5e,0x32,0x74,0x47,
                             0x51,0x36,0x31,0x2d,0xce.toByte(),0xd2.toByte(),0x6e,0x69)
fun decryptBase64(content: String): String {
    val encrypted = Base64.getDecoder().decode(content)
    require(encrypted.copyOfRange(0,4).contentEquals("krc1".toByteArray()))
    val compressed = encrypted.copyOfRange(4, encrypted.size)
    // 逐字节 XOR 16 字节循环密钥
    compressed.indices.forEach { i ->
        compressed[i] = (compressed[i].toInt() xor decryptKey[i % 16]).toByte() }
    return InflaterInputStream(ByteArrayInputStream(compressed))
        .readBytes().toString(UTF_8).removePrefix("`uFEFF")
}
```

解析逐词行：`[start,duration]``offset,dur,0`字`offset,dur,0`词...`（正则 `^\[(\d+),(\d+)](.*)$` + `<(\d+),(\d+),\d+>(.*?)(?=<...>|$)`）；翻译/音译轨来自 `[language:`base64 JSON`]`（content[].type：1=译、0=音译）。

---

## 五、多源聚合与择优（SPW-Lyrics 架构，工程价值最高）

### 5.1 Provider 抽象（统一接口，可直接照搬）

```kotlin
interface LyricsProvider {
    val source: LyricsSource
    val automaticSearchBudgetMillis: Long get() = 12_000   // 单源软预算
    fun configurationStatus(): ProviderSearchStatus? = null  // 仅本地检查，绝不等待网络
    fun automaticSearchQueries(query: TrackQuery): List`String` = query.searchQueries()
    fun search(query, keywords, limit=20): List`LyricsCandidate`
    fun fetch(candidate: LyricsCandidate): LyricsDocument?
    fun metadata(candidate: LyricsCandidate): LyricsCandidate = candidate
}
```

SPW 内置源：Netease、Qq、Kugou、Apple（lrc.red / iTunes / paxsenix TTML）、Soda（汽水）、Amll、LrcShare、Migu、MusicBrainz（仅元数据）、Local。

### 5.2 统一 HTTP 客户端（抗风控基类，ProviderHttpClient.kt）

- 连接超时 2s / 读取超时 5s，全程可中断（检查 `Thread.currentThread().isInterrupted`）。
- UA：`Mozilla/5.0 ... SPW-Lyrics/3.0.0`；`Accept-Encoding: gzip` 自动解压。
- 按响应 Content-Type 的 charset 解码，默认 UTF-8。
- TLS 失败时降级 `DirectHttpsFallback`（直连 IP + 保留 SNI）。
- `getAuthenticated` 关闭重定向，避免把凭证头转发给第三方。

> 车机版可实现精简版：超时 + UA + gzip + charset + 可中断。

### 5.3 并行调度与「渐进式出结果」（LyricsResolver.kt）

- 所有源并行提交到 `ProviderTaskPool`（虚拟线程）。
- `collectProgressively`：达到快照截止时间就先回调当前最佳结果（UI 先出词），后台继续找更优结果。
- `unbeatable(...)`：当前结果质量已不可超越时提前终止。
- 单源超时 = automaticSearchBudgetMillis（默认 12s），总超时另加余量。
- 用 `LyricsSelectionPolicy.select()` 按用户配置的源优先级 + 质量（KARAOKE_SYNCED > PLAIN）择优。

### 5.4 静态兜底源：AMLL TTML DB（AmllProvider.kt + AmllIndexStore.kt）

- 索引：`https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/metadata/raw-lyrics-index.jsonl`（JSONL，每行 metadata 键值对）。
- 歌词：`https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/raw-lyrics/`id`.ttml`（旧路径 `am-lyrics/`）。
- 索引落盘缓存（TTL 6h），后台单线程刷新，失败保留本地旧索引；刷新不占用调用方的搜索截止时间。

---

## 六、开放公共 API 链路（mixyun，协议最干净）

mixyun 的 `lyrics/` 包把三个开放源统一成 `Lyrics` 结构（Synced/Instrumental/Lines/Source/SourceURL/Language/Matched*），全部免密钥。

### 6.1 LRCLIB（lyrics/lyrics.go）

```
BaseURL = https://lrclib.net/api
① 精确查：GET /api/get?track_name=`t`&artist_name=`a`[&album_name=`al`][&duration=`秒`]
   → 200 `trackName, artistName, duration, instrumental, plainLyrics,
           syncedLyrics, hasWordSync, lyricsfile`
   404 → ② 搜索：GET /api/search?track_name=`t`&artist_name=`a`
         → closest(found, duration)：12 秒内取最接近者，带词优先（+2s 容差）
503（忙）→ GET /api/get-cached（仅查自己的库）
429 → 读 Retry-After 头，holdoff 时间内不再请求（防封）
```

- 逐词：`hasWordSync=true` 时解析 `lyricsfile`（YAML）里的 word-sync。
- 逐行：`syncedLyrics` 走 `ParseLRC`（正则 `\[(\d+):(\d{1,2})(?:[.:](\d{1,3}))?\]`，支持 `[offset:±n]`）。
- 纯文本：`plainLyrics`；器乐：`instrumental=true`。
- 必须带自定义 `User-Agent`（LRCLIB 要求）。

### 6.2 Unison（lyrics/unison.go）

```
GET https://unison.betterlyrics.org/lyrics?v=`YouTube视频ID`
  无视频ID 则 song=`t`&artist=`a`[&album=`al`][&duration=`秒`]（时长 2 秒容差）
→ `success, code, data:{lyrics, format:"ttml|lrc|plain", language, videoId,
                        submitter:{displayName,keyId}}`.
- 429 同样读 Retry-After 做 holdoff。
- 免密钥；数据采用 Unison Community License，展示须署名
  "Lyrics from Unison · submitted by `name`"（2027-02-07 起强制）。
```

### 6.3 BetterLyrics（lyrics/betterlyrics.go，边界注意）

```
GET https://api.betterlyrics.org/getLyrics?s=`title`&a=`artist`&al=`album`&d=`秒`
→ `ttml`
- 免密钥可读，但只能命中「它已缓存的歌」，且必须四要素齐全；
  未缓存返回 401（源码注释明确：would need a key to fetch）——
  因此不作主源，只作 3s 超时的补充源。
```

### 6.4 组合策略（docs/lyrics.md 描述的实际顺序）

BetterLyrics → Unison → LRCLIB →（音乐视频时）YouTube 字幕 / YouTube Music 匹配后按歌名回查 LRCLIB。每源超时 ≤3s，保证卡不住。

---

## 七、Python 侧：歌词只是搜索结果的一个字段

MusicDG 与 UniversalMusicDownload 都基于 `musicdl` 生态，**本身不做歌词搜索**，而是在线搜索歌曲时顺带拿到 `lyric` 字段并落盘 `.lrc`：

- 源列表（UniversalMusicDownload/src/app.py:53）：MiguMusicClient、NeteaseMusicClient、KuwoMusicClient、QQMusicClient、KugouMusicClient、FiveSingMusicClient、JamendoMusicClient。
- 并发流式搜索：`_constructsearchurls(keyword, rule, request_overrides)` → 多 URL 分片 → 线程池 `client._search(...)` → `_drain` 归并去重。
- 歌词保存（app.py:472）：`SongInfoUtils.savelyricsthenwritetagstoaudio(..., lyric=...)`，把 `song_info.lyric` 写成同名 `.lrc` 并写入音频标签。
- MusicDG backend/search.py:525 的自定义源 DTO 同样透传 `lyric=item.get("lyric")`。

> 可复用点：「多源并发搜索 + 按 token 注册结果 + 下载时回写 .lrc」的编排思路，适合做「搜索即缓存歌词」。注意 musicdl 底层各 client 的歌词抓取实现未在仓库内，需另行评估是否免登录，故仅作架构参考。

## 八、song-keeper：歌词清洗与质量判定（lyric_norm.py）

不负责在线搜索，但提供高质量的 **歌词规范化**，适合作为所有在线源拿到文本后的统一后处理：

- `normalize_lyric`：剥除被序列化成 Python list/tuple repr 的外层包裹（用 `ast.literal_eval`）、还原字面 `\r\n`/`\n`/`\t`、折叠连续空行、剔除 NULL/None/暂无歌词 等占位。
- `lyric_format`：分类 empty / instrumental / lrc / plain；`has_timestamp` 正则 `^\[\s*\d{1,2}:\d{1,2}(?:[.:]\d{1,3}(?:-\d+)?)?\]`。
- `detect_issues`：输出 wrapped_list / literal_escape / placeholder / no_lyric / instrumental / plain_text / blank_heavy；其中 instrumental 仅提示不判损坏——这个「纯音乐不算错」的处理很实用。

---

## 九、匹配算法：从候选里挑对歌

### 9.1 MusicPlayer2 加权公式（LyricDownloadCommon.cpp:SelectMatchedItem）

```
weight = 0.4 × 相似度(标题, 标题)
       + 0.4 × 相似度(艺术家, 艺术家)
       + 0.3 × 相似度(专辑, 专辑)
       + 0.3 × 相似度(文件名, 标题)
       + 0.3 × 相似度(文件名, 艺术家)
       + 0.05 × (1 - i×0.02)      // 排序权重，第 1 项=1，逐项递减
若 max(weight) < 0.3 → 判定无匹配（返回 -1）
```

相似度用 `StringSimilarDegree_LD`（Levenshtein 编辑距离归一化）。

### 9.2 mixyun 时长择优（lyrics/lyrics.go:closest）

搜索结果里挑与 duration 最接近者：差值 ≤12s 才接受；带 syncedLyrics 的比纯文本多 2s 容差（优先要带时间轴的）。

### 9.3 工程启示

- 主源用「元数据相似度 + 排序 + 时长」三因子打分，阈值卡死避免挂错歌词。
- 多源结果用「质量优先 + 用户源优先级」二次择优（SPW LyricsSelectionPolicy）。
- 质量梯度：逐词(QRC/KRC/YRC/TTML) > 逐行(LRC) > 纯文本。

---

## 十、车机版落地建议（Halcyon For Car）

1. **源优先级**：LRCLIB（通用）→ 网易云 api/search/get + api/song/lyric（中文主力）→ 酷狗/QQ（逐词增强，可选）→ AMLL 静态索引（兜底）。全部免密钥/免登录。
2. **统一管线**：照 5.1 的 LyricsProvider 抽象实现各源；搜索阶段并行竞速（QQ 的 hedge 模式），下载阶段单源 5~12s 预算 + 全局截止时间 + 可中断。
3. **解码层**：统一内部文档模型（行/词/翻译/音译/来源/质量），LRC（ParseLRC 正则复用）、YRC/QRC/KRC（QrcCodec/KrcCodec 算法复用）、TTML（TtmlCodec）、逐词 YAML（LRCLIB lyricsfile）都归一到该模型。
4. **后处理**：套用 song-keeper normalize_lyric + MP2 DisposeLryic 做转义还原、占位剔除、纯音乐识别。
5. **网络基类**：超时(2s/5s) + UA + gzip + charset 解码 + 429 Retry-After 退避 + TLS 失败兜底；请求头一律匿名。
6. **合规**：Unison 数据需按 Unison Community License 署名；BetterLyrics 无 key 时仅作补充，不要伪造/注入他人 Cookie；网易云 EAPI 用内置公开常量、保持 MUSIC_U 为空。
7. **测试**：为每源准备「搜索 JSON → 候选 → 下载原文 → 解码后歌词」固定样例做回归；把 429/503/超时/格式变更作为必测分支。

---

## 附录 A：源码链接索引（默认分支 HEAD）

**MusicPlayer2（master）**

- LyricDownloadCommon.cpp —— 关键字构造、加权匹配：https://github.com/zhongyang219/MusicPlayer2/blob/master/MusicPlayer2/LyricDownloadCommon.cpp
- LyricDownloadCommon.h —— 抽象基类接口：https://github.com/zhongyang219/MusicPlayer2/blob/master/MusicPlayer2/LyricDownloadCommon.h
- NeteaseLyricDownload.cpp —— 网易云搜索/下载/清洗：https://github.com/zhongyang219/MusicPlayer2/blob/master/MusicPlayer2/NeteaseLyricDownload.cpp
- QQMusicLyricDownload.cpp —— QQ 搜索/下载/JSON 解析：https://github.com/zhongyang219/MusicPlayer2/blob/master/MusicPlayer2/QQMusicLyricDownload.cpp

**SPW-Lyrics（main）**

- provider/LyricsProvider.kt —— Provider 抽象：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/LyricsProvider.kt
- provider/ProviderHttpClient.kt —— HTTP 基类：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/ProviderHttpClient.kt
- provider/NeteaseMusicProvider.kt —— 网易云 + EAPI 加密：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/NeteaseMusicProvider.kt
- provider/QqMusicProvider.kt —— QQ 歌词 + QRC 解密：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/QqMusicProvider.kt
- provider/QqSearchProtocol.kt / QqSearchClient.kt —— QQ 四变体竞速：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/QqSearchProtocol.kt
- provider/KugouMusicProvider.kt / KugouSearchClient.kt —— 酷狗搜索/下载：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/KugouMusicProvider.kt
- codec 目录（QrcCodec.kt / KrcCodec.kt / QqDesLike.kt）—— QRC/KRC 解密：https://github.com/GaBoron/SPW-Lyrics/tree/main/src/main/kotlin/dev/gaboron/spwlyrics/codec
- provider/AmllProvider.kt / AmllIndexStore.kt —— AMLL 静态索引：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/AmllProvider.kt
- provider/AppleMusicProvider.kt / LrcRedClient.kt —— Apple/ISRC TTML：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/AppleMusicProvider.kt
- provider/SodaMusicProvider.kt —— 汽水音乐：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/provider/SodaMusicProvider.kt
- application/LyricsResolver.kt —— 多源并行择优：https://github.com/GaBoron/SPW-Lyrics/blob/main/src/main/kotlin/dev/gaboron/spwlyrics/application/LyricsResolver.kt

**mixyun（main）**

- lyrics/lyrics.go —— LRCLIB + LRC 解析 + 时长择优：https://github.com/Shizuku11451/mixyun/blob/main/lyrics/lyrics.go
- lyrics/betterlyrics.go —— BetterLyrics：https://github.com/Shizuku11451/mixyun/blob/main/lyrics/betterlyrics.go
- lyrics/unison.go —— Unison：https://github.com/Shizuku11451/mixyun/blob/main/lyrics/unison.go
- docs/lyrics.md —— 歌词源组合说明：https://github.com/Shizuku11451/mixyun/blob/main/docs/lyrics.md

**UniversalMusicDownload（main）**：src/app.py —— 多源并发编排 + .lrc 落盘：https://github.com/zhangdiandong/UniversalMusicDownload/blob/main/src/app.py
**MusicDG（main）**：backend/search.py —— 流式多源搜索：https://github.com/BoXueDuoCai/MusicDG/blob/main/backend/search.py
**song-keeper（main）**：lyric_norm.py —— 歌词规范化/质量判定：https://github.com/a14250/song-keeper/blob/main/lyric_norm.py

---

## 附录 B：被排除的方案（需要私钥 / 登录 / Cookie）

| 方案 | 来源 | 排除原因 |
|---|---|---|
| BetterLyrics 专属曲库 | mixyun betterlyrics.go | 401 表示未缓存歌曲，需 key 才能抓取；仅可只读命中已缓存曲，作补充不作主源 |
| Apple Music 官方 API | — | 需 developer token / 用户授权；SPW 改用 lrc.red（ISRC）与公开 TTML 缓存绕过 |
| Spotify Web API 歌词 | — | 需 OAuth 用户令牌；上述仓库未采用 |
| 需登录态的网盘/私有曲库 | — | 未在上述仓库出现，亦不纳入 |

> 文中所有免登录接口的可用性以各平台实际为准；逆向类公开接口（网易云 EAPI、QQ/酷狗签名、QRC/KRC 解密）可能随平台升级失效，务必实现多源兜底与格式回归测试。

