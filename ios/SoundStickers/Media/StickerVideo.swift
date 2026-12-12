import AVFoundation
import UIKit

/// Turns a part of a video into an animated WebP sticker that fits WhatsApp's 500 KB / 10 s rules.
enum StickerVideo {
    static let frameMs = 100
    static let minMs = 500
    static let maxMs = 10_000
    static let maxBytes = 500 * 1024
    struct TooBig: Error {}

    struct Meta { let durationMs: Int; let hasAudio: Bool }

    static func meta(_ url: URL) async throws -> Meta {
        let a = AVURLAsset(url: url)
        let d = try await a.load(.duration)
        let audio = try await a.loadTracks(withMediaType: .audio)
        return Meta(durationMs: Int(d.seconds * 1000), hasAudio: !audio.isEmpty)
    }

    private static func generator(_ url: URL) -> AVAssetImageGenerator {
        let g = AVAssetImageGenerator(asset: AVURLAsset(url: url))
        g.appliesPreferredTrackTransform = true
        g.requestedTimeToleranceBefore = .zero
        g.requestedTimeToleranceAfter = .zero
        g.maximumSize = CGSize(width: 1024, height: 1024)
        return g
    }

    /// Centre-crops to 512x512 so the video fills the whole sticker.
    static func square(_ img: CGImage) -> CGImage? {
        let s = CGFloat(WebP.side)
        guard let ctx = CGContext(data: nil, width: WebP.side, height: WebP.side, bitsPerComponent: 8, bytesPerRow: 0,
                                  space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return nil }
        let k = max(s / CGFloat(img.width), s / CGFloat(img.height))
        let w = CGFloat(img.width) * k, h = CGFloat(img.height) * k
        ctx.interpolationQuality = .high
        ctx.draw(img, in: CGRect(x: (s - w) / 2, y: (s - h) / 2, width: w, height: h))
        return ctx.makeImage()
    }

    static func frame(_ url: URL, atMs ms: Int) async -> CGImage? {
        guard let r = try? await generator(url).image(at: CMTime(value: CMTimeValue(ms), timescale: 1000)) else { return nil }
        return square(r.image)
    }

    /// How many frames a cut of [ms] milliseconds gives (at least 2, never past 10 s).
    static func frameCount(_ ms: Int) -> Int { min(max(ms / frameMs, 2), maxMs / frameMs) }

    static func frames(_ url: URL, startMs: Int, count: Int, progress: @escaping (Int) -> Void) async throws -> [CGImage] {
        let g = generator(url)
        var out: [CGImage] = []
        for i in 0..<count {
            let t = CMTime(value: CMTimeValue(startMs + i * frameMs), timescale: 1000)
            if let r = try? await g.image(at: t), let sq = square(r.image) { out.append(sq) }
            else if let last = out.last { out.append(last) }
            else { throw TooBig() }
            progress(i + 1)
        }
        return out
    }

    // Best-looking settings first: full frame rate with falling quality, then every 2nd frame, then every 3rd.
    private static let tiers: [(every: Int, q: Float)] = [
        (1, 80), (1, 65), (1, 50), (1, 38), (2, 60), (2, 45), (2, 32), (3, 40), (3, 28), (3, 18), (3, 10),
    ]

    static func encode(_ frames: [CGImage]) throws -> Data {
        for t in tiers {
            let kept = stride(from: 0, to: frames.count, by: t.every).map { frames[$0] }
            guard kept.count >= 2, let d = WebP.encodeAnimated(kept, frameMs: frameMs * t.every, quality: t.q) else { continue }
            if d.count <= maxBytes { return d }
        }
        throw TooBig()
    }

    /// Why a finished sticker would be refused, or nil when it passes.
    static func problem(_ d: Data) -> String? {
        guard let i = WebP.info(d) else { return "not a WebP" }
        if d.count > maxBytes { return "larger than 500 KB" }
        if !i.animated || i.frames < 2 { return "not animated" }
        if i.width != 512 || i.height != 512 { return "not 512x512" }
        if i.minFrameMs < 8 { return "a frame is shorter than 8 ms" }
        if i.durationMs > maxMs { return "longer than 10 seconds" }
        return nil
    }
}
