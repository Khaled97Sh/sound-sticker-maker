import AVFoundation
import Foundation

/// Sound for stickers: read from a video or audio file, cut, even out, encode to Ogg Opus (+ a WAV the app can play).
enum AudioTools {
    static let rate = 48_000
    static let maxInputSec = 180.0

    /// Mono 16-bit 48 kHz samples of [from, to) seconds, via the system decoder.
    static func readPCM(_ url: URL, from: Double = 0, to: Double? = nil) async throws -> [Int16] {
        let asset = AVURLAsset(url: url)
        guard let track = try await asset.loadTracks(withMediaType: .audio).first else { throw NSError(domain: "audio", code: 1, userInfo: [NSLocalizedDescriptionKey: "no audio track"]) }
        let total = try await asset.load(.duration).seconds
        let end = min(to ?? total, from + maxInputSec, total)
        let reader = try AVAssetReader(asset: asset)
        reader.timeRange = CMTimeRange(start: CMTime(seconds: from, preferredTimescale: 48_000), end: CMTime(seconds: end, preferredTimescale: 48_000))
        let out = AVAssetReaderTrackOutput(track: track, outputSettings: [
            AVFormatIDKey: kAudioFormatLinearPCM, AVLinearPCMBitDepthKey: 16, AVLinearPCMIsFloatKey: false,
            AVLinearPCMIsBigEndianKey: false, AVLinearPCMIsNonInterleaved: false, AVSampleRateKey: rate, AVNumberOfChannelsKey: 1,
        ])
        reader.add(out)
        guard reader.startReading() else { throw reader.error ?? NSError(domain: "audio", code: 2) }
        var samples: [Int16] = []
        while let buf = out.copyNextSampleBuffer() {
            guard let block = CMSampleBufferGetDataBuffer(buf) else { continue }
            let n = CMBlockBufferGetDataLength(block)
            var chunk = [Int16](repeating: 0, count: n / 2)
            chunk.withUnsafeMutableBytes { _ = CMBlockBufferCopyDataBytes(block, atOffset: 0, dataLength: n, destination: $0.baseAddress!) }
            samples.append(contentsOf: chunk)
        }
        return samples
    }

    static func trim(_ s: [Int16], startMs: Int, endMs: Int) -> [Int16] {
        let a = min(max(startMs * rate / 1000, 0), s.count), b = min(max(endMs * rate / 1000, a), s.count)
        return Array(s[a..<b])
    }

    /// Steady loudness (about -16 dBFS RMS) with no peak past -1 dBFS; silence stays silent.
    static func normalize(_ s: [Int16], targetRms: Double = 0.158, ceiling: Double = 0.89) -> [Int16] {
        guard !s.isEmpty else { return s }
        var sum = 0.0; var peak = 0
        for v in s { sum += Double(v) * Double(v); peak = max(peak, abs(Int(v))) }
        let rms = (sum / Double(s.count)).squareRoot() / 32768
        if peak < 33 || rms < 1e-4 { return s }
        let gain = min(targetRms / rms, ceiling * 32767 / Double(peak))
        return s.map { Int16(max(-32768, min(32767, (Double($0) * gain).rounded()))) }
    }

    /// Short fade in and out so the sticker does not click.
    static func fade(_ s: [Int16], ms: Int = 8) -> [Int16] {
        let n = min(rate * ms / 1000, s.count / 2)
        guard n > 0 else { return s }
        var o = s
        for i in 0..<n {
            let g = Double(i) / Double(n)
            o[i] = Int16(Double(o[i]) * g)
            o[o.count - 1 - i] = Int16(Double(o[o.count - 1 - i]) * g)
        }
        return o
    }

    static func peaks(_ s: [Int16], buckets: Int) -> [Float] {
        guard !s.isEmpty else { return [Float](repeating: 0, count: buckets) }
        let per = max(1, s.count / buckets)
        return (0..<buckets).map { b in
            let from = b * per
            guard from < s.count else { return 0 }
            return Float(s[from..<min(s.count, from + per)].map { abs(Int($0)) }.max() ?? 0) / 32768
        }
    }

    /// Cut, even out, fade: what both the sticker's sound and the in-app preview use.
    static func prepare(_ s: [Int16], startMs: Int, endMs: Int) -> [Int16] { fade(normalize(trim(s, startMs: startMs, endMs: endMs))) }

    /// A WAV file of the samples. iOS cannot play Ogg Opus, so the app plays this while WhatsApp gets the .opus.
    static func wav(_ s: [Int16]) -> Data {
        var d = Data("RIFF".utf8)
        func u32(_ v: Int) -> [UInt8] { (0..<4).map { UInt8((v >> (8 * $0)) & 0xFF) } }
        func u16(_ v: Int) -> [UInt8] { [UInt8(v & 0xFF), UInt8((v >> 8) & 0xFF)] }
        d.append(contentsOf: u32(36 + s.count * 2)); d.append(Data("WAVEfmt ".utf8))
        d.append(contentsOf: u32(16)); d.append(contentsOf: u16(1)); d.append(contentsOf: u16(1))
        d.append(contentsOf: u32(rate)); d.append(contentsOf: u32(rate * 2)); d.append(contentsOf: u16(2)); d.append(contentsOf: u16(16))
        d.append(Data("data".utf8)); d.append(contentsOf: u32(s.count * 2))
        s.withUnsafeBytes { d.append(contentsOf: $0) }
        return d
    }

    struct Prepared { let opus: Data; let wav: Data }

    /// The finished sound for a sticker; throws with a plain message if it would not pass WhatsApp's check.
    static func make(_ s: [Int16], startMs: Int, endMs: Int) throws -> Prepared {
        let p = prepare(s, startMs: startMs, endMs: min(endMs, startMs + OggOpus.maxMs))
        let opus = try OpusEncoder.encode(p)
        let c = OggOpus.check(opus)
        guard c.ok else { throw NSError(domain: "audio", code: 3, userInfo: [NSLocalizedDescriptionKey: c.problem ?? "bad sound"]) }
        return Prepared(opus: opus, wav: wav(p))
    }
}
