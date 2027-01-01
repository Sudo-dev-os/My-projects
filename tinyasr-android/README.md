# TinyASR Android

On-device multilingual speech recognition app for Android powered by Telegram's zero-dependency Rust [TinyASR](https://github.com/dkaraush/tinyasr) engine, featuring a modern **Liquid Glass UI**.

## Features
- **Real-time live transcription** — streaming greedy partials + full-context `beam=4` commits + End-of-Turn (EOU) indicator + automatic paragraphing (`tinypar`)
- **Video Studio** — CameraX video recording with floating live glass captions
- **Audio & video file import** — local decoding (MP3, WAV, M4A, OGG, FLAC, MP4, MKV, MOV, WebM) + Android Share Intent support
- **Context biasing** — boost domain names, brands, and technical terms
- **Auto language detection** — `tinylid` + Silero VAD speech filtering
- **Transcript Library** — searchable history, word-tap karaoke playback seek (Media3), and `.txt` / `.srt` / `.vtt` / `.json` export
- **Model Manager** — 35 quantized INT4 packs covering 75 languages (~34 MB each) + local `.tzf`/`.tzf.gz` import

## Native Engine
The prebuilt `arm64-v8a` library (`app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so`, 16 KB page-aligned) is included.
To rebuild from source:
```bash
git clone --depth 1 https://github.com/dkaraush/tinyasr.git native/tinyasr
rustup target add aarch64-linux-android
./native/build_android.sh
```

## Build & Install
```bash
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
