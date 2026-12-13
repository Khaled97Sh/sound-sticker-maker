import PhotosUI
import SwiftUI

/// A video picked from the photo library, copied to a temporary file so it can be read freely.
struct PickedMovie: Transferable {
    let url: URL
    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(contentType: .movie) { SentTransferredFile($0.url) } importing: { received in
            let dest = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString + "." + received.file.pathExtension)
            try FileManager.default.copyItem(at: received.file, to: dest)
            return PickedMovie(url: dest)
        }
    }
}

/// Make one animated sticker: cut a video (up to 10 s) and keep its sound.
struct VideoEditorView: View {
    @EnvironmentObject var store: PackStore
    @Environment(\.dismiss) private var dismiss
    let packID: String

    @State private var item: PhotosPickerItem?
    @State private var url: URL?
    @State private var totalMs = 0
    @State private var startMs = 0
    @State private var endMs = 0
    @State private var hasAudio = false
    @State private var keepSound = true
    @State private var audio: [Int16] = []
    @State private var startPic: CGImage?
    @State private var endPic: CGImage?
    @State private var emojis: [String] = []
    @State private var busy = false
    @State private var status: String?
    @State private var error: String?
    @StateObject private var player = SoundPlayer()

    @State private var frac: Double?

    var body: some View {
        ScrollView {
            VStack(spacing: Theme.Space.lg) {
                videoStep
                cutStep
                StepCard(step: 3, title: tr("title_emoji"), done: !emojis.isEmpty) { EmojiPicker(chosen: $emojis) }
            }.padding(Theme.Space.lg)
        }
        .screenBackground()
        .navigationTitle(tr("video_title")).navigationBarTitleDisplayMode(.inline).brandNavBar()
        .safeAreaInset(edge: .bottom) { saveBar }
        .onChange(of: item) { _, new in if let new { Task { await load(new) } } }
        .onDisappear { player.stop() }
    }

    private var videoStep: some View {
        StepCard(step: 1, title: tr("title_video"), done: url != nil) {
            if url == nil {
                PhotosPicker(selection: $item, matching: .videos) { DashedLabel(text: tr("choose_video"), systemImage: "video.badge.plus") }
                    .buttonStyle(.plain).disabled(busy)
                Text(tr("video_hint")).font(.brandCaption).foregroundStyle(Theme.textSecondary)
            } else {
                PhotosPicker(selection: $item, matching: .videos) { Label(tr("replace_video"), systemImage: "video.badge.plus") }
                    .buttonStyle(.brandOutline).disabled(busy)
            }
        }
    }

    private var cutStep: some View {
        StepCard(step: 2, title: tr("title_cut"), enabled: url != nil) {
            if let url {
                preview(url)
                timeChips
                CutSliders(totalMs: totalMs, startMs: $startMs, endMs: $endMs)
                Text(tr("video_hint")).font(.brandCaption).foregroundStyle(Theme.textSecondary)
                soundRow
            }
        }
    }

