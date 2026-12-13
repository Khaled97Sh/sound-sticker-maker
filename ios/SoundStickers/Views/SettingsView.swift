import SwiftUI

private let developerName = "Khaled Shoushara"
private let developerEmail = "k.shoushara@gmail.com"
private let repoURL = "https://github.com/Khaled97Sh/sound-sticker-maker"

/// Language choice and the About page: who made the app and how to reach them.
struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var pickLanguage = false
    private var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "" }

    var body: some View {
        VStack(spacing: 0) {
            header
            ScrollView {
                VStack(spacing: 12) {
                    card {
                        Button { pickLanguage = true } label: {
                            row("globe", tr("language"), L10n.code == "ar" ? "العربية" : "English", tappable: true)
                        }.buttonStyle(.plain)
                    }
                    card {
                        VStack(spacing: 6) {
                            BrandMark(size: 72)
                            Text(tr("app_name")).font(.title3.weight(.bold)).foregroundStyle(Theme.text).multilineTextAlignment(.center)
                            Text(tr("version_x", version)).font(.footnote).foregroundStyle(Theme.textSecondary)
                            Text(tr("about_desc")).font(.subheadline).foregroundStyle(Theme.textSecondary).multilineTextAlignment(.center).padding(.top, 4)
                        }.padding(16).frame(maxWidth: .infinity)
                    }
                    card {
                        VStack(spacing: 0) {
                            row("person.fill", tr("developer"), developerName)
                            Link(destination: URL(string: "mailto:\(developerEmail)")!) { row("envelope.fill", tr("contact"), developerEmail, tappable: true) }
                            Link(destination: URL(string: repoURL)!) { row("chevron.left.forwardslash.chevron.right", tr("open_source"), "GitHub · PolyForm NC", tappable: true) }
                        }
                    }
                }.padding(16)
            }
        }
        .screenBackground()
        .toolbar(.hidden, for: .navigationBar)
        .sheet(isPresented: $pickLanguage) { LanguageSheet(first: false) { pickLanguage = false } }
    }

    /// Same midnight header as the Android page: back arrow at the start edge (it mirrors in Arabic), then the title.
    private var header: some View {
        HStack(spacing: Theme.Space.sm) {
            Button { dismiss() } label: {
                Image(systemName: "chevron.backward").font(.title3.weight(.semibold)).foregroundStyle(.white).frame(width: 48, height: 48)
            }.accessibilityLabel(tr("back"))
            Text(tr("settings")).font(.brandHeadline).foregroundStyle(.white)
            Spacer()
        }
        .padding(.horizontal, Theme.Space.sm).padding(.bottom, Theme.Space.sm).padding(.top, Theme.Space.xs)
        .frame(maxWidth: .infinity)
        .background(Theme.headerGradient.ignoresSafeArea(edges: .top))
    }

    private func card<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        content().frame(maxWidth: .infinity)
            .background(Theme.surface, in: RoundedRectangle(cornerRadius: 20))
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(Theme.outlineVariant, lineWidth: 1))
    }

    private func row(_ icon: String, _ label: String, _ value: String, tappable: Bool = false) -> some View {
        HStack(spacing: 14) {
            Image(systemName: icon).font(.title3).foregroundStyle(Theme.primary).frame(width: 28)
            VStack(alignment: .leading, spacing: 2) {
                Text(label).font(.caption).foregroundStyle(Theme.textSecondary)
                Text(value).font(.body).foregroundStyle(tappable ? Theme.primary : Theme.text)
            }
            Spacer()
        }.padding(.horizontal, 16).padding(.vertical, 12).contentShape(Rectangle())
    }
}
