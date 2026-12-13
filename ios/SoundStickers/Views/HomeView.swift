import SwiftUI

struct HomeView: View {
    @EnvironmentObject var store: PackStore
    @State private var creating = false
    @State private var settings = false
    @State private var path: [String] = []

    var body: some View {
        NavigationStack(path: $path) {
            VStack(spacing: 0) {
                header
                if store.packs.isEmpty {
                    VStack(spacing: Theme.Space.md) {
                        Spacer()
                        EmptyIllustration()
                        Text(tr("empty_title")).font(.brandHeadline).foregroundStyle(Theme.text)
                        Text(tr("empty_home")).font(.brandBody).foregroundStyle(Theme.textSecondary).multilineTextAlignment(.center)
                        Button { creating = true } label: { Label(tr("new_pack"), systemImage: "plus") }
                            .buttonStyle(.brandPrimary).padding(.top, Theme.Space.md)
                        Spacer()
                    }.padding(.horizontal, Theme.Space.xxl)
                } else {
                    ScrollView {
                        LazyVStack(spacing: Theme.Space.md) {
                            ForEach(store.packs) { p in
                                NavigationLink(value: p.id) { PackCard(pack: p) }.buttonStyle(.plain)
                            }
                        }.padding(Theme.Space.lg)
                    }
                    Button { creating = true } label: { Label(tr("new_pack"), systemImage: "plus") }
                        .buttonStyle(.brandPrimary).padding(Theme.Space.lg)
                }
            }
            .screenBackground()
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: String.self) { PackView(packID: $0) }
            .sheet(isPresented: $creating) {
                NewPackSheet { name, publisher, animated in
                    creating = false
                    path.append(store.create(name: name, publisher: publisher, animated: animated).id)
                } cancel: { creating = false }
            }
            .sheet(isPresented: $settings) { LanguageSheet(first: false) { settings = false } }
        }
    }

    /// Midnight gradient header with the logo, the title and the settings button.
    private var header: some View {
        HStack(spacing: Theme.Space.md) {
            BrandMark(size: 44)
            Text(tr("packs_title")).font(.brandHeadline).foregroundStyle(.white)
            Spacer()
            Button { settings = true } label: {
                Image(systemName: "gearshape.fill").font(.title3).foregroundStyle(.white).frame(width: 48, height: 48)
            }.accessibilityLabel(tr("settings"))
        }
        .padding(.horizontal, Theme.Space.lg).padding(.bottom, Theme.Space.lg).padding(.top, Theme.Space.sm)
        .frame(maxWidth: .infinity)
        .background(
            UnevenRoundedRectangle(bottomLeadingRadius: 28, bottomTrailingRadius: 28, style: .continuous)
                .fill(Theme.headerGradient).ignoresSafeArea(edges: .top)
        )
    }
}

struct PackCard: View {
    @EnvironmentObject var store: PackStore
    let pack: Pack
    var body: some View {
        HStack(spacing: Theme.Space.lg) {
            StickerTile {
                if let s = pack.stickers.first {
                    if pack.animated { AnimatedWebPView(url: store.file(pack.id, s.image)) }
                    else { AsyncStillView(url: store.file(pack.id, s.image)) }
                } else { Image(systemName: "face.smiling").font(.title).foregroundStyle(Theme.textSecondary) }
            }.frame(width: 68, height: 68)
            VStack(alignment: .leading, spacing: 2) {
                Text(pack.name).font(.brandTitle).foregroundStyle(Theme.text).lineLimit(1)
                Text(pack.publisher).font(.footnote).foregroundStyle(Theme.textSecondary).lineLimit(1)
                HStack(spacing: Theme.Space.sm) {
                    Text(tr("stickers_count", pack.stickers.count)).font(.caption.weight(.medium)).foregroundStyle(Theme.primary)
                    if pack.stickers.contains(where: { $0.sound != nil }) { SoundBadge(size: 20) }
                }
            }
            Spacer()
            // "forward" mirrors by itself: points right in English, left in Arabic.
            Image(systemName: "chevron.forward").foregroundStyle(Theme.outline)
        }
        .padding(Theme.Space.md)
        .brandCard()
    }
}

/// A still WebP (or its first frame) from a file.
struct AsyncStillView: View {
    let url: URL
    var body: some View {
        if let d = try? Data(contentsOf: url), let img = UIImage(data: d) { Image(uiImage: img).resizable().scaledToFit() } else { Color.clear }
    }
}

struct NewPackSheet: View {
    let create: (String, String, Bool) -> Void
    let cancel: () -> Void
    @State private var name = ""
    @State private var publisher = ""
    @State private var animated = true

    var body: some View {
        NavigationStack {
            Form {
                TextField(tr("pack_name"), text: $name).listRowBackground(Theme.surface)
                TextField(tr("publisher"), text: $publisher).listRowBackground(Theme.surface)
                Picker("", selection: $animated) {
                    Text(tr("kind_video")).tag(true)
                    Text(tr("kind_still")).tag(false)
                }.pickerStyle(.segmented).listRowBackground(Color.clear)
                Text(tr("kind_note")).font(.footnote).foregroundStyle(Theme.textSecondary).listRowBackground(Color.clear)
            }
            .scrollContentBackground(.hidden).screenBackground()
            .navigationTitle(tr("new_pack")).navigationBarTitleDisplayMode(.inline).brandNavBar()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(tr("cancel"), action: cancel) }
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("create")) { create(String(name.prefix(128)), String(publisher.prefix(128)), animated) }
                        .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || publisher.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }.presentationDetents([.medium])
    }
}
