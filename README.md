# Max Player

An open-source, ad-free Android video and music player built with **Kotlin**, **Jetpack Compose**, **AndroidX Media3**, and **NextLib (FFmpeg + dav1d + libass)**.

## Download Latest APK

Replace `<YOUR_GITHUB_USERNAME>` below with your GitHub username so users can download the latest compiled APKs in one click:

[![Download Latest Release](https://img.shields.io/github/v/release/<YOUR_GITHUB_USERNAME>/MaxPlayer?style=for-the-badge&color=1DB954&label=Download%20Max%20Player%20APK)](https://github.com/<YOUR_GITHUB_USERNAME>/MaxPlayer/releases/latest)

### Which APK should you install?
| APK Variant | Best For |
| :--- | :--- |
| `MaxPlayer-v*-arm64-v8a.apk` | Most modern Android smartphones (recommended, smallest size) |
| `MaxPlayer-v*-armeabi-v7a.apk` | Older 32-bit Android devices |
| `MaxPlayer-v*-x86_64.apk` | x86_64 tablets, Chromebooks, and emulators |
| `MaxPlayer-v*-universal.apk` | Universal build that works on any Android device |

## Key Features
- **Zero Ads & Open Source:** Clean Material 3 dark, AMOLED black, and light themes.
- **Fixes Stuck / Frozen Videos:** Powered by Media3 + NextLib FFmpeg/dav1d decoders with automatic `HW+ -> SW (FFmpeg)` recovery on decoder errors or severe frame drops.
- **Fixes Audio Ahead of Video (A/V Desync):** Built-in real-time **Audio Sync Offset (-2000 ms to +2000 ms)** and 1-tap clock re-sync.
- **Unbreakable Player Controls:** Decoupled Jetpack Compose overlay isolated from the video surface so corrupted streams never freeze or hide controls.
- **Full Media Library:** Video folders, All Videos, Recent, Network Streams, Music (Songs / Folders / Albums / Artists + mini player), Favorites, and custom Playlists.
- **Pro Playback Controls:** Swipe gestures (brightness, volume, seek), double-tap seek, long-press 2x speed with haptics, Night Mode, A-B Repeat, Picture-in-Picture (Pop-up Play), 5-band Equalizer, Mirror/Flip, Background Play, Screenshot capture, Lock screen, Aspect Ratio switcher, and Audio/Subtitle track selection (including ASS/SSA via `libass`).

## How to Build & Publish Automatically on GitHub
1. Create a new GitHub repository named `MaxPlayer`.
2. Push this project to `main`:
   ```bash
   git init
   git add .
   git commit -m "Initial commit: Max Player"
   git branch -M main
   git remote add origin https://github.com/<YOUR_GITHUB_USERNAME>/MaxPlayer.git
   git push -u origin main
   ```
3. Trigger an automatic multi-APK release:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   GitHub Actions will compile all 4 APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `universal`) plus `SHA256SUMS.txt` and publish them automatically on your **Releases** page.

### Optional: Permanent Release Signing Key
For permanent updates (so Android allows upgrading over older installs), generate a keystore once and add these 4 secrets under **Settings -> Secrets and variables -> Actions**:
- `KEYSTORE_BASE64`: Base64-encoded `.keystore` file
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Key alias
- `KEY_PASSWORD`: Key password
