import SwiftUI
import UIKit

/*
 Sound Stickers design system. Same palette, radii and type scale as Android's Theme.kt.
 Colors are code-defined light/dark pairs (no asset catalog needed), contrast ratios are in docs/design.md.
 */
enum Theme {
    // MARK: Colors (light, dark)
    private static func pair(_ light: UInt32, _ dark: UInt32) -> UIColor {
        UIColor { $0.userInterfaceStyle == .dark ? UIColor(hex: dark) : UIColor(hex: light) }
    }
    static let uiBackground = pair(0xFFF8F0, 0x0A1030)
    static let uiText = pair(0x141330, 0xF5F3FF)
    static let uiPrimary = pair(0x14246B, 0xFFB84D)
    static let uiNavBar = pair(0x18297A, 0x111A4F)

    static let background = Color(uiColor: uiBackground)
    static let surface = Color(uiColor: pair(0xFFFFFF, 0x131B45))
    static let tile = Color(uiColor: pair(0xFFEBD6, 0x1D2757))          // sticker backdrop, chips
    static let primary = Color(uiColor: uiPrimary)                      // navy (light) / amber (dark): links, icons, selection
    static let onPrimary = Color(uiColor: pair(0xFFFFFF, 0x2A1700))
    static let primaryContainer = Color(uiColor: pair(0xE1E7FF, 0x26327A))
    static let onPrimaryContainer = Color(uiColor: pair(0x0B1650, 0xDDE4FF))
    static let text = Color(uiColor: uiText)
    static let textSecondary = Color(uiColor: pair(0x54526E, 0xB6BBDD))
    static let outline = Color(uiColor: pair(0x7C7A93, 0x8089C0))
    static let outlineVariant = Color(uiColor: pair(0xE6DDD2, 0x2C3768))
    static let badge = Color(uiColor: pair(0xC8341F, 0xFF8A5C))         // sound badge disc
    static let onBadge = Color(uiColor: pair(0xFFFFFF, 0x2A0F00))
    static let accent = badge
    static let success = Color(uiColor: pair(0x17734F, 0x5FD3A5))
    static let successContainer = Color(uiColor: pair(0xDDF3E8, 0x12382B))
    static let warning = Color(uiColor: pair(0x6B4A00, 0xFFD25E))
    static let warningContainer = Color(uiColor: pair(0xFFF1CC, 0x3F3010))
    static let error = Color(uiColor: pair(0xB3261E, 0xFF8A80))
    static let errorContainer = Color(uiColor: pair(0xFCE4E2, 0x4A1C1A))
    static let checkerA = Color(uiColor: pair(0xFFF6EC, 0x263168))
    static let checkerB = Color(uiColor: pair(0xF3E2CF, 0x18204D))

    /// Main action gradient (amber to ember) and the ink that sits on it.
    static let ctaGradient = LinearGradient(colors: [Color(hex: 0xFFB02E), Color(hex: 0xFF6B4A)], startPoint: .leading, endPoint: .trailing)
    static let onCta = Color(hex: 0x2A0F00)
    /// Midnight gradient of the home header (white text on it).
    static let headerGradient = LinearGradient(
        colors: [Color(uiColor: pair(0x101B4D, 0x0A1030)), Color(uiColor: pair(0x26409E, 0x1B2A78))],
        startPoint: .topLeading, endPoint: .bottomTrailing)

    // MARK: Metrics
    enum Space { static let xs: CGFloat = 4, sm: CGFloat = 8, md: CGFloat = 12, lg: CGFloat = 16, xl: CGFloat = 24, xxl: CGFloat = 32 }
    enum Radius { static let small: CGFloat = 12, medium: CGFloat = 16, large: CGFloat = 20, sheet: CGFloat = 28 }
    /// Minimum touch target (Apple: 44 pt). Buttons are 56.
    static let touch: CGFloat = 48
    static let buttonHeight: CGFloat = 56

