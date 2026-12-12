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

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Section(title: tr("step_video")) {
                    PhotosPicker(selection: $item, matching: .videos) {
                        Label(tr("choose_video"), systemImage: "video.badge.plus").frame(maxWidth: .infinity)
                    }.buttonStyle(.bordered).disabled(busy)
                    if url != nil {
                        HStack(spacing: 8) { frameBox(tr("start_frame"), startPic); frameBox(tr("end_frame"), endPic) }
                        CutSliders(totalMs: totalMs, startMs: $startMs, endMs: $endMs, onEnd: refreshPictures)
                        Text(tr("video_hint")).font(.footnote).foregroundStyle(.secondary)
                        if hasAudio {
                            HStack {
                                Toggle(tr("sound_from_video"), isOn: $keepSound).onChange(of: keepSound) { _, on in if !on { player.stop() } }
                                Button { play() } label: { Image(systemName: "play.fill") }.disabled(!keepSound).buttonStyle(.bordered)
                            }
                        } else { Text(tr("video_no_audio")).font(.footnote).foregroundStyle(.secondary) }
                    }
                }
                Section(title: tr("step_emoji_video")) { EmojiPicker(chosen: $emojis) }
            }.padding(16)
        }
        .navigationTitle(tr("video_title")).navigationBarTitleDisplayMode(.inline)
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 8) {
                if let error { Text(error).foregroundStyle(.red).font(.footnote).frame(maxWidth: .infinity, alignment: .leading) }
                if let status { Text(status).font(.footnote).frame(maxWidth: .infinity, alignment: .leading) }
                Button { Task { await save() } } label: {
                    HStack { if busy { ProgressView() }; Text(busy ? tr("saving") : tr("save")) }.frame(maxWidth: .infinity)
                }.buttonStyle(.borderedProminent).disabled(busy || url == nil)
            }.padding(16).background(.bar)
        }
        .onChange(of: item) { _, new in if let new { Task { await load(new) } } }
        .onDisappear { player.stop() }
    }

    private func frameBox(_ label: String, _ img: CGImage?) -> some View {
        VStack {
            ZStack {
                Color(white: 0.27)
                if let img { Image(decorative: img, scale: 1).resizable().scaledToFill() }
            }.aspectRatio(1, contentMode: .fit).clipShape(RoundedRectangle(cornerRadius: 12))
            Text(label).font(.caption)
        }.frame(maxWidth: .infinity)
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
        defer { busy = false; status = nil }
        let a = startMs, b = endMs
        let count = StickerVideo.frameCount(b - a)
        let samples = audio, withSound = keepSound && hasAudio
        do {
            let prepared: AudioTools.Prepared? = withSound
                ? try await Task.detached { try AudioTools.make(samples, startMs: a, endMs: min(b, a + count * StickerVideo.frameMs)) }.value : nil
            status = tr("reading", 0, count)
            let frames = try await StickerVideo.frames(url, startMs: a, count: count) { n in Task { @MainActor in status = tr("reading", n, count) } }
            status = tr("packing")
            let webp = try await Task.detached { try StickerVideo.encode(frames) }.value
            if let p = StickerVideo.problem(webp) { throw NSError(domain: "v", code: 3, userInfo: [NSLocalizedDescriptionKey: tr("err_check", p)]) }
            try store.addSticker(packID, webp: webp, opus: prepared?.opus, wav: prepared?.wav, emojis: emojis)
            dismiss()
        } catch is StickerVideo.TooBig { error = tr("err_too_big") }
        catch { self.error = error.localizedDescription }
    }
}
