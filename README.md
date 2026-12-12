# Sound Stickers · ملصقات بصوت

Apps that make **WhatsApp stickers with sound**: cut a video (up to 10 seconds), keep its sound, and send the pack to WhatsApp. Everything runs on the phone, with no server and no account. The interface is **Arabic by default**, with English as a setting (and a language popup on first launch).

WhatsApp supports sounds in third-party sticker packs from Android 2.26.48.10 and iOS 2.26.48.23. These apps build the packs the official way, with our own code, written from WhatsApp's [sticker documentation](https://github.com/WhatsApp/stickers).

| Folder | App | Status |
| --- | --- | --- |
| [`android/`](android) | Kotlin, Jetpack Compose | Works on a real phone: video stickers, sound, add to WhatsApp |
| [`ios/`](ios) | Swift, SwiftUI | Builds; not yet run on a device |

> A pack added from an Android app lives only in the WhatsApp on that Android phone, so it cannot be sent from an iPhone. Use the iOS app to add packs to an iPhone's WhatsApp.

## What they do

- **Video stickers:** pick a video, drag two handles to cut it (WhatsApp allows 10 s), and get an animated WebP under 500 KB. The app lowers quality and frame rate on its own until it fits.
- **Sound from the video:** cut to the same part, loudness evened out, encoded as mono 48 kHz **Opus**. Every sound is checked the way WhatsApp checks it before sending, because one bad sound makes WhatsApp reject the whole pack.
- **Still stickers:** a photo or outlined text/emoji, fitted to 512×512 WebP under 100 KB, with an optional sound.
- Tap a sticker in the app to see it move and hear its sound together.

## How it works

| Part | Android | iOS |
| --- | --- | --- |
| Hand the pack to WhatsApp | content provider (`provider/`) | pasteboard + `whatsapp://stickerPack` (`Data/WhatsApp.swift`) |
| Ogg Opus writer and checker (RFC 7845) | `audio/OggOpus.kt` | `Media/OggOpus.swift` |
| Opus encoder | `MediaCodec` | AudioToolbox |
| Animated WebP | own muxer over Android's still encoder (`video/`) | libwebp (`Media/WebP.swift`) |

Sound rules (WhatsApp): Ogg Opus or M4A, up to 10 s and 1 MB. Animated stickers: 512×512, up to 500 KB, frames of at least 8 ms, up to 10 s. A pack is all still or all animated, 3 to 30 stickers.

## Build

```
cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest

cd ios
cp Signing.example.xcconfig Signing.local.xcconfig   # put your Apple team id in it
xcodegen generate                                    # makes SoundStickers.xcodeproj
open SoundStickers.xcodeproj
```

The Android release build is signed from a keystore kept **outside** the repo. Your Apple team id stays in `Signing.local.xcconfig`, which is not committed.

## License

MIT
