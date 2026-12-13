# K.Stickers · صانع الستيكرات الصوتية

Apps that make **WhatsApp stickers with sound**: pick a video, cut up to 10 seconds, keep its sound, and send the pack to WhatsApp. Everything runs on the phone, with no server, no account and no tracking. The interface is **Arabic by default**, with English as a setting (and a language popup on first launch).

WhatsApp supports sounds in third-party sticker packs from Android **2.26.48.10** and iOS **2.26.48.23**. These apps build the packs the official way, with our own code, written from WhatsApp's [sticker documentation](https://github.com/WhatsApp/stickers).

**English**

![Android screens in English: home, pack, video editor, settings](docs/screenshots/overview-en.png)

**العربية**

![Android screens in Arabic: home, pack, video editor, settings](docs/screenshots/overview-ar.png)

<sub>Screenshots use computer-generated demo clips and tones, not real videos. Left to right: pack list, a pack with sound stickers, the video cutter, settings.</sub>

| Folder | App | Status |
| --- | --- | --- |
| [`android/`](android) | Kotlin, Jetpack Compose | Works on a real phone: video stickers, sound, add to WhatsApp, update a pack |
| [`ios/`](ios) | Swift, SwiftUI (iOS 17+) | Runs on a real iPhone; sounds need WhatsApp 2.26.48.23 or newer on the phone |

> A pack added from an Android app lives only in the WhatsApp on that Android phone, so it cannot be sent from an iPhone. Use the iOS app to add packs to an iPhone's WhatsApp.

## Features

- **Video stickers:** pick a video, drag two handles to cut it (WhatsApp allows 10 s), and get an animated WebP under 500 KB. The app lowers quality and frame rate on its own until it fits.
- **Live preview:** the cut plays as a real looping video with its sound before you save.
- **Sound from the video:** cut to the same part, loudness evened out, encoded as mono 48 kHz **Opus**. Every sound is checked the way WhatsApp checks it before sending, because one bad sound makes WhatsApp reject the whole pack.
- **Keep or replace the sound:** keep the video's sound, record a new one (Android), or pick an audio file (iOS).
- **Still stickers:** a photo fitted to 512×512 WebP under 100 KB, with an optional sound.
- **Packs:** 3 to 30 stickers per pack, up to 3 emojis per sticker, add more later and press **Update in WhatsApp**.
- **Arabic and English:** right-to-left layout, language setting, and the app name follows the phone language (صانع الستيكرات الصوتية / K.Stickers).
- **Tap to hear:** tap a sticker in the app to see it move and hear its sound together.

## How it works

1. **Cut:** the video is decoded, the chosen range becomes frames (10 per second) and PCM audio.
2. **Encode:** frames become lossy WebP and are packed into one animated WebP; audio becomes Ogg Opus. Sizes are checked against WhatsApp's limits.
3. **Hand over:** the pack goes to WhatsApp through its official contract.

| Part | Android | iOS |
| --- | --- | --- |
| Hand the pack to WhatsApp | content provider (`provider/`) | pasteboard + `whatsapp://stickerPack` (`Data/WhatsApp.swift`) |
| Ogg Opus writer and checker (RFC 7845) | `audio/OggOpus.kt` | `Media/OggOpus.swift` |
| Opus encoder | `MediaCodec` | AudioToolbox |
| Animated WebP | own muxer over Android's still encoder (`video/`) | libwebp (`Media/WebP.swift`) |
| UI | Compose, "Midnight Ember" theme | SwiftUI, same theme |

## WhatsApp limits the apps respect

| Item | Limit |
| --- | --- |
| Sticker image | 512×512 WebP |
| Static sticker | up to 100 KB |
| Animated sticker | up to 500 KB, frames of at least 8 ms, up to 10 s |
| Sound | Ogg Opus or M4A (AAC), up to 10 s and 1 MB, mono recommended |
| Tray icon | 96×96 PNG, up to 50 KB |
| Pack | 3 to 30 stickers, all still or all animated |
| Emojis | 1 to 3 per sticker |
| WhatsApp version for sound | Android 2.26.48.10+, iOS 2.26.48.23+ |

## Requirements

- **Android:** Android 10 (API 29) or newer, WhatsApp (or WhatsApp Business) installed.
- **iOS:** iOS 17 or newer, WhatsApp installed.
- **To build:** Android Studio / JDK 17+ for Android; Xcode 16+ and [XcodeGen](https://github.com/yonaskolb/XcodeGen) for iOS.

## Build

```
# Android
cd android
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:assembleRelease        # signed release APK (see below)

# iOS
cd ios
cp Signing.example.xcconfig Signing.local.xcconfig   # put your Apple team id in it
xcodegen generate                                    # makes SoundStickers.xcodeproj
open SoundStickers.xcodeproj                         # run on your iPhone
```

**Release signing (Android).** The release build reads `~/Documents/sound-stickers-keystore/keystore.properties` (outside the repo) with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Create your own key with `keytool -genkeypair`. Without that file, `assembleRelease` is not signed.

**iOS signing.** Your Apple team id stays in `ios/Signing.local.xcconfig`, which is git-ignored. A free Apple developer profile allows only 3 apps on a device at once.

## Project layout

```
android/        Kotlin app (package io.github.khaled97sh.soundstickers)
  app/src/main/java/.../audio/      Ogg Opus writer, PCM tools, codec, mic
  app/src/main/java/.../video/      frame extraction, animated WebP muxer
  app/src/main/java/.../provider/   WhatsApp content provider
  app/src/main/java/.../ui/         Compose screens and theme
ios/            Swift app (XcodeGen project.yml, no committed .xcodeproj)
  SoundStickers/Media/              WebP, Opus, Ogg writer, video and audio tools
  SoundStickers/Views/              SwiftUI screens
tools/          make_icon.py (app icon generator)
docs/           design notes and screenshots
```

## Privacy

Videos, sounds and packs stay on your phone. The apps have no network code and no analytics. The only permission is the microphone on Android, used only when you record a sound.

## Troubleshooting

- **"Sticker no longer available" on an iPhone:** the pack was added from an Android phone. Add it with the iOS app instead.
- **Stickers arrive without sound on iOS:** update WhatsApp to 2.26.48.23 or newer, then add the pack again.
- **WhatsApp rejects the pack:** one invalid sticker or sound makes WhatsApp refuse the whole pack. Check the sound is under 10 s and 1 MB and the pack has 3 or more stickers.
- **Add button says "Update in WhatsApp":** that is normal after the pack was added once; press it to send new stickers.

## Developer

**Khaled Shoushara** · [k.shoushara@gmail.com](mailto:k.shoushara@gmail.com)

## License

MIT