    /// Navigation bar: brand background, no hairline, bold titles.
    static func configureAppearance() {
        let nav = UINavigationBarAppearance()
        nav.configureWithOpaqueBackground()
        nav.backgroundColor = uiNavBar
        nav.shadowColor = .clear
        nav.titleTextAttributes = [.foregroundColor: UIColor.white]
        nav.largeTitleTextAttributes = [.foregroundColor: UIColor.white]
        UINavigationBar.appearance().tintColor = .white
        UINavigationBar.appearance().standardAppearance = nav
        UINavigationBar.appearance().scrollEdgeAppearance = nav
        UINavigationBar.appearance().compactAppearance = nav
    }
}

extension Color {
    init(hex: UInt32) { self.init(uiColor: UIColor(hex: hex)) }
}

extension UIColor {
    convenience init(hex: UInt32) {
        self.init(red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
    }
}

// MARK: Type scale. System fonts only (SF / SF Arabic), Dynamic Type friendly, nothing bundled.
extension Font {
    static let brandHeadline = Font.title2.weight(.bold)
    static let brandTitle = Font.headline.weight(.semibold)
    static let brandBody = Font.body
    static let brandCaption = Font.footnote
    static let brandLabel = Font.callout.weight(.semibold)
}

// MARK: Surfaces
extension View {
    /// White card with a hairline outline: the one surface for list rows and editor steps.
    func brandCard(radius: CGFloat = Theme.Radius.large) -> some View {
        background(Theme.surface, in: RoundedRectangle(cornerRadius: radius, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: radius, style: .continuous).stroke(Theme.outlineVariant, lineWidth: 1))
    }
    func screenBackground() -> some View { background(Theme.background.ignoresSafeArea()) }
    /// Bottom action bar: surface colour with a soft shadow above it.
    func barBackground() -> some View {
        background { Rectangle().fill(Theme.surface).shadow(color: .black.opacity(0.08), radius: 8, y: -2).ignoresSafeArea(edges: .bottom) }
    }
    /// Midnight navigation bar with white title and buttons.
    func brandNavBar() -> some View { toolbarColorScheme(.dark, for: .navigationBar) }
}

// MARK: Buttons
struct PrimaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled
    func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous)
        configuration.label
            .font(.brandLabel)
            .foregroundStyle(enabled ? Theme.onCta : Theme.textSecondary)
            .frame(maxWidth: .infinity, minHeight: Theme.buttonHeight)
            .background { if enabled { shape.fill(Theme.ctaGradient) } else { shape.fill(Theme.outlineVariant) } }
            .opacity(configuration.isPressed ? 0.85 : 1)
    }
}

struct TonalButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.brandLabel)
            .foregroundStyle(enabled ? Theme.onPrimaryContainer : Theme.textSecondary)
            .frame(maxWidth: .infinity, minHeight: Theme.touch + 4)
            .background(enabled ? Theme.primaryContainer : Theme.outlineVariant, in: RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous))
            .opacity(configuration.isPressed ? 0.85 : 1)
    }
}

struct OutlineButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.brandLabel)
            .foregroundStyle(enabled ? Theme.primary : Theme.textSecondary)
            .frame(maxWidth: .infinity, minHeight: Theme.touch + 4)
            .overlay(RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous).stroke(enabled ? Theme.primary : Theme.outlineVariant, lineWidth: 1.5))
            .background(configuration.isPressed ? Theme.primaryContainer.opacity(0.5) : Color.clear, in: RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous))
    }
}

extension ButtonStyle where Self == PrimaryButtonStyle { static var brandPrimary: PrimaryButtonStyle { .init() } }
extension ButtonStyle where Self == TonalButtonStyle { static var brandTonal: TonalButtonStyle { .init() } }
extension ButtonStyle where Self == OutlineButtonStyle { static var brandOutline: OutlineButtonStyle { .init() } }

// MARK: Components

