import SwiftUI

struct StudioThemeTokens: Equatable, Identifiable, Sendable {
    var id: String
    var name: String
    var style: String
    var background: String
    var surface: String
    var surfaceElevated: String
    var textPrimary: String
    var textSecondary: String
    var textMuted: String
    var accent: String
    var accentSecondary: String
    var success: String
    var warning: String
    var error: String
    var border: String
    var navBackground: String
    var navActive: String
    var navInactive: String
    var cardCornerRadiusDp: Double
    var borderWidthDp: Double
    var outerPaddingDp: Double
    var widgetSpacingDp: Double
    var showCardBorders: Bool
    var dotGridOverlay: Bool
    var navStyle: String // pill_bar | underline_tabs
    var isMonospace: Bool

    static let expressiveDark = StudioThemeTokens(
        id: "expressive_dark",
        name: "Expressive Dark",
        style: "expressive",
        background: "#101318",
        surface: "#1B2029",
        surfaceElevated: "#242B37",
        textPrimary: "#F3F6FA",
        textSecondary: "#B8C4D4",
        textMuted: "#7D8A9E",
        accent: "#7CC4FA",
        accentSecondary: "#C4B5FD",
        success: "#7FE2B9",
        warning: "#F7C57C",
        error: "#F28B82",
        border: "#2E3746",
        navBackground: "#161A22",
        navActive: "#243547",
        navInactive: "#7D8A9E",
        cardCornerRadiusDp: 18,
        borderWidthDp: 0,
        outerPaddingDp: 10,
        widgetSpacingDp: 7,
        showCardBorders: false,
        dotGridOverlay: false,
        navStyle: "pill_bar",
        isMonospace: false
    )

    static let monochrome = StudioThemeTokens(
        id: "monochrome",
        name: "Monochrome",
        style: "monochrome",
        background: "#000000",
        surface: "#0B0B0D",
        surfaceElevated: "#141417",
        textPrimary: "#F5F5F7",
        textSecondary: "#A1A1AA",
        textMuted: "#63636B",
        accent: "#FF3B30",
        accentSecondary: "#E4E4E7",
        success: "#F5F5F7",
        warning: "#FF9F0A",
        error: "#FF3B30",
        border: "#27272B",
        navBackground: "#050506",
        navActive: "#FF3B30",
        navInactive: "#63636B",
        cardCornerRadiusDp: 6,
        borderWidthDp: 1,
        outerPaddingDp: 10,
        widgetSpacingDp: 6,
        showCardBorders: true,
        dotGridOverlay: true,
        navStyle: "underline_tabs",
        isMonospace: true
    )

    static func resolve(themeId: String, pageOverrides: [String: JSONValue]?, widgetOverrides: [String: JSONValue]?) -> StudioThemeTokens {
        var t = (themeId == "monochrome") ? StudioThemeTokens.monochrome : StudioThemeTokens.expressiveDark
        apply(&t, from: pageOverrides)
        apply(&t, from: widgetOverrides)
        return t
    }

    private static func apply(_ t: inout StudioThemeTokens, from ov: [String: JSONValue]?) {
        guard let ov else { return }
        if let v = ov["background"]?.stringValue { t.background = v }
        if let v = ov["surface"]?.stringValue { t.surface = v }
        if let v = ov["textPrimary"]?.stringValue { t.textPrimary = v }
        if let v = ov["textSecondary"]?.stringValue { t.textSecondary = v }
        if let v = ov["accent"]?.stringValue { t.accent = v }
        if let v = ov["border"]?.stringValue { t.border = v }
        if let v = ov["cardCornerRadiusDp"]?.doubleValue { t.cardCornerRadiusDp = v }
        if let v = ov["borderWidthDp"]?.doubleValue { t.borderWidthDp = v }
        if let v = ov["dotGridOverlay"]?.boolValue { t.dotGridOverlay = v }
    }
}

extension Color {
    init(hex: String) {
        let cleaned = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: cleaned).scanHexInt64(&int)
        let r, g, b, a: Double
        if cleaned.count == 8 {
            a = Double((int >> 24) & 0xFF) / 255
            r = Double((int >> 16) & 0xFF) / 255
            g = Double((int >> 8) & 0xFF) / 255
            b = Double(int & 0xFF) / 255
        } else {
            a = 1.0
            r = Double((int >> 16) & 0xFF) / 255
            g = Double((int >> 8) & 0xFF) / 255
            b = Double(int & 0xFF) / 255
        }
        self.init(.sRGB, red: r, green: g, blue: b, opacity: a)
    }

    func toHex() -> String {
        guard let ns = NSColor(self).usingColorSpace(.sRGB) else { return "#7CC4FA" }
        let r = Int((ns.redComponent * 255).rounded())
        let g = Int((ns.greenComponent * 255).rounded())
        let b = Int((ns.blueComponent * 255).rounded())
        return String(format: "#%02X%02X%02X", max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)))
    }
}
