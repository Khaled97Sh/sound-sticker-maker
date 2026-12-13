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
                    VStack(alignment: .leading, spacing: Theme.Space.sm) {
                        HStack {
                            Text(tr("stickers_count", pack.stickers.count)).font(.brandTitle).foregroundStyle(Theme.text)
                            Spacer()
                            if pack.stickers.contains(where: { $0.sound != nil }) { SoundBadge(size: 22) }
                        }
                        ProgressView(value: Double(pack.stickers.count), total: Double(Pack.maxStickers)).tint(Theme.primary)
                        Text(tr("tap_hint")).font(.brandCaption).foregroundStyle(Theme.textSecondary)
                    }.padding(.horizontal, Theme.Space.lg).padding(.top, Theme.Space.lg)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: Theme.Space.md), count: 3), spacing: Theme.Space.md) {
                        ForEach(pack.stickers) { s in
                            ZStack(alignment: .bottomTrailing) {
                                Group {
                                    if pack.animated { AnimatedWebPView(url: store.file(pack.id, s.image), restart: restarts[s.image] ?? 0) }
                                    else { AsyncStillView(url: store.file(pack.id, s.image)) }
                                }.padding(8)
                                if s.sound != nil { SoundBadge(size: 24).padding(6) }
                            }
                            .aspectRatio(1, contentMode: .fit)
                            .background(Theme.tile, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
                            .onTapGesture {
                                restarts[s.image, default: 0] += 1   // picture and sound start together
                                if let w = s.preview { sound.play(url: store.file(pack.id, w)) }
                            }
                            .contextMenu { Button(tr("delete"), role: .destructive) { askDeleteSticker = s } }
                        }
                        if pack.stickers.count < Pack.maxStickers {
                            Button { adding = true } label: {
                                Image(systemName: "plus").font(.title.weight(.semibold)).foregroundStyle(Theme.primary)
                                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                                    .aspectRatio(1, contentMode: .fit)
                                    .overlay(RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous).stroke(Theme.primary, style: StrokeStyle(lineWidth: 2, dash: [7, 5])))
                            }.accessibilityLabel(tr("add_sticker"))
                        }
                    }.padding(Theme.Space.lg)
                }
                VStack(spacing: Theme.Space.md) {
                    if let message { StatusBanner(tone: .error, text: message) }
                    else if pack.stickers.count < Pack.minStickers { StatusBanner(tone: .info, text: tr("need_more", Pack.minStickers - pack.stickers.count)) }
                    else if pack.stickers.contains(where: { $0.sound != nil }) { StatusBanner(tone: .info, text: tr("whatsapp_note")) }
                    if pack.stickers.count >= Pack.minStickers {
                        Button {
                            message = nil
                            do { try WhatsApp.send(pack, store: store) } catch { message = error.localizedDescription }
                        } label: { Label(tr("add_to_whatsapp"), systemImage: "paperplane.fill") }
                            .buttonStyle(.brandPrimary)
                        if pack.stickers.count >= Pack.maxStickers { StatusBanner(tone: .info, text: tr("pack_full")) }
                    } else {
                        Button { adding = true } label: { Label(tr("add_sticker"), systemImage: "plus") }
                            .buttonStyle(.brandPrimary)
                        Button {} label: { Label(tr("add_to_whatsapp"), systemImage: "paperplane.fill") }
                            .buttonStyle(.brandOutline).disabled(true)
                    }
                }
                .padding(Theme.Space.lg)
                .barBackground()
            }
            .screenBackground()
            .navigationTitle(pack.name).navigationBarTitleDisplayMode(.inline).brandNavBar()
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    if pack.stickers.count < Pack.maxStickers { Button { adding = true } label: { Image(systemName: "plus") }.accessibilityLabel(tr("add_sticker")) }
                    Button(role: .destructive) { askDeletePack = true } label: { Image(systemName: "trash") }.accessibilityLabel(tr("delete"))
                }
            }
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
