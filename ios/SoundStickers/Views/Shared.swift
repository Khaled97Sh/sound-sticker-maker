import AVFoundation
import SwiftUI

let emojiChoices = ["😂", "🤣", "😍", "❤️", "😮", "😢", "😡", "👍", "👏", "🎉", "🔥", "🙏", "😎", "🤔", "😴", "😅"]

func tr(_ k: String, _ args: CVarArg...) -> String {
    args.isEmpty ? L10n.t(k) : String(format: L10n.t(k), arguments: args)
}

/// Emoji choice (1 to 3). Every cell is a 52 pt target.
struct EmojiPicker: View {
    @Binding var chosen: [String]
    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.sm) {
            Text(chosen.isEmpty ? tr("err_emoji") : tr("emoji_count", chosen.count))
                .font(.brandCaption).foregroundStyle(Theme.textSecondary)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: Theme.Space.sm), count: 4), spacing: Theme.Space.sm) {
                ForEach(emojiChoices, id: \.self) { e in
                    let on = chosen.contains(e)
                    Button {
                        if on { chosen.removeAll { $0 == e } } else if chosen.count < 3 { chosen.append(e) }
                    } label: {
                        Text(e).font(.title).frame(maxWidth: .infinity, minHeight: 56)
                            .background(on ? Theme.primaryContainer : Theme.surface, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous).stroke(on ? Theme.primary : Theme.outlineVariant, lineWidth: on ? 2 : 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
        }
    }
}

/// Two-handle cut control. Time runs left to right in every language (like a video timeline),
/// so it is forced to LTR even in Arabic. At most 10 seconds, at least half a second.
struct CutSliders: View {
    let totalMs: Int
    @Binding var startMs: Int
    @Binding var endMs: Int
    var onEnd: () -> Void = {}
    static let maxMs = 10_000, minMs = 500

    private func setStart(_ v: Int) {
        startMs = v
        if endMs - startMs > Self.maxMs { endMs = startMs + Self.maxMs }
        if endMs - startMs < Self.minMs { endMs = min(totalMs, startMs + Self.minMs); startMs = max(0, endMs - Self.minMs) }
    }
    private func setEnd(_ v: Int) {
        endMs = v
        if endMs - startMs > Self.maxMs { startMs = endMs - Self.maxMs }
        if endMs - startMs < Self.minMs { startMs = max(0, endMs - Self.minMs); endMs = min(totalMs, startMs + Self.minMs) }
    }

    var body: some View {
        VStack(spacing: Theme.Space.sm) {
            RangeBar(totalMs: max(totalMs, 1), startMs: startMs, endMs: endMs, setStart: setStart, setEnd: setEnd, onEnd: onEnd)
                .frame(height: 48)
                .environment(\.layoutDirection, .leftToRight)
            HStack {
                Text(tr("selection", Double(startMs) / 1000, Double(endMs) / 1000, Double(endMs - startMs) / 1000))
                    .font(.subheadline).foregroundStyle(Theme.text)
                Spacer()
                TimeChip(text: tr("seconds_short", Double(endMs - startMs) / 1000), emphasized: true)
            }
        }
    }
}

private struct RangeBar: View {
    let totalMs: Int
    let startMs: Int
    let endMs: Int
    let setStart: (Int) -> Void
    let setEnd: (Int) -> Void
    let onEnd: () -> Void
    private let handleW: CGFloat = 18

    var body: some View {
        GeometryReader { geo in
            let usable = max(geo.size.width - handleW, 1)
            let x0 = handleW / 2 + usable * CGFloat(startMs) / CGFloat(totalMs)
            let x1 = handleW / 2 + usable * CGFloat(endMs) / CGFloat(totalMs)
            ZStack(alignment: .leading) {
                Capsule().fill(Theme.outlineVariant).frame(height: 10).padding(.horizontal, handleW / 2)
                Capsule().fill(Theme.primary).frame(width: max(x1 - x0, 0), height: 10).offset(x: x0)
                handle(at: x0) { x in setStart(ms(for: x, usable: usable)) }
                    .accessibilityLabel(tr("start_frame"))
                    .accessibilityValue(tr("seconds_short", Double(startMs) / 1000))
                    .accessibilityAdjustableAction { d in setStart(startMs + (d == .increment ? 100 : -100)); onEnd() }
                handle(at: x1) { x in setEnd(ms(for: x, usable: usable)) }
                    .accessibilityLabel(tr("end_frame"))
                    .accessibilityValue(tr("seconds_short", Double(endMs) / 1000))
                    .accessibilityAdjustableAction { d in setEnd(endMs + (d == .increment ? 100 : -100)); onEnd() }
            }
            .coordinateSpace(name: "cut")
        }
    }

    private func ms(for x: CGFloat, usable: CGFloat) -> Int {
        let f = min(max((x - handleW / 2) / usable, 0), 1)
        return Int(f * CGFloat(totalMs))
    }

    private func handle(at x: CGFloat, drag: @escaping (CGFloat) -> Void) -> some View {
        RoundedRectangle(cornerRadius: 6, style: .continuous).fill(Theme.primary)
            .overlay(RoundedRectangle(cornerRadius: 6, style: .continuous).stroke(Theme.surface, lineWidth: 2))
            .frame(width: handleW, height: 40)
            .contentShape(Rectangle().inset(by: -14))
            .position(x: x, y: 24)
            .gesture(DragGesture(minimumDistance: 0, coordinateSpace: .named("cut"))
                .onChanged { drag($0.location.x) }
                .onEnded { _ in onEnd() })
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
    @State private var chosen = L10n.code

    var body: some View {
        NavigationStack {
            VStack(spacing: Theme.Space.sm) {
                ForEach([("ar", "العربية"), ("en", "English")], id: \.0) { code, label in
                    Button { chosen = code } label: {
                        HStack {
                            Text(label).font(.brandTitle).foregroundStyle(Theme.text)
                            Spacer()
                            Image(systemName: chosen == code ? "checkmark.circle.fill" : "circle").foregroundStyle(chosen == code ? Theme.primary : Theme.outline)
                        }
                        .padding(Theme.Space.lg).frame(minHeight: 56)
                        .background(Theme.surface, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous).stroke(chosen == code ? Theme.primary : Theme.outlineVariant, lineWidth: chosen == code ? 2 : 1))
                    }.buttonStyle(.plain)
                }
                Spacer()
            }
            .padding(Theme.Space.lg)
            .screenBackground()
            .navigationTitle(first ? "اختر اللغة · Choose language" : tr("language"))
            .navigationBarTitleDisplayMode(.inline)
            .brandNavBar()
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button(first ? "OK · موافق" : tr("ok")) { apply() } }
                if !first { ToolbarItem(placement: .cancellationAction) { Button(tr("cancel")) { done() } } }
            }
        }
        .presentationDetents([.medium])
        .environment(\.layoutDirection, first ? .leftToRight : (L10n.code == "en" ? .leftToRight : .rightToLeft))
    }

    /// Closes the sheet first, then switches, so the whole app rebuilds cleanly in the new language.
    private func apply() {
        let picked = chosen
        let changed = picked != L10n.code || L10n.isFirstRun
        done()
        guard changed else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { LanguageManager.shared.set(picked) }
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

