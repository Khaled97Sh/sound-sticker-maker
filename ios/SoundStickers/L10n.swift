import Foundation
import SwiftUI
import UIKit

/// Arabic is the default language; English is a setting. Switching is instant, no restart.
enum L10n {
    static let key = "lang"
    static var isFirstRun: Bool { (UserDefaults.standard.string(forKey: key) ?? "").isEmpty }
    static var code: String {
        let v = UserDefaults.standard.string(forKey: key) ?? ""
        return v == "en" ? "en" : "ar"
    }

    static func t(_ k: String, _ args: CVarArg...) -> String {
        let table = code == "en" ? en : ar
        let s = table[k] ?? en[k] ?? k
        return args.isEmpty ? s : String(format: s, arguments: args)
    }

    static let ar: [String: String] = [
        "app_name": "صانع الستيكرات الصوتية", "packs_title": "حزم ملصقاتي",
        "empty_home": "اصنع حزمة ملصقات بصوت وأضفها إلى واتساب.",
        "new_pack": "حزمة جديدة", "pack_name": "اسم الحزمة", "publisher": "اسمك",
        "create": "إنشاء", "cancel": "إلغاء", "ok": "حسنًا", "delete": "حذف", "back": "رجوع",
        "kind_video": "ملصقات فيديو", "kind_still": "ملصقات ثابتة",
        "kind_note": "واتساب لا يسمح بالخلط: الحزمة كلها فيديو أو كلها ثابتة.",
        "stickers_count": "%d من 30 ملصقًا",
        "need_more": "أضف %d بعد لترسل الحزمة إلى واتساب (3 على الأقل).",
        "tap_hint": "اضغط على الملصق لتسمعه، واضغط مطولًا لحذفه.",
        "add_sticker": "إضافة ملصق", "pack_full": "الحزمة ممتلئة (30 ملصقًا).",
        "add_to_whatsapp": "إضافة إلى واتساب",
        "no_whatsapp": "واتساب غير مثبت على هذا الآيفون.",
        "whatsapp_note": "الصوت يحتاج واتساب 2.26.48.23 أو أحدث على الآيفون.",
        "delete_pack_q": "حذف هذه الحزمة وكل ملصقاتها؟", "delete_sticker_q": "حذف هذا الملصق؟",
        "settings": "الإعدادات", "language": "اللغة",
        "video_title": "ملصق فيديو جديد", "editor_title": "ملصق جديد",
        "step_video": "1. الفيديو", "choose_video": "اختر فيديو",
        "video_hint": "اسحب الطرفين لتقص الفيديو. واتساب يسمح بحتى 10 ثوانٍ. الصوت يأتي من الفيديو.",
        "start_frame": "البداية", "end_frame": "النهاية",
        "selection": "من %.1f إلى %.1f ث (%.1f ث)",
        "sound_from_video": "إبقاء صوت الفيديو", "video_no_audio": "هذا الفيديو بلا صوت.",
        "step_image": "1. الصورة", "choose_photo": "صورة", "text_sticker": "نص أو إيموجي",
        "text_hint": "اكتب كلمة أو إيموجي",
        "step_sound": "2. الصوت (حتى 10 ثوانٍ)", "choose_audio": "ملف صوت أو فيديو", "remove_sound": "بلا صوت",
        "play": "تشغيل", "step_emoji": "3. الإيموجي (من 1 إلى 3)", "step_emoji_video": "2. الإيموجي (من 1 إلى 3)",
        "save": "حفظ الملصق", "saving": "جارٍ الحفظ…",
        "reading": "جارٍ قراءة الفيديو… %d من %d", "packing": "جارٍ صنع الملصق…",
        "err_image": "اختر صورة أولًا.", "err_emoji": "اختر إيموجي واحدًا على الأقل.",
        "err_video": "تعذرت قراءة هذا الفيديو: %@", "err_audio": "تعذرت قراءة هذا الصوت: %@",
        "err_too_big": "هذا الجزء أثقل من حد ملصق واتساب (500 كيلوبايت). قص جزءًا أقصر.",
        "err_save": "تعذر حفظ الملصق: %@", "err_check": "لم يجتز الملصق فحص واتساب: %@",
        "version_x": "الإصدار %@", "about_desc": "اصنع ملصقات واتساب بصوت: قص فيديو، احتفظ بصوته، وأرسل الحزمة إلى واتساب.",
        "developer": "المطوّر", "contact": "تواصل معي", "open_source": "مفتوح المصدر",
        "sound_badge": "فيه صوت", "choose_language": "اختر اللغة · Choose language",
        "empty_title": "لا توجد حزم بعد", "title_video": "الفيديو", "title_cut": "القص والصوت",
        "title_emoji": "الإيموجي (من 1 إلى 3)", "title_image": "الصورة", "title_sound": "الصوت (اختياري، حتى 10 ثوانٍ)",
        "seconds_short": "%.1f ث", "replace_video": "تغيير الفيديو", "on_label": "مفعّل", "off_label": "متوقف",
        "emoji_count": "تم اختيار %d من 3",
    ]

