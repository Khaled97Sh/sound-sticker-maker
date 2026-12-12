import UIKit

/// Turns photos and text into 512x512 stickers that pass WhatsApp's image rules.
enum StickerImage {
    static let side = 512
    static let maxStatic = 100 * 1024
    private static let margin: CGFloat = 16

    /// Fits the picture inside a transparent square with a small margin.
    static func fit(_ image: UIImage) -> CGImage? {
        let r = UIGraphicsImageRendererFormat(); r.scale = 1; r.opaque = false
        let out = UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: r).image { _ in
            let box = CGFloat(side) - 2 * margin
            let s = min(box / image.size.width, box / image.size.height)
            let w = image.size.width * s, h = image.size.height * s
            image.draw(in: CGRect(x: (CGFloat(side) - w) / 2, y: (CGFloat(side) - h) / 2, width: w, height: h))
        }
        return out.cgImage
    }

    /// Big outlined text or emoji on a transparent square, sized to fill it.
    static func text(_ text: String, color: UIColor) -> CGImage? {
        let r = UIGraphicsImageRendererFormat(); r.scale = 1; r.opaque = false
        let box = CGFloat(side) - 2 * margin - 16
        let outline: UIColor = color.isLight ? .black : .white
        let para = NSMutableParagraphStyle(); para.alignment = .center
        var size: CGFloat = 220
        func attrs(_ size: CGFloat) -> [NSAttributedString.Key: Any] {
            [.font: UIFont.systemFont(ofSize: size, weight: .heavy), .foregroundColor: color, .strokeColor: outline,
             .strokeWidth: -size / 14, .paragraphStyle: para]
        }
        var rect = CGRect.zero
        while true {
            rect = (text as NSString).boundingRect(with: CGSize(width: box, height: .greatestFiniteMagnitude),
                                                   options: [.usesLineFragmentOrigin], attributes: attrs(size), context: nil)
            if (rect.height <= box && rect.width <= box) || size <= 24 { break }
            size *= 0.9
        }
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: r).image { _ in
            let h = ceil(rect.height)
            (text as NSString).draw(with: CGRect(x: (CGFloat(side) - box) / 2, y: (CGFloat(side) - h) / 2, width: box, height: h),
                                    options: [.usesLineFragmentOrigin], attributes: attrs(size), context: nil)
        }.cgImage
    }

    /// WebP at the best quality that still fits in 100 KB.
    static func webp(_ image: CGImage) -> Data? {
        var q: Float = 92
        while true {
            guard let d = WebP.encodeStill(image, quality: q) else { return nil }
            if d.count <= maxStatic || q <= 10 { return d }
            q -= 8
        }
    }

    /// The 96x96 PNG WhatsApp wants as the pack's icon, under 50 KB, made from a sticker's first frame.
    static func tray(fromWebP data: Data) -> Data? {
        guard let first = WebP.decode(data, maxSide: 96).first?.image else { return nil }
        let r = UIGraphicsImageRendererFormat(); r.scale = 1
        return UIGraphicsImageRenderer(size: CGSize(width: 96, height: 96), format: r).image { _ in
            UIImage(cgImage: first).draw(in: CGRect(x: 0, y: 0, width: 96, height: 96))
        }.pngData()
    }
}

private extension UIColor {
    var isLight: Bool {
        var w: CGFloat = 0, a: CGFloat = 0
        if getWhite(&w, alpha: &a) { return w > 0.5 }
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0
        getRed(&r, green: &g, blue: &b, alpha: &a)
        return 0.299 * r + 0.587 * g + 0.114 * b > 0.5
    }
}
