import SwiftUI

struct HomeView: View {
    @EnvironmentObject var store: PackStore
    @State private var creating = false
    @State private var settings = false
    @State private var path: [String] = []

    var body: some View {
        NavigationStack(path: $path) {
            Group {
                if store.packs.isEmpty {
                    Text(tr("empty_home")).multilineTextAlignment(.center).font(.title3).padding(32).frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    ScrollView {
                        LazyVStack(spacing: 12) {
                            ForEach(store.packs) { p in
                                NavigationLink(value: p.id) { PackCard(pack: p) }.buttonStyle(.plain)
                            }
                        }.padding(16)
                    }
                }
            }
            .navigationTitle(tr("packs_title"))
            .navigationDestination(for: String.self) { PackView(packID: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button { settings = true } label: { Image(systemName: "gearshape") }.accessibilityLabel(tr("settings")) }
                ToolbarItem(placement: .topBarTrailing) { Button { creating = true } label: { Image(systemName: "plus") }.accessibilityLabel(tr("new_pack")) }
            }
            .sheet(isPresented: $creating) {
                NewPackSheet { name, publisher, animated in
                    creating = false
                    path.append(store.create(name: name, publisher: publisher, animated: animated).id)
                } cancel: { creating = false }
            }
            .sheet(isPresented: $settings) { LanguageSheet(first: false) { settings = false } }
        }
    }
}

struct PackCard: View {
    @EnvironmentObject var store: PackStore
    let pack: Pack
    var body: some View {
        HStack(spacing: 14) {
            Group {
                if let s = pack.stickers.first {
                    if pack.animated { AnimatedWebPView(url: store.file(pack.id, s.image)) }
                    else { AsyncStillView(url: store.file(pack.id, s.image)) }
                } else { Image(systemName: "face.smiling").font(.title).foregroundStyle(.secondary) }
            }.frame(width: 56, height: 56)
            VStack(alignment: .leading, spacing: 2) {
                Text(pack.name).font(.headline)
                Text(pack.publisher).font(.footnote).foregroundStyle(.secondary)
                Text(tr("stickers_count", pack.stickers.count)).font(.footnote).foregroundStyle(.secondary)
            }
            Spacer()
            if pack.stickers.contains(where: { $0.sound != nil }) { Image(systemName: "speaker.wave.2.fill").foregroundStyle(Color.accentColor) }
        }
        .padding(16).background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 16))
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
                TextField(tr("pack_name"), text: $name)
                TextField(tr("publisher"), text: $publisher)
                Picker("", selection: $animated) {
                    Text(tr("kind_video")).tag(true)
                    Text(tr("kind_still")).tag(false)
                }.pickerStyle(.segmented)
                Text(tr("kind_note")).font(.footnote).foregroundStyle(.secondary)
            }
            .navigationTitle(tr("new_pack")).navigationBarTitleDisplayMode(.inline)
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