    static let en: [String: String] = [
        "app_name": "K Sound Stickers", "packs_title": "My sticker packs",
        "empty_home": "Make a sticker pack with sounds and add it to WhatsApp.",
        "new_pack": "New pack", "pack_name": "Pack name", "publisher": "Your name",
        "create": "Create", "cancel": "Cancel", "ok": "OK", "delete": "Delete", "back": "Back",
        "kind_video": "Video stickers", "kind_still": "Still stickers",
        "kind_note": "WhatsApp does not allow mixing: a pack is all video or all still.",
        "stickers_count": "%d of 30 stickers",
        "need_more": "Add %d more to send the pack to WhatsApp (3 at least).",
        "tap_hint": "Tap a sticker to hear it. Hold it to delete it.",
        "add_sticker": "Add sticker", "pack_full": "The pack is full (30 stickers).",
        "add_to_whatsapp": "Add to WhatsApp",
        "no_whatsapp": "WhatsApp is not installed on this iPhone.",
        "whatsapp_note": "Sound needs WhatsApp 2.26.48.23 or newer on iPhone.",
        "delete_pack_q": "Delete this pack and all its stickers?", "delete_sticker_q": "Delete this sticker?",
        "settings": "Settings", "language": "Language",
        "video_title": "New video sticker", "editor_title": "New sticker",
        "step_video": "1. Video", "choose_video": "Choose a video",
        "video_hint": "Drag the two ends to cut it. WhatsApp allows up to 10 seconds. The sound comes from the video.",
        "start_frame": "Start", "end_frame": "End",
        "selection": "%.1f to %.1f s (%.1f s)",
        "sound_from_video": "Keep the video's sound", "video_no_audio": "This video has no sound.",
        "step_image": "1. Picture", "choose_photo": "Photo", "text_sticker": "Text or emoji",
        "text_hint": "Type a word or an emoji",
        "step_sound": "2. Sound (up to 10 seconds)", "choose_audio": "Audio or video file", "remove_sound": "No sound",
        "play": "Play", "step_emoji": "3. Emoji (1 to 3)", "step_emoji_video": "2. Emoji (1 to 3)",
        "save": "Save sticker", "saving": "Saving…",
        "reading": "Reading the video… %d of %d", "packing": "Making the sticker…",
        "err_image": "Choose a picture first.", "err_emoji": "Choose at least one emoji.",
        "err_video": "Could not read this video: %@", "err_audio": "Could not read this sound: %@",
        "err_too_big": "This part is too heavy for a WhatsApp sticker (500 KB). Cut a shorter part.",
        "err_save": "Could not save the sticker: %@", "err_check": "The sticker did not pass the WhatsApp check: %@",
        "version_x": "Version %@", "about_desc": "Make WhatsApp stickers with sound: cut a video, keep its sound, and send the pack to WhatsApp.",
        "developer": "Developer", "contact": "Contact", "open_source": "Open source",
        "sound_badge": "Has sound", "choose_language": "اختر اللغة · Choose language",
        "empty_title": "No packs yet", "title_video": "Video", "title_cut": "Cut and sound",
        "title_emoji": "Emoji (1 to 3)", "title_image": "Picture", "title_sound": "Sound (optional, up to 10 seconds)",
        "seconds_short": "%.1f s", "replace_video": "Change video", "on_label": "On", "off_label": "Off",
        "emoji_count": "%d of 3 chosen",
    ]
}

/// The one place the app language changes. Publishing [code] rebuilds every screen, and the UIKit parts
/// (navigation bars, back buttons) are told the direction too, so nothing keeps the old language.
final class LanguageManager: ObservableObject {
    static let shared = LanguageManager()
    @Published private(set) var code: String = L10n.code

    var layoutDirection: LayoutDirection { code == "en" ? .leftToRight : .rightToLeft }

    init() { Self.applyDirection(L10n.code) }

    func set(_ new: String) {
        guard new == "ar" || new == "en" else { return }
        UserDefaults.standard.set(new, forKey: L10n.key)
        Self.applyDirection(new)
        code = new
    }

    private static func applyDirection(_ code: String) {
        let attr: UISemanticContentAttribute = code == "en" ? .forceLeftToRight : .forceRightToLeft
        UIView.appearance().semanticContentAttribute = attr
        UINavigationBar.appearance().semanticContentAttribute = attr
    }
}
