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

## ✨ Introduction

**RoadTune** is a local music player for **automotive head units running Android 9.0 (API 28) or
newer**, built with **Jetpack Compose + Miuix + AndroidX Media3**.

It brings the core phone-player experience to the car: a local library with USB flash-drive
dual-channel scanning, word-by-word lyrics, eight player layouts, a built-in equalizer with
spatial effects, and a navigation and settings system re-laid out for large car screens. The app
ships Simplified Chinese only; the interface language is fixed to Simplified Chinese.

---

## 📐 Display profiles

The app targets head units, not phones. There are exactly two profiles, switchable under
**Settings → Appearance & Home → Screen display & fonts**.

| Profile | Layout |
|:--|:--|
| Car (portrait) | Large-screen phone-style layout with a bottom bar of large buttons |
| Car (landscape) | Left navigation rail, no bottom bar; lists and the player page re-flow for wide screens |

Car-specific handling:

- **USB flash-drive music** — `UsbMountWatcher` watches mount/unmount broadcasts and volume
  fingerprints, so a freshly inserted drive is rescanned without restarting the app.
- **Two-stage scanning** — Stage 1 does a zero-overhead shallow scan that surfaces songs and
  covers within seconds; Stage 2 fills in deep tags concurrently in the background.
- **Large-screen typography** — list end padding, the index bar hugging the left edge and the
  scroll grip hugging the right edge are all retuned for in-car viewing distance.
- **Display tuning** — scaling, cover size, edge margins and fullscreen policy live on their own
  settings page.
- **Customizable navigation** — bottom-bar entries, the startup destination and the bar style
  are configurable; items support drag-to-reorder and hiding.

---

## 🎼 Library module

The library keeps **local** sources only: system media-store scanning, custom folder scanning and
direct USB reads, with SAF and direct filesystem access running as parallel channels so either
can cover for the other.

- Browse by album, artist, folder, genre, year, composer and lyricist.
- Two-stage scanning: Stage 1 surfaces songs and covers in seconds, Stage 2 completes deep tags
  concurrently in the background.
- Full-tag search is optional: switch it on to search composing, lyric writing, comments,
  aliases and custom tags; off means the faster basic scan.
- List and multi-column cover-grid layouts, switchable with a two-finger gesture while keeping
  your place; the side index bar can be dragged.
- Album recognition considers both album name and album artist, so identically named albums by
  different artists never merge.
- Artist separators are configurable (`/`, `;`, `&`, …) to split and aggregate collaboration tracks.
- Library analytics cover format, quality, sample rate and bit depth; results are cached and
  pre-warmed after a scan.
- Recent-playback history stays entirely on the device.

## 📋 Playlists and favourites module

- Local playlists, the favourites (heart) playlist and a five-star-song playlist.
- Playlist import and export for migrating from other apps.
- Playlists and folder playlists can each show a star filter and a heart filter; the library
  supports the same two filters.
- Playlists support drag-to-reorder and batch operations.
- Desktop shortcuts are customizable, including dynamic shortcuts.

## 🎵 Player page module

The player page offers **eight layouts**: RoadTune, Apple Music, immersive lyrics, vinyl
turntable, fan cards, film strip, radio wave and editorial — plus "wide adaptive" and
"CoverFlow" for landscape.

- On the non-immersive page the song title can sit above or below the cover; non-square covers
  get rounded corners that follow the actual image bounds.
- Dynamic video covers: local videos can be matched per song, per album or as a global fallback.
- Artist covers support multi-image rotation and MP4/MKV/WebM/MOV video backgrounds; when both
  images and videos exist, video wins.
- Long-pressing an artist cover opens a full-screen gallery: page through the covers, save or
  share from the bottom bar, and pick from a 3-column thumbnail drawer.
- Static covers are matched by priority: custom assets, exclusive/shared album artists, then
  exclusive/shared song artists.
- Hi-Res / MQ tracks can show a badge on the cover.
- The progress bar can show the quality tag and audio info, and can be tapped to seek.
- The immersive page can switch to a 1:1 square cover.

## 🎤 Lyrics module

- Word-by-word and letter-by-letter rendering, with ELRC and TTML parsing.
- Lyrics come from embedded tags and local lyric files.
- Feathered word rise, spring-based line wrapping and smooth reflow; the immersive lyrics page
  and the non-immersive player page share the same transition.
- A dedicated lyrics settings page: display, source priority, styling, word highlighting and
  opacity.
- A dedicated lyric timing editor: align lyrics to playback progress line by line and write the
  result back into the file's embedded LRC.
- Per-line blur, in-line opacity and focused-line positioning are all adjustable.

## 🎚 Audio and effects module

A complete audio processing chain, computed locally in real time with no network involved:

