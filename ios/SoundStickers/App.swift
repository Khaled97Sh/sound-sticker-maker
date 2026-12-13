import SwiftUI

@main
struct SoundStickersApp: App {
    @StateObject private var language = LanguageManager.shared
    @StateObject private var store = PackStore()
    @State private var asking = L10n.isFirstRun

    init() { Theme.configureAppearance() }

    var body: some Scene {
        WindowGroup {
            HomeView()
                .environmentObject(store)
                .id(language.code)   // rebuild every screen when the language changes
                .environment(\.layoutDirection, language.layoutDirection)
                .environment(\.locale, Locale(identifier: language.code))
                .tint(Theme.primary)
                // Shown once, before anything else, and cannot be skipped.
                .sheet(isPresented: $asking) { LanguageSheet(first: true) { asking = false }.interactiveDismissDisabled() }
        }
    }
}
