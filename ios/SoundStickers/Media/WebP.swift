import CoreGraphics
import Foundation
import libwebp

/// libwebp wrappers: iOS can read WebP but cannot write it, so the encoder comes from libwebp itself.
enum WebP {
    static let side = 512

    /// Straight (non-premultiplied) RGBA bytes of an image drawn into a side x side square.
    static func rgba(_ image: CGImage, side: Int = WebP.side) -> [UInt8]? {
        var px = [UInt8](repeating: 0, count: side * side * 4)
        let ok: Bool = px.withUnsafeMutableBytes { raw in
            guard let ctx = CGContext(data: raw.baseAddress, width: side, height: side, bitsPerComponent: 8, bytesPerRow: side * 4,
                                      space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return false }
            ctx.draw(image, in: CGRect(x: 0, y: 0, width: side, height: side))
            return true
        }
        guard ok else { return nil }
        // Un-premultiply, because libwebp wants straight alpha.
        var i = 0
        while i < px.count {
            let a = Int(px[i + 3])
            if a > 0 && a < 255 {
                px[i] = UInt8(min(255, Int(px[i]) * 255 / a)); px[i + 1] = UInt8(min(255, Int(px[i + 1]) * 255 / a)); px[i + 2] = UInt8(min(255, Int(px[i + 2]) * 255 / a))
            }
            i += 4
        }
        return px
    }

    static func encodeStill(_ image: CGImage, quality: Float) -> Data? {
        guard let px = rgba(image) else { return nil }
        var out: UnsafeMutablePointer<UInt8>?
        let n = px.withUnsafeBufferPointer { WebPEncodeRGBA($0.baseAddress, Int32(side), Int32(side), Int32(side * 4), quality, &out) }
        guard n > 0, let out else { return nil }
        defer { WebPFree(out) }
        return Data(bytes: out, count: n)
    }

    /// Animated WebP with inter-frame coding, every frame [frameMs] long.
    static func encodeAnimated(_ frames: [CGImage], frameMs: Int, quality: Float) -> Data? {
        var opts = WebPAnimEncoderOptions()
        guard WebPAnimEncoderOptionsInit(&opts) != 0 else { return nil }
        opts.anim_params.loop_count = 0
        var cfg = WebPConfig()
        guard WebPConfigInit(&cfg) != 0 else { return nil }
        cfg.quality = quality
        cfg.method = 4
        cfg.lossless = 0
        guard let enc = WebPAnimEncoderNew(Int32(side), Int32(side), &opts) else { return nil }
        defer { WebPAnimEncoderDelete(enc) }

        for (i, f) in frames.enumerated() {
            guard let px = rgba(f) else { return nil }
            var pic = WebPPicture()
            guard WebPPictureInit(&pic) != 0 else { return nil }
            pic.use_argb = 1; pic.width = Int32(side); pic.height = Int32(side)
            let imported = px.withUnsafeBufferPointer { WebPPictureImportRGBA(&pic, $0.baseAddress, Int32(side * 4)) }
            defer { WebPPictureFree(&pic) }
            guard imported != 0, WebPAnimEncoderAdd(enc, &pic, Int32(i * frameMs), &cfg) != 0 else { return nil }
        }
        guard WebPAnimEncoderAdd(enc, nil, Int32(frames.count * frameMs), nil) != 0 else { return nil }
        var data = WebPData()
        WebPDataInit(&data)
        guard WebPAnimEncoderAssemble(enc, &data) != 0 else { return nil }
        defer { WebPDataClear(&data) }
        return Data(bytes: data.bytes, count: data.size)
    }

    struct Info { let frames: Int; let durationMs: Int; let minFrameMs: Int; let width: Int; let height: Int; let animated: Bool }

    /// Frame count and timing read back with libwebp's own demuxer, the way WhatsApp's checker will.
    static func info(_ data: Data) -> Info? {
        data.withUnsafeBytes { raw -> Info? in
            guard let base = raw.bindMemory(to: UInt8.self).baseAddress else { return nil }
            var wd = WebPData(bytes: base, size: data.count)
            guard let demux = WebPDemux(&wd) else { return nil }
            defer { WebPDemuxDelete(demux) }
            let n = Int(WebPDemuxGetI(demux, WEBP_FF_FRAME_COUNT))
            let flags = WebPDemuxGetI(demux, WEBP_FF_FORMAT_FLAGS)
            var total = 0, minMs = Int.max
            var iter = WebPIterator()
            if WebPDemuxGetFrame(demux, 1, &iter) != 0 {
                repeat { total += Int(iter.duration); minMs = min(minMs, Int(iter.duration)) } while WebPDemuxNextFrame(&iter) != 0
                WebPDemuxReleaseIterator(&iter)
            }
            return Info(frames: n, durationMs: total, minFrameMs: n == 0 ? 0 : minMs,
                        width: Int(WebPDemuxGetI(demux, WEBP_FF_CANVAS_WIDTH)), height: Int(WebPDemuxGetI(demux, WEBP_FF_CANVAS_HEIGHT)),
                        animated: flags & UInt32(ANIMATION_FLAG.rawValue) != 0)
        }
    }

    /// Frames (scaled to [maxSide]) and each frame's length in ms, for showing the sticker moving.
    static func decode(_ data: Data, maxSide: Int = 256) -> [(image: CGImage, ms: Int)] {
        data.withUnsafeBytes { raw -> [(CGImage, Int)] in
            guard let base = raw.bindMemory(to: UInt8.self).baseAddress else { return [] }
            var wd = WebPData(bytes: base, size: data.count)
            var opts = WebPAnimDecoderOptions()
            guard WebPAnimDecoderOptionsInit(&opts) != 0 else { return [] }
            opts.color_mode = MODE_rgbA
            guard let dec = WebPAnimDecoderNew(&wd, &opts) else { return [] }
            defer { WebPAnimDecoderDelete(dec) }
            var info = WebPAnimInfo()
            WebPAnimDecoderGetInfo(dec, &info)
            let w = Int(info.canvas_width), h = Int(info.canvas_height)
            var frames: [(CGImage, Int)] = []
            var prev: Int32 = 0
            while WebPAnimDecoderHasMoreFrames(dec) != 0 {
                var buf: UnsafeMutablePointer<UInt8>?
                var ts: Int32 = 0
                guard WebPAnimDecoderGetNext(dec, &buf, &ts) != 0, let buf else { break }
                let src = CGContext(data: buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
                                    space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)
                guard let full = src?.makeImage(),
                      let dst = CGContext(data: nil, width: maxSide, height: maxSide, bitsPerComponent: 8, bytesPerRow: 0,
                                          space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { break }
                dst.draw(full, in: CGRect(x: 0, y: 0, width: maxSide, height: maxSide))
                if let small = dst.makeImage() { frames.append((small, max(8, Int(ts - prev)))) }
                prev = ts
            }
            return frames
        }.map { (image: $0.0, ms: $0.1) }
    }
}
