# Max Player

<p align="center">
  <strong>Open-source, ad-free Android video &amp; music player built with Media3 + NextLib (FFmpeg, dav1d &amp; libass).</strong>
</p>

<p align="center">
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/ci.yml"><img src="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/ci.yml/badge.svg" alt="Android CI" /></a>
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/release.yml"><img src="https://github.com/vinayA5-nabhas/MaxPlayer/actions/workflows/release.yml/badge.svg" alt="Release APKs" /></a>
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/releases/latest"><img src="https://img.shields.io/github/v/release/vinayA5-nabhas/MaxPlayer?color=1DB954&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/releases"><img src="https://img.shields.io/github/downloads/vinayA5-nabhas/MaxPlayer/total?color=1DB954&label=Downloads" alt="Downloads" /></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="GPL-3.0" />
</p>

<p align="center">
  <a href="https://github.com/vinayA5-nabhas/MaxPlayer/releases/latest">
    <img src="https://img.shields.io/github/v/release/vinayA5-nabhas/MaxPlayer?style=for-the-badge&color=1DB954&label=Download%20Max%20Player%20APK" alt="Download Max Player APK" />
  </a>
</p>

> **APK Variants:** Pick **`arm64-v8a`** for most modern Android phones, **`armeabi-v7a`** for older 32-bit devices, **`x86_64`** for tablets/emulators, or **`universal`** if unsure. Checksums are included in `SHA256SUMS.txt`.

## Features

- **Reliable Playback:** Media3 + NextLib (`FFmpeg`, `dav1d`, `libass`) with automatic `HW+ → SW` fallback on decoder errors or heavy frame drops, plus live **A/V Sync (`±2000 ms`)** and clock re-sync.
- **Smart Gestures & Lock:** Swipe left for brightness, right for volume, horizontal to seek, **double-tap left/right to rewind/forward** when unlocked, YouTube-style **long-press 2x speed**, **double-tap to play/pause when locked**, and an **auto-hiding lock button** that reappears on single tap.
- **Subtitles & Audio:** Viewport-bound subtitles that never clip across aspect ratios (`Fit` / `Crop` / `Stretch`), external `.srt`/`.ass`/`.vtt` loader, custom styling, 38+ General/Audio/Subtitle languages with smart default fallback.
- **Pro Tools:** Locked horizontal/vertical orientation memory, resume prompt with *Remember my choice*, PiP (Auto Miniplayer), Background Play, Night Mode, A-B Repeat, Mirror, Full 5-Band Equalizer (On/Off, Presets, Reverb, Bass Boost, Virtualizer), PiP Play/Pause & Auto-Pause on close, Sleep Timer, Queue Drawer, and Screenshot capture.
- **Full Media Library:** Instant cached launch with splash animation & silent background full-storage scan (`All files access`), pull-to-refresh, smart non-black video thumbnails, 48-hour `NEW` badge (cleared on playback), Directories, Direct Downloader, Network Streams, Music player, Playlists, and PIN-protected Privacy Vault.

## Release Build

Push a version tag (`git tag v1.x.x && git push origin v1.x.x`) to automatically compile, sign, and publish all 4 APKs via GitHub Actions. Set `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in **Settings → Secrets → Actions** for seamless in-place updates.

Licensed under **GPL-3.0**.