    /// Live looping preview of exactly the selected part, square-cropped like the sticker.
    private func preview(_ url: URL) -> some View {
        let shape = RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous)
        return LoopPreview(url: url, startMs: startMs, endMs: endMs, sound: keepSound && hasAudio)
            .aspectRatio(1, contentMode: .fit)
            .frame(maxWidth: 260)
            .clipShape(shape)
            .overlay(shape.stroke(Theme.outlineVariant, lineWidth: 1))
            .frame(maxWidth: .infinity)
    }

    private var timeChips: some View {
        HStack {
            TimeChip(text: tr("start_frame") + " " + tr("seconds_short", Double(startMs) / 1000))
            Spacer()
            TimeChip(text: tr("end_frame") + " " + tr("seconds_short", Double(endMs) / 1000))
        }.environment(\.layoutDirection, .leftToRight)
    }

    @ViewBuilder private var soundRow: some View {
        if hasAudio {
            HStack(spacing: Theme.Space.md) {
                Image(systemName: keepSound ? "speaker.wave.2.fill" : "speaker.slash.fill").foregroundStyle(keepSound ? Theme.primary : Theme.outline)
                VStack(alignment: .leading, spacing: 0) {
                    Text(tr("sound_from_video")).font(.brandTitle).foregroundStyle(Theme.text)
                    Text(tr(keepSound ? "on_label" : "off_label")).font(.brandCaption).foregroundStyle(Theme.textSecondary)
                }
                Spacer()
                Toggle("", isOn: $keepSound).labelsHidden().tint(Theme.primary)
            }
            .padding(Theme.Space.md).frame(minHeight: 56)
            .background(Theme.tile, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
        } else { StatusBanner(tone: .info, text: tr("video_no_audio")) }
    }

    private var saveBar: some View {
        VStack(spacing: Theme.Space.md) {
            if let error { StatusBanner(tone: .error, text: error) }
            if busy, let status { ProgressPanel(text: status, fraction: frac) }
            Button { Task { await save() } } label: {
                HStack { if busy { ProgressView().tint(Theme.onCta) } else { Image(systemName: "checkmark") }; Text(busy ? tr("saving") : tr("save")) }
            }.buttonStyle(.brandPrimary).disabled(busy || url == nil)
        }
        .padding(Theme.Space.lg)
        .barBackground()
    }

    private func load(_ item: PhotosPickerItem) async {
        busy = true; error = nil; status = nil
        defer { busy = false }
        do {
            guard let movie = try await item.loadTransferable(type: PickedMovie.self) else { throw NSError(domain: "v", code: 1) }
            let m = try await StickerVideo.meta(movie.url)
            guard m.durationMs > 0 else { throw NSError(domain: "v", code: 2) }
            let cap = Int(AudioTools.maxInputSec * 1000)
            url = movie.url; totalMs = min(m.durationMs, cap)
            startMs = 0; endMs = min(totalMs, StickerVideo.maxMs)
            hasAudio = m.hasAudio; keepSound = m.hasAudio
            audio = m.hasAudio ? ((try? await AudioTools.readPCM(movie.url)) ?? []) : []
            if audio.isEmpty { hasAudio = false; keepSound = false }
            startPic = await StickerVideo.frame(movie.url, atMs: 0)
            endPic = await StickerVideo.frame(movie.url, atMs: max(0, endMs - 1))
        } catch { self.error = tr("err_video", error.localizedDescription) }
    }

    private func refreshPictures() {
        guard let url else { return }
        let a = startMs, b = endMs
        Task {
            startPic = await StickerVideo.frame(url, atMs: a) ?? startPic
            endPic = await StickerVideo.frame(url, atMs: max(a, b - 1)) ?? endPic
        }
    }

    private func play() {
        let a = startMs, b = endMs, s = audio
        Task {
            let wav = await Task.detached { AudioTools.wav(AudioTools.prepare(s, startMs: a, endMs: b)) }.value
            player.play(wav)
        }
    }

    private func save() async {
        guard let url else { return }
        guard !emojis.isEmpty else { error = tr("err_emoji"); return }
        busy = true; error = nil
        defer { busy = false; status = nil; frac = nil }
        let a = startMs, b = endMs
        let count = StickerVideo.frameCount(b - a)
        let samples = audio, withSound = keepSound && hasAudio
        do {
            let prepared: AudioTools.Prepared? = withSound
                ? try await Task.detached { try AudioTools.make(samples, startMs: a, endMs: min(b, a + count * StickerVideo.frameMs)) }.value : nil
            status = tr("reading", 0, count); frac = 0
            let frames = try await StickerVideo.frames(url, startMs: a, count: count) { n in Task { @MainActor in status = tr("reading", n, count); frac = Double(n) / Double(max(count, 1)) } }
            status = tr("packing"); frac = nil
            let webp = try await Task.detached { try StickerVideo.encode(frames) }.value
            if let p = StickerVideo.problem(webp) { throw NSError(domain: "v", code: 3, userInfo: [NSLocalizedDescriptionKey: tr("err_check", p)]) }
            try store.addSticker(packID, webp: webp, opus: prepared?.opus, wav: prepared?.wav, emojis: emojis)
            dismiss()
        } catch is StickerVideo.TooBig { error = tr("err_too_big") }
        catch { self.error = error.localizedDescription }
    }
}
