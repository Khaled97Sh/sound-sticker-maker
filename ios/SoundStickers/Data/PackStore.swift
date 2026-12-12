import Foundation

/// Packs live in Documents/packs/<id>/: pack.json, s_<n>.webp, s_<n>.opus, s_<n>.wav. Plain files, no database.
final class PackStore: ObservableObject {
    @Published private(set) var packs: [Pack] = []
    private let root: URL

    init() {
        root = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("packs")
        try? FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        reload()
    }

    func dir(_ id: String) -> URL { root.appendingPathComponent(id) }
    func file(_ id: String, _ name: String) -> URL { dir(id).appendingPathComponent(name) }
    func pack(_ id: String) -> Pack? { packs.first { $0.id == id } }

    func reload() {
        let dirs = (try? FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: nil)) ?? []
        packs = dirs.compactMap { d in
            (try? Data(contentsOf: d.appendingPathComponent("pack.json"))).flatMap { try? JSONDecoder().decode(Pack.self, from: $0) }
        }.sorted { $0.id > $1.id }
    }

    @discardableResult
    func create(name: String, publisher: String, animated: Bool) -> Pack {
        var id = "pack_\(Int(Date().timeIntervalSince1970 * 1000))"
        while FileManager.default.fileExists(atPath: dir(id).path) { id += "_" }
        let p = Pack(id: id, name: name.trimmingCharacters(in: .whitespaces), publisher: publisher.trimmingCharacters(in: .whitespaces),
                     animated: animated, stickers: [], nextIndex: 1)
        try? FileManager.default.createDirectory(at: dir(id), withIntermediateDirectories: true)
        save(p)
        return p
    }

    func addSticker(_ id: String, webp: Data, opus: Data?, wav: Data?, emojis: [String]) throws {
        guard var p = pack(id) else { return }
        precondition(p.stickers.count < Pack.maxStickers)
        let n = p.nextIndex
        let s = Sticker(image: "s_\(n).webp", sound: opus == nil ? nil : "s_\(n).opus", preview: wav == nil ? nil : "s_\(n).wav", emojis: emojis)
        try webp.write(to: file(id, s.image))
        if let opus, let name = s.sound { try opus.write(to: file(id, name)) }
        if let wav, let name = s.preview { try wav.write(to: file(id, name)) }
        p.stickers.append(s); p.nextIndex = n + 1
        save(p)
    }

    func removeSticker(_ id: String, image: String) {
        guard var p = pack(id), let s = p.stickers.first(where: { $0.image == image }) else { return }
        for name in [s.image, s.sound, s.preview].compactMap({ $0 }) { try? FileManager.default.removeItem(at: file(id, name)) }
        p.stickers.removeAll { $0.image == image }
        save(p)
    }

    func delete(_ id: String) {
        try? FileManager.default.removeItem(at: dir(id))
        reload()
    }

    private func save(_ p: Pack) {
        if let d = try? JSONEncoder().encode(p) { try? d.write(to: file(p.id, "pack.json"), options: .atomic) }
        reload()
    }
}
