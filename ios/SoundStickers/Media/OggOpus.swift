import Foundation

/// Our own Ogg Opus writer and checker (RFC 7845), the same layout as the Android app:
/// "OggS" at 0, "OpusHead" at 28, duration = (last granule - pre-skip) / 48000.
enum OggOpus {
    static let rate = 48_000
    static let maxBytes = 1_000_000
    static let maxMs = 10_000

    struct Check { let ok: Bool; let durationMs: Int; let problem: String? }

    static func write(packets: [Data], preSkip: Int, pcmSamples: Int, serial: UInt32 = 0x5353_5431) -> Data {
        var out = Data()
        var seq: UInt32 = 0
        out.append(page([opusHead(preSkip)], granule: 0, serial: serial, seq: seq, flags: 0x02)); seq += 1
        out.append(page([opusTags()], granule: 0, serial: serial, seq: seq, flags: 0)); seq += 1

        let endGranule = preSkip + pcmSamples
        var granule = 0
        var pending: [Data] = []
        var segs = 0
        var bytes = 0
        func flush(last: Bool) {
            let g = last ? max(0, min(granule, endGranule)) : granule
            out.append(page(pending, granule: g, serial: serial, seq: seq, flags: last ? 0x04 : 0)); seq += 1
            pending = []; segs = 0; bytes = 0
        }
        for (i, p) in packets.enumerated() {
            let need = p.count / 255 + 1
            if segs + need > 255 || (!pending.isEmpty && bytes > 4000) { flush(last: false) }
            pending.append(p); segs += need; bytes += p.count
            granule += packetSamples(p)
            if i == packets.count - 1 { flush(last: true) }
        }
        if packets.isEmpty { flush(last: true) }
        return out
    }

    private static func opusHead(_ preSkip: Int) -> Data {
        var b = Data("OpusHead".utf8)
        b.append(1); b.append(1)                                   // version, mono
        b.append(contentsOf: le16(preSkip))
        b.append(contentsOf: le32(UInt32(rate)))                   // input rate
        b.append(contentsOf: le16(0)); b.append(0)                 // gain, mapping family 0
        return b
    }

    private static func opusTags() -> Data {
        let vendor = Data("SoundStickers".utf8)
        var b = Data("OpusTags".utf8)
        b.append(contentsOf: le32(UInt32(vendor.count))); b.append(vendor)
        b.append(contentsOf: le32(0))
        return b
    }

    private static func page(_ packets: [Data], granule: Int, serial: UInt32, seq: UInt32, flags: UInt8) -> Data {
        var table: [UInt8] = []
        for p in packets {
            var n = p.count
            while n >= 255 { table.append(255); n -= 255 }
            table.append(UInt8(n))
        }
        var h = Data("OggS".utf8)
        h.append(0); h.append(flags)
        var g = UInt64(bitPattern: Int64(granule))
        for _ in 0..<8 { h.append(UInt8(g & 0xFF)); g >>= 8 }
        h.append(contentsOf: le32(serial)); h.append(contentsOf: le32(seq))
        h.append(contentsOf: [0, 0, 0, 0])                         // CRC, filled below
        h.append(UInt8(table.count)); h.append(contentsOf: table)
        for p in packets { h.append(p) }
        let crcValue = crc(h)
        h.replaceSubrange(22..<26, with: le32(crcValue))
        return h
    }

    /// Samples at 48 kHz in one Opus packet, from its TOC byte (RFC 6716, 3.1).
    static func packetSamples(_ p: Data) -> Int {
        guard let toc = p.first.map(Int.init) else { return 0 }
        let config = toc >> 3
        let frame: Int
        switch config {
        case 0..<12: frame = [480, 960, 1920, 2880][config & 3]
        case 12..<16: frame = [480, 960][config & 1]
        default: frame = [120, 240, 480, 960][config & 3]
        }
        let frames: Int
        switch toc & 3 {
        case 0: frames = 1
        case 1, 2: frames = 2
        default: frames = p.count > 1 ? Int(p[p.startIndex + 1] & 0x3F) : 0
        }
        return frame * frames
    }

    private static let crcTable: [UInt32] = (0..<256).map { i in
        var r = UInt32(i) << 24
        for _ in 0..<8 { r = (r & 0x8000_0000) != 0 ? (r << 1) ^ 0x04C1_1DB7 : r << 1 }
        return r
    }

    static func crc(_ data: Data) -> UInt32 {
        var c: UInt32 = 0
        for b in data { c = (c << 8) ^ crcTable[Int(((c >> 24) ^ UInt32(b)) & 0xFF)] }
        return c
    }

    private static func le16(_ v: Int) -> [UInt8] { [UInt8(v & 0xFF), UInt8((v >> 8) & 0xFF)] }
    private static func le32(_ v: UInt32) -> [UInt8] { (0..<4).map { UInt8((v >> (8 * UInt32($0))) & 0xFF) } }

    /// Same rules as WhatsApp's validator: size, "OggS", "OpusHead" at 28, 0 < duration <= 10 s.
    static func check(_ d: Data) -> Check {
        let b = [UInt8](d)
        if b.isEmpty { return Check(ok: false, durationMs: 0, problem: "empty") }
        if b.count > maxBytes { return Check(ok: false, durationMs: 0, problem: "larger than 1 MB") }
        if b.count < 47 || String(decoding: b[0..<4], as: UTF8.self) != "OggS" || String(decoding: b[28..<36], as: UTF8.self) != "OpusHead" {
            return Check(ok: false, durationMs: 0, problem: "not Ogg Opus")
        }
        let preSkip = Int(b[38]) | (Int(b[39]) << 8)
        var at = 0, last = -1
        while at + 27 <= b.count, String(decoding: b[at..<at + 4], as: UTF8.self) == "OggS" {
            let nSeg = Int(b[at + 26])
            if at + 27 + nSeg > b.count { return Check(ok: false, durationMs: 0, problem: "cut page") }
            var body = 0
            for k in 0..<nSeg { body += Int(b[at + 27 + k]) }
            let next = at + 27 + nSeg + body
            if next > b.count { return Check(ok: false, durationMs: 0, problem: "cut page") }
            last = at; at = next
        }
        if last < 0 || at != b.count { return Check(ok: false, durationMs: 0, problem: "broken Ogg pages") }
        var granule = 0
        for k in 0..<8 { granule |= Int(b[last + 6 + k]) << (8 * k) }
        let ms = (granule - preSkip) * 1000 / rate
        if ms <= 0 { return Check(ok: false, durationMs: ms, problem: "no sound") }
        if ms > maxMs { return Check(ok: false, durationMs: ms, problem: "longer than 10 seconds") }
        return Check(ok: true, durationMs: ms, problem: nil)
    }
}
