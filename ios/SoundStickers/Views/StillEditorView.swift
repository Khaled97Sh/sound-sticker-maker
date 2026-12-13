import PhotosUI
import SwiftUI
import UniformTypeIdentifiers

/// Make one still sticker: a photo or text, plus an optional sound cut from an audio or video file.
struct StillEditorView: View {
    @EnvironmentObject var store: PackStore
    @Environment(\.dismiss) private var dismiss
    let packID: String

    @State private var photo: PhotosPickerItem?
    @State private var image: CGImage?
    @State private var textDialog = false
    @State private var text = ""
    @State private var textColor = Color.white

    @State private var importing = false
    @State private var audio: [Int16] = []
    @State private var startMs = 0
    @State private var endMs = 0
    @State private var emojis: [String] = []
    @State private var busy = false
    @State private var error: String?
    @StateObject private var player = SoundPlayer()

    private var totalMs: Int { audio.count * 1000 / AudioTools.rate }

    var body: some View {
        ScrollView {
            VStack(spacing: Theme.Space.lg) {
                StepCard(step: 1, title: tr("title_image"), done: image != nil) {
                    CheckerBox {
                        if let image { Image(decorative: image, scale: 1).resizable().scaledToFit().padding(Theme.Space.sm) }
                        else { Image(systemName: "photo").font(.largeTitle).foregroundStyle(Theme.outline) }
                    }.frame(width: 200, height: 200).frame(maxWidth: .infinity)
                    HStack(spacing: Theme.Space.sm) {
                        PhotosPicker(selection: $photo, matching: .images) { Label(tr("choose_photo"), systemImage: "photo") }.buttonStyle(.brandOutline)
                        Button { textDialog = true } label: { Label(tr("text_sticker"), systemImage: "textformat") }.buttonStyle(.brandOutline)
                    }
                }
                StepCard(step: 2, title: tr("title_sound"), done: !audio.isEmpty) {
                    Button { importing = true } label: { Label(tr("choose_audio"), systemImage: "waveform") }.buttonStyle(.brandOutline)
                    if !audio.isEmpty {
                        CutSliders(totalMs: totalMs, startMs: $startMs, endMs: $endMs)
                        HStack(spacing: Theme.Space.sm) {
                            Button { play() } label: { Label(tr("play"), systemImage: "play.fill") }.buttonStyle(.brandTonal)
                            Button(role: .destructive) { player.stop(); audio = [] } label: { Label(tr("remove_sound"), systemImage: "speaker.slash") }.buttonStyle(.brandOutline)
                        }
                    }
                }
                StepCard(step: 3, title: tr("title_emoji"), done: !emojis.isEmpty) { EmojiPicker(chosen: $emojis) }
            }.padding(Theme.Space.lg)
        }
        .screenBackground()
        .navigationTitle(tr("editor_title")).navigationBarTitleDisplayMode(.inline).brandNavBar()
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: Theme.Space.md) {
                if let error { StatusBanner(tone: .error, text: error) }
                if busy { ProgressPanel(text: tr("saving"), fraction: nil) }
                Button { Task { await save() } } label: {
                    HStack { if busy { ProgressView().tint(Theme.onCta) } else { Image(systemName: "checkmark") }; Text(busy ? tr("saving") : tr("save")) }
                }.buttonStyle(.brandPrimary).disabled(busy)
            }
            .padding(Theme.Space.lg)
            .barBackground()
        }
        .onChange(of: photo) { _, new in
            guard let new else { return }
            Task {
                if let d = try? await new.loadTransferable(type: Data.self), let ui = UIImage(data: d) { image = StickerImage.fit(ui); error = nil }
            }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.audio, .movie]) { result in
            Task { await loadAudio(result) }
        }
        .alert(tr("text_sticker"), isPresented: $textDialog) {
            TextField(tr("text_hint"), text: $text)
            Button(tr("ok")) { if !text.trimmingCharacters(in: .whitespaces).isEmpty { image = StickerImage.text(text.trimmingCharacters(in: .whitespaces), color: .white) }; text = "" }
            Button(tr("cancel"), role: .cancel) { text = "" }
        }
        .onDisappear { player.stop() }
    }

    private func loadAudio(_ result: Result<URL, Error>) async {
        busy = true; error = nil; defer { busy = false }
        do {
            let src = try result.get()
            let ok = src.startAccessingSecurityScopedResource(); defer { if ok { src.stopAccessingSecurityScopedResource() } }
            let tmp = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString + "." + src.pathExtension)
            try FileManager.default.copyItem(at: src, to: tmp)
            let pcm = try await AudioTools.readPCM(tmp)
            guard !pcm.isEmpty else { throw NSError(domain: "a", code: 1) }
            audio = pcm; startMs = 0; endMs = min(totalMs, CutSliders.maxMs)
        } catch { self.error = tr("err_audio", error.localizedDescription) }
    }

    private func play() {
        let a = startMs, b = endMs, s = audio
        Task {
            let wav = await Task.detached { AudioTools.wav(AudioTools.prepare(s, startMs: a, endMs: b)) }.value
            player.play(wav)
        }
    }

    private func save() async {
        guard let image else { error = tr("err_image"); return }
        guard !emojis.isEmpty else { error = tr("err_emoji"); return }
        busy = true; error = nil; defer { busy = false }
        let s = audio, a = startMs, b = endMs, e = emojis
        do {
            let result: (Data, AudioTools.Prepared?) = try await Task.detached {
                guard let webp = StickerImage.webp(image) else { throw NSError(domain: "s", code: 1) }
                return (webp, s.isEmpty ? nil : try AudioTools.make(s, startMs: a, endMs: b))
            }.value
            try store.addSticker(packID, webp: result.0, opus: result.1?.opus, wav: result.1?.wav, emojis: e)
            dismiss()
        } catch { self.error = tr("err_save", error.localizedDescription) }
    }
}
