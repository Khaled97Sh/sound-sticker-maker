import Foundation

struct Sticker: Codable, Identifiable, Equatable {
    var image: String          // s_<n>.webp
    var sound: String?         // s_<n>.opus (what WhatsApp gets)
    var preview: String?       // s_<n>.wav (what the app plays: iOS cannot play Ogg Opus)
    var emojis: [String]
    var id: String { image }
}

struct Pack: Codable, Identifiable, Equatable {
    var id: String
    var name: String
    var publisher: String
    var animated: Bool
    var stickers: [Sticker]
    var nextIndex: Int

    static let minStickers = 3
    static let maxStickers = 30
}
