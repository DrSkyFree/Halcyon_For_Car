<!--suppress ALL -->

<h1 align="center">RoadTune</h1>

<p align="center">
  <b>A local music player for Android automotive head units</b>
</p>

<p align="center">
  <a href="https://github.com/DrSkyFree/Halcyon_For_Car/releases"><img src="https://img.shields.io/github/v/release/DrSkyFree/Halcyon_For_Car?style=flat&color=6750A4" alt="Version"></a>
  <a href="https://github.com/DrSkyFree/Halcyon_For_Car/releases"><img src="https://img.shields.io/github/downloads/DrSkyFree/Halcyon_For_Car/total?style=flat&color=orange" alt="Downloads"></a>
  <a href="https://github.com/DrSkyFree/Halcyon_For_Car/commits"><img src="https://img.shields.io/github/last-commit/DrSkyFree/Halcyon_For_Car?style=flat" alt="Last Commit"></a>
  <a href="README.md"><img src="https://img.shields.io/badge/Document-Chinese-red.svg" alt="CN"></a>
</p>

<p align="center">
  <b>Local music · USB flash-drive music · Word-by-word lyrics · Multiple player layouts · Car adaptation</b>
</p>

---

## ✨ Overview

**RoadTune** is an Android local music player built with **Jetpack Compose, Miuix and AndroidX Media3**,
targeting **automotive head units running Android 9.0 (API 28) or newer**.

It brings the core phone-player experience to the car: a local library with USB flash-drive
dual-channel scanning, word-by-word lyrics, several player-page layouts, a built-in equalizer
with spatial effects, and a navigation and settings system re-laid out for large car screens.
The app ships Simplified Chinese only; the interface language is fixed to Simplified Chinese.

