import SwiftUI

struct PackView: View {
    @EnvironmentObject var store: PackStore
    @Environment(\.dismiss) private var dismiss
    let packID: String
    @StateObject private var sound = SoundPlayer()
    @State private var restarts: [String: Int] = [:]
    @State private var adding = false
    @State private var message: String?
    @State private var askDeletePack = false
    @State private var askDeleteSticker: Sticker?

    var body: some View {
        if let pack = store.pack(packID) {
            VStack(spacing: 0) {
                ScrollView {
                    Text(tr("stickers_count", pack.stickers.count) + " · " + tr("tap_hint")).font(.footnote).foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 16).padding(.top, 8)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                        ForEach(pack.stickers) { s in
                            ZStack(alignment: .bottomTrailing) {
                                Group {
                                    if pack.animated { AnimatedWebPView(url: store.file(pack.id, s.image), restart: restarts[s.image] ?? 0) }
                                    else { AsyncStillView(url: store.file(pack.id, s.image)) }
                                }.padding(6)
                                if s.sound != nil {
                                    Image(systemName: "speaker.wave.2.fill").font(.caption2).foregroundStyle(.white).padding(5)
                                        .background(Color.accentColor, in: Circle()).padding(4).accessibilityLabel(tr("sound_badge"))
                                }
                            }
                            .aspectRatio(1, contentMode: .fit)
                            .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
                            .onTapGesture {
                                restarts[s.image, default: 0] += 1   // picture and sound start together
                                if let w = s.preview { sound.play(url: store.file(pack.id, w)) }
                            }
                            .contextMenu { Button(tr("delete"), role: .destructive) { askDeleteSticker = s } }
                        }
                    }.padding(12)
                }
                VStack(spacing: 8) {
                    if let message { Text(message).foregroundStyle(.red).font(.footnote).frame(maxWidth: .infinity, alignment: .leading) }
                    else if pack.stickers.count < Pack.minStickers { Text(tr("need_more", Pack.minStickers - pack.stickers.count)).font(.footnote).frame(maxWidth: .infinity, alignment: .leading) }
                    else if pack.stickers.contains(where: { $0.sound != nil }) { Text(tr("whatsapp_note")).font(.footnote).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading) }
                    Button { adding = true } label: { Label(pack.stickers.count < Pack.maxStickers ? tr("add_sticker") : tr("pack_full"), systemImage: "plus").frame(maxWidth: .infinity) }
                        .buttonStyle(.bordered).disabled(pack.stickers.count >= Pack.maxStickers)
                    Button {
                        message = nil
                        do { try WhatsApp.send(pack, store: store) } catch { message = error.localizedDescription }
                    } label: { Text(tr("add_to_whatsapp")).frame(maxWidth: .infinity) }
                        .buttonStyle(.borderedProminent).disabled(pack.stickers.count < Pack.minStickers)
                }.padding(16).background(.bar)
            }
            .navigationTitle(pack.name).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(role: .destructive) { askDeletePack = true } label: { Image(systemName: "trash") } } }
            .navigationDestination(isPresented: $adding) {
                if pack.animated { VideoEditorView(packID: pack.id) } else { StillEditorView(packID: pack.id) }
            }
            .confirmationDialog(tr("delete_pack_q"), isPresented: $askDeletePack, titleVisibility: .visible) {
                Button(tr("delete"), role: .destructive) { store.delete(pack.id); dismiss() }
            }
            .confirmationDialog(tr("delete_sticker_q"), isPresented: Binding(get: { askDeleteSticker != nil }, set: { if !$0 { askDeleteSticker = nil } }), titleVisibility: .visible) {
                Button(tr("delete"), role: .destructive) { if let s = askDeleteSticker { store.removeSticker(pack.id, image: s.image) }; askDeleteSticker = nil }
            }
            .onDisappear { sound.stop() }
        }
    }
}
