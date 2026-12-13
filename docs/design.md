# Sound Stickers: design brief

## Brand idea
A sticker that talks. Midnight blue (the night, the phone screen, calm) with one warm voice on top: amber to ember, like a speaker glowing. The logo is a white speech-bubble sticker holding a bold **K** (Khaled), with two sound waves leaving it. Arabic is the default language; the same product on Android and iOS.

## Palette: two candidates, one chosen
The first version (indigo/violet) read as generic purple and the Android dynamic colour rendered muddy green. Two replacements were weighed:

| | A. Midnight Ember (chosen) | B. Emerald Dawn |
| --- | --- | --- |
| Base | midnight blue `#0A1030` / warm cream `#FFF8F0` | off-white `#F4FBF8` / deep teal ink `#062B2B` |
| Accent | amber `#FFB02E` to ember `#FF6B4A` gradient | emerald `#0E9F7A` + amber highlight |
| Why | Blue and orange are complementary, so the accent pops without being loud. Cream (not grey) keeps light mode warm. Strong, clean contrast. Nothing is purple or green. | Fresh and friendly, but green is WhatsApp's colour (our app would look like a clone) and the owner already dislikes green. |

**Chosen: A.** Used identically on both platforms, light and dark, no dynamic colour. Gradients only where they carry meaning: the main action button (amber to ember) and the header (midnight gradient).

### Tokens (hex)
| Token | Light | Dark |
| --- | --- | --- |
| background | `#FFF8F0` | `#0A1030` |
| surface (cards, bars) | `#FFFFFF` | `#131B45` |
| tile (sticker backdrop, chips) | `#FFEBD6` | `#1D2757` |
| primary (links, icons, selection, sliders) | `#14246B` navy | `#FFB84D` amber |
| onPrimary | `#FFFFFF` | `#2A1700` |
| primaryContainer / on | `#E1E7FF` / `#0B1650` | `#26327A` / `#DDE4FF` |
| text / text secondary | `#141330` / `#54526E` | `#F5F3FF` / `#B6BBDD` |
| outline (borders of controls) / hairline | `#7C7A93` / `#E6DDD2` | `#8089C0` / `#2C3768` |
| CTA gradient + ink | `#FFB02E` to `#FF6B4A`, ink `#2A0F00` | same |
| header gradient (white text) | `#101B4D` to `#26409E` | `#0A1030` to `#1B2A78` |
| sound badge / on badge | `#C8341F` / `#FFFFFF` | `#FF8A5C` / `#2A0F00` |
| success / container | `#17734F` / `#DDF3E8` | `#5FD3A5` / `#12382B` |
| warning / container | `#6B4A00` / `#FFF1CC` | `#FFD25E` / `#3F3010` |
| error / container | `#B3261E` / `#FCE4E2` | `#FF8A80` / `#4A1C1A` |

### Contrast (WCAG 2.x, text needs 4.5:1; borders and icons need 3:1)
Light: text on background 17.1, text on surface 18.0, text on tile 15.5, secondary text on background 7.1 / on tile 6.5, onPrimary on navy 14.1, onPrimaryContainer on primaryContainer 13.7, ink on amber 9.9, ink on ember 6.4, onBadge on badge 5.3, success on its container 5.0, error on its container 5.4, warning on its container 7.2, white on header 9.1 to 16.3, control outline on surface 4.2 (non-text, needs 3).
Dark: text on background 17.0, on surface 15.1, on tile 12.9, secondary on background 9.9 / on tile 7.5, amber on background 10.8, onPrimary on amber 10.0, onPrimaryContainer on primaryContainer 9.1, onBadge on badge 7.8, success 7.0, error 6.3, warning 8.9, outline on surface 4.9.
All text pairs pass AA; most pass AAA.

## Typography
System fonts only, nothing bundled, so it works offline and with the phone's own Arabic script (Noto Naskh/Sans Arabic on Android, SF Arabic on iOS), each with real weights. No font licence is needed. Scale (sp/pt): display 32, headline 24/28, title 22/18/16, body 17/15/13, label 16/14/12. Arabic needs air, so line heights are about 1.5x (for example body 17 on 26). Bold only for titles and buttons; secondary text is lighter in colour, not smaller than 13.

