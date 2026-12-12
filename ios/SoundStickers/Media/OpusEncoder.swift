import AudioToolbox
import Foundation

/// Encodes mono 48 kHz 16-bit samples to Ogg Opus with the phone's own Opus encoder (AudioToolbox).
enum OpusEncoder {
    enum Failure: Error { case unavailable(OSStatus), failed(OSStatus) }

    static func encode(_ samples: [Int16], bitrate: UInt32 = 32_000) throws -> Data {
        var inFmt = AudioStreamBasicDescription(
            mSampleRate: 48_000, mFormatID: kAudioFormatLinearPCM,
            mFormatFlags: kAudioFormatFlagIsSignedInteger | kAudioFormatFlagIsPacked,
            mBytesPerPacket: 2, mFramesPerPacket: 1, mBytesPerFrame: 2,
            mChannelsPerFrame: 1, mBitsPerChannel: 16, mReserved: 0)
        var outFmt = AudioStreamBasicDescription(
            mSampleRate: 48_000, mFormatID: kAudioFormatOpus, mFormatFlags: 0,
            mBytesPerPacket: 0, mFramesPerPacket: 960, mBytesPerFrame: 0,
            mChannelsPerFrame: 1, mBitsPerChannel: 0, mReserved: 0)
        var conv: AudioConverterRef?
        let made = AudioConverterNew(&inFmt, &outFmt, &conv)
        guard made == noErr, let conv else { throw Failure.unavailable(made) }
        defer { AudioConverterDispose(conv) }
        var br = bitrate
        AudioConverterSetProperty(conv, kAudioConverterEncodeBitRate, UInt32(MemoryLayout<UInt32>.size), &br)

        // Encoder delay: how many leading samples the decoder must skip (Ogg "pre-skip").
        var prime = AudioConverterPrimeInfo()
        var primeSize = UInt32(MemoryLayout<AudioConverterPrimeInfo>.size)
        let gotPrime = AudioConverterGetProperty(conv, kAudioConverterPrimeInfo, &primeSize, &prime) == noErr
        let preSkip = gotPrime && prime.leadingFrames > 0 ? Int(prime.leadingFrames) : 312

        final class Source { var samples: [Int16]; var pos = 0; init(_ s: [Int16]) { samples = s } }
        let src = Source(samples)
        var packets: [Data] = []
        let maxPacket = 1500
        var out = [UInt8](repeating: 0, count: maxPacket * 8)

        while true {
            var packetCount: UInt32 = 8
            var descs = [AudioStreamPacketDescription](repeating: AudioStreamPacketDescription(), count: 8)
            var status: OSStatus = noErr
            out.withUnsafeMutableBytes { raw in
                var list = AudioBufferList(mNumberBuffers: 1, mBuffers: AudioBuffer(mNumberChannels: 1, mDataByteSize: UInt32(raw.count), mData: raw.baseAddress))
                status = withUnsafeMutablePointer(to: &packetCount) { pc in
                    AudioConverterFillComplexBuffer(conv, { _, ioNumberDataPackets, ioData, _, userData in
                        let s = Unmanaged<Source>.fromOpaque(userData!).takeUnretainedValue()
                        let want = Int(ioNumberDataPackets.pointee)
                        let left = s.samples.count - s.pos
                        let n = min(want, left)
                        ioNumberDataPackets.pointee = UInt32(n)
                        if n == 0 { ioData.pointee.mBuffers.mDataByteSize = 0; return noErr }
                        // The pointer stays valid until the next call: the array is not changed while encoding.
                        s.samples.withUnsafeBytes { b in
                            ioData.pointee.mBuffers.mData = UnsafeMutableRawPointer(mutating: b.baseAddress!.advanced(by: s.pos * 2))
                        }
                        ioData.pointee.mBuffers.mDataByteSize = UInt32(n * 2)
                        ioData.pointee.mBuffers.mNumberChannels = 1
                        s.pos += n
                        return noErr
                    }, Unmanaged.passUnretained(src).toOpaque(), pc, &list, &descs)
                }
            }
            if status != noErr && packetCount == 0 { throw Failure.failed(status) }
            for i in 0..<Int(packetCount) {
                let d = descs[i]
                packets.append(Data(out[Int(d.mStartOffset)..<Int(d.mStartOffset) + Int(d.mDataByteSize)]))
            }
            if packetCount == 0 || (status != noErr) { break }
        }
        return OggOpus.write(packets: packets, preSkip: preSkip, pcmSamples: samples.count)
    }
}
