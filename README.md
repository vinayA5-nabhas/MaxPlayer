# Max Player

<p align="center">
  <strong>An open-source, ad-free Android video &amp; music player powered by AndroidX Media3 + NextLib (FFmpeg, dav1d &amp; libass).</strong>
</p>

<p align="center">
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/ci.yml">
    <img src="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/ci.yml/badge.svg" alt="Android CI" />
  </a>
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/release.yml">
    <img src="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/release.yml/badge.svg" alt="Build & Release APKs" />
  </a>
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/releases/latest">
    <img src="https://img.shields.io/github/v/release/vinayA5-nabhas/MaxPlayer?color=1DB954&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/releases">
    <img src="https://img.shields.io/github/downloads/vinayA5-nabhas/MaxPlayer/total?color=1DB954&label=Downloads" alt="Total Downloads" />
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84?logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.1" />
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="License GPL-3.0" />
</p>

---

## Download Latest APK

<p align="center">
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/releases/latest">
    <img src="https://img.shields.io/github/v/release/vinayA5-nabhas/MaxPlayer?style=for-the-badge&color=1DB954&label=Download%20Max%20Player%20APK" alt="Download Max Player APK" />
  </a>
</p>

Every tagged release (`v*`) is automatically compiled and published by GitHub Actions with split architecture APKs and SHA-256 checksums:

| APK File | Recommended For |
| :--- | :--- |
| `MaxPlayer-v*-arm64-v8a.apk` | Most modern Android phones (smallest download, recommended) |
| `MaxPlayer-v*-armeabi-v7a.apk` | Older 32-bit Android devices |
| `MaxPlayer-v*-x86_64.apk` | x86_64 Android tablets, Chromebooks, and emulators |
| `MaxPlayer-v*-universal.apk` | Works on all Android devices if unsure |
| `SHA256SUMS.txt` | Cryptographic checksums to verify APK authenticity |

---

## Playback Reliability Fixes

Max Player is engineered to solve common playback failures found in stock Android players:

1. **No Stuck / Frozen Videos:** Bundles **AndroidX Media3** + **NextLib** (FFmpeg software decoders for H.264, 10-bit HEVC, VP9, AC3, EAC3, DTS, TrueHD + `dav1d` for AV1). Supports live `HW+` / `HW` / `SW (FFmpeg)` switching and automatically switches to software decoding if the hardware codec errors out or drops frames heavily.
2. **Fixes Audio Ahead of Video (A/V Desync):** Built-in live **Audio / Video Sync (`-2000 ms` to `+2000 ms`)** clock adjustment plus a 1-tap **Re-Sync Clock** action inside the player.
3. **Unbreakable Player Controls:** Video renders in an isolated surface while all buttons, seekbars, and dialogs live in an independent Jetpack Compose overlay so malformed files never hide or freeze controls.

---

## Features & Milestones

### Milestone 1 — Core Media Library & Automated CI/CD
- [x] Video Library: Folder view, All Videos, Recent, Storage Directories browser, Search, Sort (Date, Name, Size, Duration), Refresh, and Multi-Select batch actions
- [x] Direct URL Video Downloader (`DownloadManager` to `Movies/MaxPlayer`) & Network Stream player (HTTP / HLS / DASH / MKV)
- [x] Automated GitHub Actions CI (`ci.yml`) and Multi-ABI Release builder (`release.yml`)

### Milestone 2 — Rock-Solid Video Player
- [x] Media3 + NextLib FFmpeg/dav1d/libass engine with automatic `HW+ -> SW` recovery
- [x] Live Audio/Video Sync offset (`-2000 ms` to `+2000 ms`) & Clock Re-Sync
- [x] Multi-audio track selector, embedded subtitle selector, and External Subtitle file picker (`.srt`, `.ass`, `.vtt`)
- [x] Subtitle customization (font size, text color, background opacity, remember across videos)
- [x] Swipe gestures (left brightness, right volume, horizontal seek), double-tap seek, and long-press speed boost with haptic feedback
- [x] Resume memory (Ask / Auto-resume / Start over), Auto-play next, Preferred Audio & Subtitle languages

### Milestone 3 — Pro Player Tools
- [x] Night Mode warm dimming filter, A-B Loop Repeat, Mirror/Flip, Screen Rotation lock, Mute, and Playback Speed (`0.5x` – `2.0x`)
- [x] Picture-in-Picture (Pop-up Play & Auto Miniplayer), Background Audio Play, 5-Band Hardware Equalizer, Screenshot capture (`Pictures/MaxPlayer`)
- [x] In-player Queue Drawer, Sleep Timer (15m / 30m / 60m), Media Info inspector, Playback Status Bar (clock + battery %), and Aspect Ratio switcher (Fit / Crop / Stretch)

### Milestone 4 — Music, Playlists, Privacy Vault & Trash
- [x] Music Tab: Songs, Folders, Albums, Artists views + persistent mini audio player + Equalizer shortcut
- [x] Playlists: Default `My Favorites` + custom playlist creation, deletion, and support for both Videos and Songs
- [x] Privacy Vault: SHA-256 PIN-protected private folder to hide and unhide videos
- [x] Trash / Recycle Bin: Soft-delete videos to Trash with one-tap Restore or Empty Trash
- [x] Full Settings: Dark / AMOLED Black / Light themes, Manage Scan List (hide folders), Display, Playback, Controls, Memory, Decoder, Audio, and Subtitle preferences

---

## Building & Publishing Releases

### Trigger a Cloud Release on GitHub
1. Push your code to `main`:
   ```bash
   git init
   git add .
   git commit -m "Release Max Player v1.0.0"
   git branch -M main
   git remote add origin https://github.com/vinayA5-nabhas/MaxPlayer.git
   git push -u origin main
   ```
2. Push a version tag to automatically compile and publish all 4 APKs:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   You can also trigger a release manually from the **Actions -> Build & Release APKs -> Run workflow** button.

### Optional: Permanent Signing Key for Upgrades
By default, GitHub Actions signs builds with a temporary key so your first release works immediately. To let users upgrade future versions without uninstalling, generate a `.keystore` once and add these 4 Repository Secrets under **Settings -> Secrets and variables -> Actions**:
- `KEYSTORE_BASE64` — Base64-encoded keystore file
- `KEYSTORE_PASSWORD` — Keystore password
- `KEY_ALIAS` — Key alias
- `KEY_PASSWORD` — Key password

## License
Distributed under the **GNU General Public License v3.0 (GPL-3.0)** in accordance with NextLib/FFmpeg licensing.
