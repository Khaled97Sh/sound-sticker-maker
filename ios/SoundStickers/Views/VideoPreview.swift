import AVFoundation
import SwiftUI

/// Owns the AVPlayer of the preview. Purely a preview: nothing here touches frame extraction or encoding.
final class LoopPlayerModel: ObservableObject {
    let player = AVPlayer()
    private var timeObserver: Any?
    private var endObserver: NSObjectProtocol?
    private var start = 0.0, end = 10.0
    private var lastStartMs = -1, lastEndMs = -1

    func load(_ url: URL) {
        try? AVAudioSession.sharedInstance().setCategory(.playback)
        try? AVAudioSession.sharedInstance().setActive(true)
        let item = AVPlayerItem(url: url)
        player.replaceCurrentItem(with: item)
        if let t = timeObserver { player.removeTimeObserver(t) }
        timeObserver = player.addPeriodicTimeObserver(forInterval: CMTime(seconds: 0.04, preferredTimescale: 600), queue: .main) { [weak self] t in
            guard let self, t.seconds >= self.end else { return }
            self.seek(self.start)
        }
        if let o = endObserver { NotificationCenter.default.removeObserver(o) }
        endObserver = NotificationCenter.default.addObserver(forName: .AVPlayerItemDidPlayToEndTime, object: item, queue: .main) { [weak self] _ in
            guard let self else { return }
            self.seek(self.start); self.player.play()
        }
        player.play()
    }

    /// Called on every handle move: the start handle jumps to the new start, the end handle shows the last second.
    func update(startMs: Int, endMs: Int) {
        let movedEnd = lastEndMs != -1 && endMs != lastEndMs && startMs == lastStartMs
        lastStartMs = startMs; lastEndMs = endMs
        start = Double(startMs) / 1000; end = Double(endMs) / 1000
        seek(movedEnd ? max(start, end - 1) : start)
        player.play()
    }

    func seek(_ seconds: Double) {
        player.seek(to: CMTime(seconds: seconds, preferredTimescale: 600), toleranceBefore: .zero, toleranceAfter: .zero)
    }

    func stop() { player.pause() }

    deinit {
        if let t = timeObserver { player.removeTimeObserver(t) }
        if let o = endObserver { NotificationCenter.default.removeObserver(o) }
    }
}

/// Loops the chosen part of a video, centre-cropped to a square like the sticker. Sound follows `sound`.
struct LoopPreview: View {
    let url: URL
    let startMs: Int
    let endMs: Int
    let sound: Bool
    @StateObject private var model = LoopPlayerModel()

    var body: some View {
        PlayerLayerView(player: model.player)
            .onAppear {
                model.load(url)
                model.player.isMuted = !sound
                model.update(startMs: startMs, endMs: endMs)
            }
            .onChange(of: url) { _, new in model.load(new); model.update(startMs: startMs, endMs: endMs) }
            .onChange(of: startMs) { _, _ in model.update(startMs: startMs, endMs: endMs) }
            .onChange(of: endMs) { _, _ in model.update(startMs: startMs, endMs: endMs) }
            .onChange(of: sound) { _, on in model.player.isMuted = !on }
            .onDisappear { model.stop() }
    }
}

private struct PlayerLayerView: UIViewRepresentable {
    let player: AVPlayer
    final class View: UIView {
        override class var layerClass: AnyClass { AVPlayerLayer.self }
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    }
    func makeUIView(context: Context) -> View {
        let v = View()
        v.playerLayer.player = player
        v.playerLayer.videoGravity = .resizeAspectFill   // centre-crop
        v.clipsToBounds = true
        return v
    }
    func updateUIView(_ uiView: View, context: Context) {}
}
