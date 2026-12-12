import UIKit

/// Sends a pack to WhatsApp through the pasteboard, the way WhatsApp's iOS sticker guide describes.
enum WhatsApp {
    static let pasteboardType = "net.whatsapp.third-party.sticker-pack"

    static var installed: Bool { UIApplication.shared.canOpenURL(URL(string: "whatsapp://")!) }

    enum Failure: LocalizedError {
        case notInstalled, notReady(String), badSound(String)
        var errorDescription: String? {
            switch self {
            case .notInstalled: return L10n.t("no_whatsapp")
            case .notReady(let m): return m
            case .badSound(let m): return L10n.t("err_audio", m)
            }
        }
    }

    /// Builds the pack JSON (images and sounds as base64) and opens WhatsApp's add-pack screen.
    @MainActor
    static func send(_ pack: Pack, store: PackStore) throws {
        guard installed else { throw Failure.notInstalled }
        guard pack.stickers.count >= Pack.minStickers else { throw Failure.notReady(L10n.t("need_more", Pack.minStickers - pack.stickers.count)) }

        var stickers: [[String: Any]] = []
        var firstImage: Data?
        for s in pack.stickers {
            guard let img = try? Data(contentsOf: store.file(pack.id, s.image)) else { throw Failure.notReady(s.image) }
            firstImage = firstImage ?? img
            var d: [String: Any] = ["image_data": img.base64EncodedString(), "emojis": s.emojis, "accessibility_text": ""]
            if let name = s.sound {
                guard let snd = try? Data(contentsOf: store.file(pack.id, name)) else { throw Failure.badSound(name) }
                let c = OggOpus.check(snd)   // one bad sound makes WhatsApp reject the whole pack
                guard c.ok else { throw Failure.badSound(c.problem ?? name) }
                d["sound_data"] = snd.base64EncodedString()
            }
            stickers.append(d)
        }
        guard let tray = firstImage.flatMap({ StickerImage.tray(fromWebP: $0) }) else { throw Failure.notReady("tray") }

        var json: [String: Any] = [
            "identifier": pack.id, "name": pack.name, "publisher": pack.publisher,
            "tray_image": tray.base64EncodedString(), "stickers": stickers,
        ]
        if pack.animated { json["animated_sticker_pack"] = true }
        let data = try JSONSerialization.data(withJSONObject: json, options: [])
        // WhatsApp reads it within a minute and it never leaves this phone.
        UIPasteboard.general.setItems([[pasteboardType: data]], options: [.localOnly: true, .expirationDate: Date().addingTimeInterval(60)])
        DispatchQueue.main.async { UIApplication.shared.open(URL(string: "whatsapp://stickerPack")!) }
    }
}
