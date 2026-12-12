import AVFoundation
import SwiftUI

let emojiChoices = ["😂", "🤣", "😍", "❤️", "😮", "😢", "😡", "👍", "👏", "🎉", "🔥", "🙏", "😎", "🤔", "😴", "😅"]

func tr(_ k: String, _ args: CVarArg...) -> String {
    args.isEmpty ? L10n.t(k) : String(format: L10n.t(k), arguments: args)
}

struct Section<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(.headline)
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 16))
    }
}

struct EmojiPicker: View {
    @Binding var chosen: [String]
    var body: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 6), spacing: 8) {
            ForEach(emojiChoices, id: \.self) { e in
                let on = chosen.contains(e)
                Text(e).font(.title2).frame(maxWidth: .infinity, minHeight: 44)
                    .background(on ? Color.accentColor.opacity(0.25) : Color.clear, in: RoundedRectangle(cornerRadius: 10))
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(on ? Color.accentColor : Color.secondary.opacity(0.3)))
                    .onTapGesture {
                        if on { chosen.removeAll { $0 == e } } else if chosen.count < 3 { chosen.append(e) }
                    }
            }
        }
    }
}

/// Two sliders that choose a part of a sound or video, at most 10 seconds and at least half a second.
struct CutSliders: View {
    let totalMs: Int
    @Binding var startMs: Int
    @Binding var endMs: Int
    var onEnd: () -> Void = {}
    static let maxMs = 10_000, minMs = 500

    var body: some View {
        VStack(spacing: 4) {
            Slider(value: Binding(get: { Double(startMs) }, set: { v in
                startMs = Int(v)
                if endMs - startMs > Self.maxMs { endMs = startMs + Self.maxMs }
                if endMs - startMs < Self.minMs { endMs = min(totalMs, startMs + Self.minMs); startMs = max(0, endMs - Self.minMs) }
            }), in: 0...Double(max(totalMs, 1)), onEditingChanged: { if !$0 { onEnd() } })
            Slider(value: Binding(get: { Double(endMs) }, set: { v in
                endMs = Int(v)
                if endMs - startMs > Self.maxMs { startMs = endMs - Self.maxMs }
                if endMs - startMs < Self.minMs { startMs = max(0, endMs - Self.minMs); endMs = min(totalMs, startMs + Self.minMs) }
            }), in: 0...Double(max(totalMs, 1)), onEditingChanged: { if !$0 { onEnd() } })
            Text(tr("selection", Double(startMs) / 1000, Double(endMs) / 1000, Double(endMs - startMs) / 1000))
                .font(.subheadline).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

/// Plays short sounds (a WAV the app made) and stops the previous one.
final class SoundPlayer: ObservableObject {
    private var player: AVAudioPlayer?
    func play(_ data: Data) {
        try? AVAudioSession.sharedInstance().setCategory(.playback)
        try? AVAudioSession.sharedInstance().setActive(true)
        player = try? AVAudioPlayer(data: data)
        player?.play()
    }
    func play(url: URL) { if let d = try? Data(contentsOf: url) { play(d) } }
    func stop() { player?.stop(); player = nil }
}

struct LanguageSheet: View {
    let first: Bool
    let done: () -> Void
    @AppStorage(L10n.key) private var lang = ""
    @State private var chosen = L10n.code

    var body: some View {
        NavigationStack {
            List {
                ForEach([("ar", "العربية"), ("en", "English")], id: \.0) { code, label in
                    Button { chosen = code } label: {
                        HStack { Text(label).foregroundStyle(.primary); Spacer(); if chosen == code { Image(systemName: "checkmark").foregroundStyle(Color.accentColor) } }
                    }
                }
            }
            .navigationTitle(first ? "اختر اللغة · Choose language" : tr("language"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button(first ? "OK · موافق" : tr("ok")) { lang = chosen; done() } }
                if !first { ToolbarItem(placement: .cancellationAction) { Button(tr("cancel")) { done() } } }
            }
        }
        .presentationDetents([.medium])
        .environment(\.layoutDirection, first ? .leftToRight : (L10n.code == "en" ? .leftToRight : .rightToLeft))
    }
}

/// An animated WebP shown moving; [restart] changes to start it again from the first frame.
struct AnimatedWebPView: View {
    let url: URL
    var restart: Int = 0
    @State private var frames: [(image: CGImage, ms: Int)] = []
    @State private var origin = Date()

    var body: some View {
        Group {
            if frames.isEmpty { Color.clear }
            else {
                TimelineView(.animation) { ctx in
                    Image(decorative: frames[index(at: ctx.date)].image, scale: 1).resizable().scaledToFit()
                }
            }
        }
        .task(id: url) {
            let data = try? Data(contentsOf: url)
            frames = await Task.detached { data.map { WebP.decode($0) } ?? [] }.value
            origin = Date()
        }
        .onChange(of: restart) { _, _ in origin = Date() }
    }

    private func index(at now: Date) -> Int {
        let total = frames.reduce(0) { $0 + $1.ms }
        guard total > 0 else { return 0 }
        var t = Int(now.timeIntervalSince(origin) * 1000) % total
        for (i, f) in frames.enumerated() { if t < f.ms { return i }; t -= f.ms }
        return 0
    }
}
