# Sound Stickers

An Android app that makes **WhatsApp stickers with sound** (ملصقات بصوت). Pick a picture, record or cut a sound, and send the pack to WhatsApp, all on the phone, with no server and no account.

WhatsApp now supports sounds in third-party sticker packs, but not every user can make them yet. This app builds the packs the official way.

## What it does

- Make a sticker from a **photo** or from **text / emoji**, fitted to 512×512 and saved as WebP under 100 KB.
- Add a sound by **recording** (up to 10 s) or by **picking any audio or video file**, then drag two handles to choose the part you want and preview it.
- Evens out the loudness, adds a tiny fade, and encodes **mono 48 kHz Opus** with the phone's own encoder.
- Checks every sound the way WhatsApp does **before** sending, because one bad sound makes WhatsApp reject the whole pack.
- "Add to WhatsApp" (WhatsApp and WhatsApp Business), and asks WhatsApp whether the pack is already there.
- English and Arabic interface.

## How it works

Everything is our own code, written from WhatsApp's [official sticker documentation](https://github.com/WhatsApp/stickers):

| Part | File |
| --- | --- |
| WhatsApp content provider (metadata, stickers, sound column, asset files) | `provider/StickerProvider.kt` |
| Add-pack intent, "already added?" check, version check | `provider/WhatsApp.kt` |
| Ogg Opus file writer and validator (RFC 7845, page CRC, duration) | `audio/OggOpus.kt` |
| Trim, resample, loudness, fade | `audio/Pcm.kt` |
| Decode any file, encode Opus with `MediaCodec` | `audio/AudioCodec.kt` |
| Image fitting, WebP size loop, tray icon | `image/StickerImage.kt` |

Sound rules (from WhatsApp): `.opus` (Ogg Opus) or `.m4a`, up to 10 s and 1 MB, mono recommended. Android needs WhatsApp **2.26.48.10** or newer; older versions add the pack without sounds. This app needs Android 10+ (it uses the built-in Opus encoder).

## Build

```
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

The release build is signed from a keystore kept **outside** the repo (`~/Documents/sound-stickers-keystore/keystore.properties`); without it the release APK is unsigned.

## Status

Early version (0.1.0). Unit tests cover the Ogg Opus writer and validator, sound processing, pack storage and version comparison, and `ffprobe` reads the files we write. iOS is not started.

## License

MIT