- **Equalizer**: 10-band EQ, master gain, parametric EQ.
- **Dynamics**: compressor, dynamic EQ, Moog ladder filter, peak limiter.
- **Spatial and stereo**: stereo widening, 360° surround and panorama, headphone crossfeed.
- **Loudness and tone**: loudness balancing, tone shaping, reverb, mono bass enhancement and
  speaker optimization.
- System spatial audio and the 360° surround effect coordinate with each other so they are never
  applied on top of each other.
- Low-latency Oboe audio output with ReplayGain and crossfading.
- DLNA casting to devices on the local network.

## ⭐ Ratings and tags module

- Ratings are written into the file's ID3 tags (`RATING` frame), so they survive a device change
  or a reinstall.
- `RATING`, `POPM` and `RATE` tags are all read back, so ratings written by other players show up.
- The library and playlist pages can filter by hearted songs, unrated, all ratings, or each
  individual star from 1 to 5, and stars can be combined with the heart filter.
- Hearts and the five-star playlist stay in sync: hearting a song in the player files it under
  favourites.
- A dedicated tag editor for embedded and custom tag fields.

## 🎨 Covers module

- Artist images can be downloaded automatically, with configurable sources and priority, all
  governed by the network-download switch.
- The artist cover folder is customizable and the save location can be chosen.
- Dynamic covers: video and image backgrounds, cover rotation.
- Cover saving supports batch operations and gallery selection.

## 📊 Statistics and history module

- Library analytics: format / quality / sample rate / bit-depth distribution; long-pressing a
  chart entry lists the matching songs.
- Recent-playback history, browsable by song, album and artist.
- The playback threshold and duration required for a play count are configurable.
- Playback history statistics can be imported and exported in several formats, interoperating

## 💾 Data and backup module

- Full in-app backup and restore of settings, playlists, playback history and statistics.
- WebDAV backup plus a scheduled auto-backup job.
- Playlist import and export.
- Maintenance tools: log viewer, performance diagnostics, cache cleanup.

## 🧩 Launcher and integration module

- Two home-screen widgets (compact and expanded) let you control playback and see progress and
  cover art straight from the launcher.
- In-app desktop shortcuts point at the library, playlists, search and other entries.
- The spectrum visualizer is a standalone screen.
- Audio files sent from other apps (share or open) are picked up and played directly.

---

## ⚙️ Settings

| Group | Contents |
|:--|:--|
| Appearance & Home | Theme and interface, screen display and fonts, bottom-bar entries and style, home customization |
| Lyrics | Lyric display, lyric source, lyric styling, word highlighting, timing editor |
| Music & Playback | Audio output, playback modes, equalizer and effects, casting |
| Library & Scanning | Scan folders, tag and matching rules, album merge strategy, full-tag search |
| Covers | Artist image download, cover folder, dynamic covers |
| App Data | Backup and restore of settings, playlists, history and statistics, maintenance and logs, UI performance diagnostics |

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

### Common commands

```bash
./gradlew :app:compileReleaseKotlin      # fast compile check
./gradlew :app:assembleRelease          # produce release APKs
```

By default only the two ARM ABIs a head unit needs are built (`arm64-v8a` and `armeabi-v7a`);
the artifacts land in `app/build/outputs/apk/release/`, each about 23 MB.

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

### Module layout

| Module | Responsibility |
|:--|:--|
| `:app` | Main application: UI, playback, scanning, business logic |
| `:lyrico-audiotag` | TagLib-backed audio tag read/write |
| `:ffmpeg-decoder` | FFmpeg JNI bridge: decoding and audio processing |
| `:core-audio-focus` | Audio focus handling |
| `:core-density-adapter` | Screen density and size adaptation |

Native libraries (Oboe, the FFmpeg JNI bridge, TagLib) ship as prebuilt binaries in the
repository, so the release pipeline needs neither NDK nor CMake. The manifest lives in
[gradle/native-prebuilt.json](gradle/native-prebuilt.json), and
`tools/verify_native_prebuilts.py` checks that those binaries still match the native sources in
the tree.

---

## 🚢 Release process

Pushing a `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml):

1. license provenance and prebuilt native libraries are verified;
2. the signing keystore is restored and its fingerprint checked;
3. a single Gradle invocation produces the `arm64-v8a` and `armeabi-v7a` packages;
4. each package's architecture is confirmed from its internal `lib/<abi>/` directory, so a file
   name can never disagree with its contents;
5. every artifact's certificate fingerprint is verified before the GitHub Release is published.

Release assets are named `RoadTune-<version>-<abi>.apk`. Pull requests only run a compile check —
no packaging, no signing, no publishing.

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

- License terms: [LICENSE](LICENSE).
- Third-party dependency provenance and licenses: [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

RoadTune builds on open-source projects including Miuix, Media3, FFmpeg, TagLib, Coil, OkHttp,
Reorderable and OpenCC4J — thanks to their contributors.

## 📮 Feedback

Please open an issue for bugs and feature requests.