## Spacing, shape, elevation
- Spacing scale 4 / 8 / 12 / 16 / 24 / 32 (`Space` in Theme.kt, `Theme.Space` in Theme.swift). Screen padding 16.
- Radii: 12 small, 16 tiles and inputs, 20 cards and buttons, 28 header bottom and sheets.
- Elevation: flat. Cards use a 1 px hairline, not shadow. Only the bottom action bar has a soft shadow (it floats above scrolling content) and the FAB.
- Touch targets: icon buttons 48, buttons 56 (secondary 52), emoji cells 56, cut handles 40 x 14 with a larger hit area.

## Components (both platforms)
BrandMark, gradient header (home) and top bar (other screens: midnight, white title and icons, status bar icons always light), BrandCard, StepCard (numbered, turns into a check), StatusBanner (info / success / warning / error, always icon + text), PrimaryButton (gradient), TonalButton, OutlineButton, DashedAction (first action of a step), SoundBadge, StickerTile, CheckerBox (shows transparency), EmojiPicker (4 x 4), CutRange (two handles, always left to right), LoopPreview (live video), ProgressPanel (percent bar), EmptyIllustration (vector shapes).

## Icon
Concept: white speech-bubble sticker on a midnight gradient, a bold K (the owner's initial, drawn as three round-capped strokes) as the hero, two ember sound waves leaving its open side. No letter other than K, no tiny text, so it stays readable at 29 px.
- iOS: `ios/SoundStickers/Assets.xcassets/AppIcon.appiconset/icon.png`, 1024 x 1024, RGB, no alpha, square corners (iOS rounds it).
- Android adaptive: `android/app/src/main/res/drawable/ic_launcher_bg.xml` (gradient), `ic_launcher_fg.xml` (bubble + K + waves, inside the 66 dp safe zone), `ic_launcher_mono.xml` (outline version for themed icons), wired in `mipmap-anydpi-v26/ic_launcher.xml`. `ic_brand_mark.xml` is the in-app logo; iOS uses `BrandMark.imageset`.
- Everything is generated from one description: `python3 tools/make_icon.py` (needs Pillow).
- iOS launch screen background is the brand colour (`LaunchBackground.colorset`, light and dark); Android window and splash background use `values/colors.xml`.

## UX problems found and what changed
1. **No hierarchy on Pack screen**: two similar buttons. Now one gradient primary action (Add to WhatsApp once 3 stickers exist; Add sticker before that), adding is also a dashed tile in the grid and a top-bar button.
2. **Status told only by coloured text**: now banners with icon + text (need N more, added, old WhatsApp, error).
3. **Empty home was a sentence**: now an illustration, a title, one line, and a clear "New pack" button.
4. **Editor steps were unnumbered cards with numbers inside the strings**: now numbered StepCards that turn into check marks; step 2 is greyed until a video exists.
5. **Video editor showed two still frames**: now a real looping preview of the chosen part, square-cropped like the sticker, with sound following the toggle (start handle jumps to the start, end handle shows the last second). Sound row is one switch with On / Off text.
6. **Cut control and waveform direction**: the old slider mirrored in Arabic while the waveform did not, so they disagreed. Time is now left to right everywhere (like a video timeline) and handles are fat pills.
7. **No feedback while saving**: now a percent bar with the stage text (reading frames n of N, then making the sticker) and a busy button.
8. **Grey checker box with white icon**: now a themed checkerboard that shows transparency.
9. **Tiny hit areas**: emoji chips and colour swatches were about 32 to 40; now 48 to 56.
10. **Language dialog**: now two large selectable rows with a visible selected state.
11. **Zero emoji count** looked like a dot in Arabic digits: the hint now says "choose at least one emoji" until one is chosen.

## RTL notes
Direction icons are auto-mirrored (back arrow, chevron, send). The cut control, waveform and time chips are forced LTR on purpose. Numbers, `%`, and Latin names sit inside RTL text without breaking layout because strings use positional placeholders. Progress bars fill from the reading start side.

## Not verified
The iOS app was built for a device (no simulator, not run), so its screens are checked by reading code and compiling only. On Android the home, pack, video editor (empty and with a playing preview) were checked by screenshot; the still editor, language dialog, new-pack dialog and saving state were reviewed by code only.
