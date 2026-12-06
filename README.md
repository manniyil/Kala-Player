<p align="center">
  <img src="docs/icon.png" width="128" alt="Kala Player icon">
</p>

<h1 align="center">Kala Player</h1>
<img width="2172" height="724" alt="banner" src="https://github.com/user-attachments/assets/58212be7-dad1-4b98-a5fe-319b824e4a17" />

<p align="center">
  A free, offline video player for Android with a clean, gesture-based interface.<br>
  No ads. No account. No internet permission.
</p>

<p align="center">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="ABI arm64-v8a" src="https://img.shields.io/badge/ABI-arm64--v8a-blue">
  <img alt="Offline" src="https://img.shields.io/badge/network-none-success">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Compose%20%2B%20Media3-7F52FF?logo=kotlin&logoColor=white">
  <img alt="License MIT" src="https://img.shields.io/badge/license-MIT-lightgrey">
</p>

---

## Why Kala Player

It plays the videos already on your phone, fast, with controls that stay out of the way. Tap to show or hide them, double-tap to seek, and everything works with no sign-in and no network.

Current version: **3.2** (package `dev.kala.player`)

## Screenshots

> Add your own screenshots to `screenshots/` and replace this note.

| Library | Player |
|---|---|
| ![Library](screenshots/library.png) | ![Player](screenshots/player.png) |

## Features

| Area | What you get |
|---|---|
| Library | Folder view, video list, favourites, queue, default sort, rescan |
| Player | Tap to show or hide controls, double-tap seek zones, lock screen, auto-rotate, aspect ratio, playback speed, picture in picture, screenshot to `Pictures/Kala Player` |
| Resume | Continue where you stopped, per video |
| Subtitles | Load external `.srt`, `.vtt`, `.ass`, `.ssa` and `.ttml` files, delay and sync, style options |
| Audio | Audio track picker, hardware or software decoder, stereo and swap-channel modes, audio-only mode, **Sound Enhance** on or off |
| Video | **Enhance** on or off preset, night mode on or off |
| Tools | Sleep timer, A-B repeat, video info |
| Formats | Platform decoders first. AC3, E-AC3 and DTS fall back to a bundled FFmpeg decoder when the phone cannot decode them |

## Install

1. Download the APK from [Releases](../../releases).
2. Allow "Install unknown apps" for your browser or file manager, then open the APK.
3. Open Kala Player, grant video access, and pick your folders.

Requires Android 8.0 (API 26) or newer on a 64-bit ARM (arm64-v8a) phone.

Check the download: compare `sha256sum <apk file>` with the SHA-256 listed in the release notes.

## Privacy

Kala Player is offline by design.

- The app declares **no `INTERNET` permission**, so Android does not let it connect to the network.
- No accounts, no ads, no analytics, no trackers.
- It reads only the videos you allow it to see. Favourites, queue and resume points stay in the app's own storage on your phone.

## Limits

- No Dolby Atmos or HDR processing. The app does not label anything as Dolby, Atmos or HDR.
- TrueHD is not decoded. The app shows a message instead.
- Built for 64-bit ARM phones only. 32-bit-only phones and x86 devices are not supported.
- Phone-first, touch-only interface. Tablets install but are not tuned. Android TV is not supported.
- Tested with unit tests. Behaviour on every phone brand is not guaranteed, please open an issue.

## Build from source

Requirements: JDK 17, Gradle 8.9, Android SDK platform 34 with build-tools 34.0.0.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk

gradle testDebugUnitTest      # unit tests
gradle assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

**Signing (optional).** Without a keystore the release build is unsigned. To sign, copy `keystore.properties.example` to `keystore.properties`, point it at your own keystore and set the passwords. The file is git-ignored, never commit it. Use the same keystore for every release, or Android will refuse to install updates over older versions.

### Native FFmpeg decoder

`app/src/main/jniLibs/arm64-v8a/libffmpegJNI.so` is prebuilt and committed, so a normal build works as is. It contains FFmpeg 6.0 built with only the AC3, E-AC3 and DTS decoders, using the Media3 1.4.1 FFmpeg extension JNI code. To rebuild it you need Android NDK r26b, FFmpeg 6.0 and the Media3 1.4.1 sources (`libraries/decoder_ffmpeg/src/main/jni`), configured with:

```bash
./configure --libdir=android-libs/arm64-v8a --arch=aarch64 --cpu=armv8-a \
  --cross-prefix=<ndk>/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26- \
  --target-os=android --enable-static --disable-shared --disable-doc \
  --disable-programs --disable-everything --disable-avdevice --disable-avformat \
  --disable-swscale --disable-postproc --disable-avfilter --disable-symver \
  --enable-swresample --extra-ldexeflags=-pie --disable-v4l2-m2m --disable-vulkan \
  --enable-decoder=ac3 --enable-decoder=eac3 --enable-decoder=dca
make -j2 && make install-libs
```

Also set `--nm`, `--ar`, `--ranlib` and `--strip` to the NDK `llvm-*` tools, then build the Media3 JNI library against it.

## Credits

Kala Player stands on open-source work:

- [AndroidX Media3](https://github.com/androidx/media) (Apache License 2.0). `app/src/main/java/androidx/media3/decoder/ffmpeg` holds the Media3 FFmpeg extension classes.
- [FFmpeg](https://ffmpeg.org) 6.0 (LGPL 2.1 or later), as a native library compiled without GPL components. The unmodified source is available from ffmpeg.org.
- Jetpack Compose, Room, DataStore and AndroidX (Apache License 2.0).

## License

MIT, see [LICENSE](LICENSE). Third-party components keep their own licenses, listed above.
