import SwiftUI

@main
struct SoundStickersApp: App {
    @AppStorage(L10n.key) private var lang = ""
    @StateObject private var store = PackStore()
    @State private var asking = L10n.isFirstRun

    var body: some Scene {
        WindowGroup {
            HomeView()
                .environmentObject(store)
                .id(L10n.code)   // rebuild every screen when the language changes
                .environment(\.layoutDirection, L10n.code == "en" ? .leftToRight : .rightToLeft)
                .environment(\.locale, Locale(identifier: L10n.code))
                .tint(Color(red: 0.42, green: 0.30, blue: 0.95))
                // Shown once, before anything else, and cannot be skipped.
                .sheet(isPresented: $asking) { LanguageSheet(first: true) { asking = false }.interactiveDismissDisabled() }
        }
    }
}