/// The app logo (same drawing as the app icon).
struct BrandMark: View {
    var size: CGFloat = 32
    var body: some View { Image("BrandMark").resizable().scaledToFit().frame(width: size, height: size).accessibilityHidden(true) }
}

/// Coral disc with a speaker: marks a sticker or a pack that has sound.
struct SoundBadge: View {
    var size: CGFloat = 24
    var body: some View {
        Image(systemName: "speaker.wave.2.fill")
            .font(.system(size: size * 0.5, weight: .bold))
            .foregroundStyle(Theme.onBadge)
            .frame(width: size, height: size)
            .background(Theme.badge, in: Circle())
            .accessibilityLabel(tr("sound_badge"))
    }
}

/// A numbered step of an editor. The number turns into a check mark once the step is done.
struct StepCard<Content: View>: View {
    let step: Int
    let title: String
    var done = false
    var enabled = true
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.md) {
            HStack(spacing: Theme.Space.md) {
                ZStack {
                    Circle().fill(done ? Theme.success : (enabled ? Theme.primary : Theme.outlineVariant))
                    if done { Image(systemName: "checkmark").font(.caption.weight(.bold)).foregroundStyle(Theme.successContainer) }
                    else { Text("\(step)").font(.footnote.weight(.bold)).foregroundStyle(enabled ? Theme.onPrimary : Theme.textSecondary) }
                }.frame(width: 28, height: 28)
                Text(title).font(.brandTitle).foregroundStyle(enabled ? Theme.text : Theme.textSecondary)
            }
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Theme.Space.lg)
        .brandCard()
    }
}

enum Tone { case info, success, warning, error }

/// One-line status or error message with an icon, so state is never told by color alone.
struct StatusBanner: View {
    let tone: Tone
    let text: String
    var body: some View {
        let (bg, fg, icon): (Color, Color, String) = {
            switch tone {
            case .info: return (Theme.primaryContainer, Theme.onPrimaryContainer, "info.circle.fill")
            case .success: return (Theme.successContainer, Theme.success, "checkmark.circle.fill")
            case .warning: return (Theme.warningContainer, Theme.warning, "exclamationmark.triangle.fill")
            case .error: return (Theme.errorContainer, Theme.error, "exclamationmark.octagon.fill")
            }
        }()
        HStack(alignment: .top, spacing: Theme.Space.sm) {
            Image(systemName: icon).foregroundStyle(fg)
            Text(text).font(.subheadline).foregroundStyle(fg).frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(Theme.Space.md)
        .background(bg, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
    }
}

/// Percent bar shown while a sticker is being made. `fraction == nil` means unknown length.
struct ProgressPanel: View {
    let text: String
    let fraction: Double?
    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.sm) {
            HStack {
                Text(text).font(.subheadline).foregroundStyle(Theme.onPrimaryContainer)
                Spacer()
                if let fraction { Text("\(Int(fraction * 100))%").font(.brandLabel).foregroundStyle(Theme.onPrimaryContainer) }
            }
            if let fraction { ProgressView(value: fraction).tint(Theme.primary) }
            else { ProgressView().progressViewStyle(.linear).tint(Theme.primary) }
        }
        .padding(Theme.Space.md)
        .background(Theme.primaryContainer, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
    }
}

/// "4.2 s" pill.
struct TimeChip: View {
    let text: String
    var emphasized = false
    var body: some View {
        Text(text).font(.caption.weight(.medium))
            .foregroundStyle(emphasized ? Theme.onPrimary : Theme.textSecondary)
            .padding(.horizontal, 10).padding(.vertical, 2)
            .background(emphasized ? Theme.primary : Theme.tile, in: Capsule())
    }
}

/// Soft backdrop for a sticker.
struct StickerTile<Content: View>: View {
    @ViewBuilder var content: Content
    var body: some View {
        ZStack { content }
            .background(Theme.tile, in: RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous))
    }
}