> **This repository is the car-head-unit branch.** It builds on
> [upstream Halcyon](https://github.com/Kifranei/Halcyon) with system-version adaptation, car
> display-profile adaptation, USB flash-drive support and a large set of feature removals.
> The application id `com.ella.music.car` does not clash with upstream, so both can be
> installed on the same device.

---

## 🚗 Car adaptation

RoadTune targets head units, not phones.

| Profile | Layout |
|:--|:--|
| Car (portrait) | Large-screen phone-style layout with a bottom bar of large buttons |
| Car (landscape) | Left navigation rail, no bottom bar; lists and the player page re-flow for wide screens |

Those are the only two display profiles. You can switch between them under
**Settings → Appearance & Home → Screen display & fonts**.
Bottom-bar entries, the startup destination and the bar style are all customizable, and
bar items support drag-to-reorder and hiding.

Car-specific handling:

- **USB flash-drive music** — `UsbMountWatcher` watches mount/unmount broadcasts and volume
  fingerprints, so a freshly inserted drive is rescanned without restarting the app.
- **Two-stage scanning** — Stage 1 does a zero-overhead shallow scan that surfaces songs and
  covers within seconds; Stage 2 fills in deep tags concurrently in the background.
- **Large-screen typography** — list end padding, the index bar hugging the left edge and the
  scroll grip hugging the right edge are all retuned for in-car viewing distance.
- **Display tuning** — scaling, cover size, edge margins and fullscreen policy live on their
  own settings page.

---

## 🎵 Features

### Library and playlists

- The library keeps **local** sources only: system media-store scanning, custom folder scanning
  and direct USB reads (both SAF and direct filesystem paths).
- Browse by album, artist, folder, genre, year, composer and lyricist; the library offers list and
  multi-column cover-grid layouts, switchable with a two-finger gesture while keeping your place.
- Before the first scan you can choose whether to enable full-tag search, which makes composing,
  lyric writing, comments, aliases and custom tags searchable.
- Supports local playlists, the favourites playlist, a five-star-song playlist, playlist
  import/export, desktop shortcuts and custom drag-to-reorder.
- Playlists and folder playlists can each show star and heart filters; the library supports the
  same two filters.
- Album recognition considers both album name and album artist, so identically named albums by
  different artists never merge.
- Custom artist separators (`/`, `;`, `&`, …) split and aggregate collaboration tracks.
- Artist biographies and images can be pulled from public sources such as Wikipedia and Last.fm,
  with configurable source priority.
- Album pages have a dedicated introduction editor. Local albums write to the `<review>` tag of
  the neighbouring `album.nfo`; when the folder is not writable the text falls back to app storage.
- Library analytics (format / quality / sample rate / bit depth distribution) and recent-playback
  history stay entirely on the device.

### Player page and lyrics

- Eight player layouts: RoadTune, Apple Music, immersive lyrics, vinyl turntable, fan cards,
  film strip, radio wave and editorial — plus "wide adaptive" and "CoverFlow" for landscape.
- Word-by-word and letter-by-letter lyrics with ELRC and TTML parsing; lyrics come from embedded
  tags and local lyric files.
- Dynamic video covers: local videos can be matched per song, per album or as a global fallback.
- Artist covers support multi-image rotation and MP4/MKV/WebM/MOV video backgrounds; long-pressing
  a cover opens a full-screen gallery with paging, save and share.
- Built-in equalizer: 10-band EQ, master gain, parametric EQ, tone shaping, compressor, dynamic EQ,
  Moog ladder filter, peak limiter, stereo widening, 360° surround and panorama, headphone
  crossfeed, loudness, reverb, mono bass enhancement and speaker optimization.
- Low-latency Oboe audio output with ReplayGain and crossfading; DLNA casting is supported.
- The spectrum visualizer and the lyric timing editor are standalone screens.
- Two home-screen widgets (compact and expanded) let you control playback and see progress and
  cover art straight from the launcher.

### Song ratings and favourites

- Ratings are written into the file's ID3 tags (`RATING` frame), so they survive a device change
  or a reinstall; `RATING`, `POPM` and `RATE` tags are all read back.
- The library and playlist pages can filter by hearted songs, unrated, all ratings, or each
  individual star from 1 to 5.
- Hearts and the five-star playlist stay in sync: hearting a song in the player files it under
  favourites.

### Data and backup

- Full in-app backup and restore of settings, playlists, playback history and statistics.
- WebDAV backup plus a scheduled auto-backup job.
- Playlist import and export for migrating from other apps.

---

## ⚙️ Settings

| Group | Contents |
|:--|:--|
| Appearance & Home | Theme and interface, screen display and fonts, bottom-bar entries and style, home customization |
| Lyrics | Lyric display, lyric source, lyric styling, word highlighting, timing editor |
| Music & Playback | Audio output, playback modes, equalizer and effects, casting |
| Library & Scanning | Scan folders, tag and matching rules, album merge strategy, full-tag search |
| Covers | Artist image download, cover folder, dynamic covers |
| App Data | Backup and restore of settings, playlists, history and statistics, maintenance and logs, performance diagnostics |

The settings screen has a built-in search box that locates a setting by name, summary or keyword.

---

## 🏗️ Building

### Requirements

| Item | Version |
|:--|:--|
| JDK | 17 |
| Android Gradle Plugin | 9.4.1 |
| Kotlin | 2.4.20 |
| compileSdk / targetSdk | 37 |
| minSdk | 28 (Android 9.0) |
| Gradle | 9.8 |

### Quick build

```bash
./gradlew :app:compileReleaseKotlin      # fast compile check
./gradlew :app:assembleRelease          # produce release APKs
```

By default only the two ARM ABIs a head unit needs are built (`arm64-v8a` and `armeabi-v7a`);
the artifacts land in `app/build/outputs/apk/release/`. Each release package is about 23 MB.

Common build flags:

```bash
# pick ABIs explicitly
./gradlew :app:assembleRelease -PellaAbi=arm64-v8a,armeabi-v7a

# add an x86_64 emulator build (needs a local NDK / CMake and compiles native code on the spot)
./gradlew :app:assembleDebug -PellaAbi=x86_64 -PellaBuildNative=true

# produce a universal package as well
./gradlew :app:assembleRelease -PellaUniversal=true
```

### Permanent signing

Release builds are signed with a key that is fixed for the lifetime of the project. **The signing
key must never change** — changing it forces users to uninstall and reinstall, losing all data.
Building a release needs four environment variables:

| Variable | Meaning |
|:--|:--|
| `RELEASE_STORE_FILE` | Path to the keystore |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias |
| `RELEASE_KEY_PASSWORD` | Private key password |

When they are missing, a local release build is aborted by the `verifyReleaseSigning` task. The
signing metadata and the GitHub Secrets mapping are documented in
[scripts/SIGNING.md](scripts/SIGNING.md).

### Repository layout

```
├── app/                  main application module
├── lyrico-audiotag/      TagLib-backed audio tag read/write module
├── ffmpeg-decoder/       FFmpeg JNI bridge (decoding and audio processing)
├── core-audio-focus/     audio focus module
├── core-density-adapter/ screen density adaptation module
├── scripts/ci/           CI staging script
├── tools/                license and native-library checks, settings search index generator
└── .github/workflows/    release pipeline
```

Native libraries (Oboe, the FFmpeg JNI bridge, TagLib) ship as prebuilt binaries in the
repository, so the release pipeline needs neither NDK nor CMake. The manifest lives in
[gradle/native-prebuilt.json](gradle/native-prebuilt.json), and
`tools/verify_native_prebuilts.py` checks that those binaries still match the native sources
in the tree.

---

## 🚢 Release process

Pushing a `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml):

1. license provenance and prebuilt native libraries are verified;
2. the signing keystore is restored and its fingerprint checked;
3. a single Gradle invocation produces the `arm64-v8a` and `armeabi-v7a` packages;
4. each package's architecture is confirmed from its internal `lib/<abi>/` directory, so a file
   name can never disagree with its contents;
5. every artifact's certificate fingerprint is verified before the GitHub Release is published.

Pull requests only run a compile check — no packaging, no signing, no publishing.

---

## 🧰 Tech stack

| Area | Choice |
|:--|:--|
| UI | Jetpack Compose 1.12.1 + Miuix 0.9.5-beta04 |
| Playback | AndroidX Media3 1.11.1 |
| Audio output | Oboe 1.11.0 (low latency) + ffmpeg-kit-audio 6.0-2.LTS |
| Tag read/write | TagLib (through the `:lyrico-audiotag` module) |
| Network / images | OkHttp 5.5.0 + Coil 3.6.3 |
| Storage | DataStore Preferences 1.2.1 + dual-channel SAF / direct filesystem access |
| Language | Kotlin 2.4.20 / AGP 9.4.1 / JDK 17 |

---

## 📄 License and credits

- Licensed under the same terms as the upstream project; see [LICENSE](LICENSE).
- Third-party dependency provenance and licenses: [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

RoadTune builds on open-source projects including Miuix, Media3, FFmpeg, TagLib, Coil, OkHttp,
Reorderable and OpenCC4J — thanks to their contributors.

The upstream project Halcyon was created by Kifranei; thanks for the open-source work.

## 📮 Feedback

Please open an issue for bugs and feature requests. For discussions about the upstream project,
see [the upstream repository](https://github.com/Kifranei/Halcyon).