/// Checkerboard that shows transparency behind a picture.
struct CheckerBox<Content: View>: View {
    @ViewBuilder var content: Content
    var body: some View {
        ZStack {
            Canvas { ctx, size in
                let cell: CGFloat = 14
                for r in 0..<Int(size.height / cell) + 1 {
                    for c in 0..<Int(size.width / cell) + 1 {
                        let rect = CGRect(x: CGFloat(c) * cell, y: CGFloat(r) * cell, width: cell, height: cell)
                        ctx.fill(Path(rect), with: .color((r + c) % 2 == 0 ? Theme.checkerA : Theme.checkerB))
                    }
                }
            }
            content
        }
        .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous).stroke(Theme.outlineVariant, lineWidth: 1))
    }
}

/// Large dashed area used as the first action of an editor step.
struct DashedLabel: View {
    let text: String
    let systemImage: String
    var body: some View {
        VStack(spacing: Theme.Space.xs) {
            Image(systemName: systemImage).font(.system(size: 30))
            Text(text).font(.brandLabel).multilineTextAlignment(.center)
        }
        .foregroundStyle(Theme.primary)
        .frame(maxWidth: .infinity, minHeight: 96)
        .padding(Theme.Space.md)
        .background(Theme.primaryContainer.opacity(0.45), in: RoundedRectangle(cornerRadius: Theme.Radius.large, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: Theme.Radius.medium, style: .continuous).stroke(Theme.primary, style: StrokeStyle(lineWidth: 2, dash: [7, 5])).padding(Theme.Space.md))
    }
}

/// Friendly empty-state picture made of vector shapes: a sticker bubble with sound waves and sparkles.
struct EmptyIllustration: View {
    var body: some View {
        Canvas { ctx, size in
            let s = min(size.width, size.height) / 200
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * s, y: y * s) }
            ctx.fill(Path(ellipseIn: CGRect(x: 8 * s, y: 8 * s, width: 184 * s, height: 184 * s)), with: .color(Theme.primaryContainer))
            // back sticker, tilted
            var back = ctx
            back.translateBy(x: 140 * s, y: 80 * s); back.rotate(by: .degrees(14)); back.translateBy(x: -140 * s, y: -80 * s)
            back.fill(Path(roundedRect: CGRect(x: 112 * s, y: 52 * s, width: 56 * s, height: 56 * s), cornerRadius: 14 * s), with: .color(Theme.badge))
            // main bubble
            var bubble = Path(roundedRect: CGRect(x: 36 * s, y: 62 * s, width: 114 * s, height: 78 * s), cornerRadius: 28 * s)
            bubble.move(to: p(62, 136)); bubble.addLine(to: p(54, 166)); bubble.addLine(to: p(88, 138)); bubble.closeSubpath()
            ctx.fill(bubble, with: .color(Theme.surface))
            ctx.stroke(bubble, with: .color(Theme.primary), lineWidth: 3.5 * s)
            for (i, h) in [14, 30, 44, 26, 12].enumerated() {
                let x = 62 + CGFloat(i) * 15
                var bar = Path(); bar.move(to: p(x, 101 - CGFloat(h) / 2)); bar.addLine(to: p(x, 101 + CGFloat(h) / 2))
                ctx.stroke(bar, with: .color(i == 2 ? Theme.badge : Theme.primary), style: StrokeStyle(lineWidth: 8 * s, lineCap: .round))
            }
            ctx.fill(Path(ellipseIn: CGRect(x: 31 * s, y: 39 * s, width: 10 * s, height: 10 * s)), with: .color(Theme.warning))
            ctx.fill(Path(ellipseIn: CGRect(x: 166 * s, y: 146 * s, width: 8 * s, height: 8 * s)), with: .color(Theme.badge))
            ctx.fill(Path(ellipseIn: CGRect(x: 20.5 * s, y: 116.5 * s, width: 7 * s, height: 7 * s)), with: .color(Theme.primary))
        }
        .frame(width: 200, height: 200)
        .accessibilityHidden(true)
    }
}
