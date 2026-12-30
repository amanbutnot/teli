import SwiftUI

struct StudioThemeTokens: Equatable, Identifiable, Sendable {
    var id: String
    var baseId: String
    var name: String
    var description: String
    var style: String
    var variant: String
    var complexity: String // Ultra-Light | Light | Moderate | GPU Accelerated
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
    var hardShadowOffsetDp: Double
    var showCardBorders: Bool
    var dotGridOverlay: Bool
    var glassEnabled: Bool
    var navStyle: String
    var isMonospace: Bool
    var isLight: Bool

    static let material3Expressive = StudioThemeTokens(
        id: "material3_expressive", baseId: "material3_expressive",
        name: "Material 3 Expressive", description: "Organic tonal pastel surfaces, generous 24dp radii & spring feel",
        style: "expressive", variant: "dark", complexity: "Light",
        background: "#131118", surface: "#242038", surfaceElevated: "#2E293B",
        textPrimary: "#F7F2FA", textSecondary: "#CCC2DC", textMuted: "#938A9E",
        accent: "#D0BCFF", accentSecondary: "#8CD3FF", success: "#8EE5B6", warning: "#FFCF86", error: "#FFB4AB",
        border: "#3A3447", navBackground: "#1C1924", navActive: "#4F378B", navInactive: "#9E94AD",
        cardCornerRadiusDp: 24, borderWidthDp: 0, outerPaddingDp: 10, widgetSpacingDp: 8, hardShadowOffsetDp: 0,
        showCardBorders: false, dotGridOverlay: false, glassEnabled: false, navStyle: "pill_bar", isMonospace: false, isLight: false
    )

    static let liquidGlass = StudioThemeTokens(
        id: "liquid_glass", baseId: "liquid_glass",
        name: "Liquid Glass", description: "Real-time OpenGL ES 2.0 SDF refraction, shared blur & Fresnel specular rims",
        style: "liquid_glass", variant: "balanced", complexity: "GPU Accelerated",
        background: "#0B1633", surface: "#2A446E", surfaceElevated: "#385888",
        textPrimary: "#FFFFFF", textSecondary: "#E0EEFF", textMuted: "#A9C4E4",
        accent: "#8BE9FD", accentSecondary: "#D5B8FF", success: "#7FFFD4", warning: "#FFD87A", error: "#FF8F9B",
        border: "#6EA2E0", navBackground: "#1E3052", navActive: "#5A80B2", navInactive: "#B8D0EC",
        cardCornerRadiusDp: 22, borderWidthDp: 1, outerPaddingDp: 10, widgetSpacingDp: 8, hardShadowOffsetDp: 0,
        showCardBorders: true, dotGridOverlay: false, glassEnabled: true, navStyle: "glass_bar", isMonospace: false, isLight: false
    )

    static let nothingOs = StudioThemeTokens(
        id: "nothing_os", baseId: "nothing_os",
        name: "Nothing OS", description: "Industrial OLED black, original 5×7 dot-matrix numerals & signature red",
        style: "nothing", variant: "dark", complexity: "Light",
        background: "#000000", surface: "#0C0C0E", surfaceElevated: "#1A1A1E",
        textPrimary: "#FFFFFF", textSecondary: "#B0B0B8", textMuted: "#6B6B73",
        accent: "#D71921", accentSecondary: "#FFFFFF", success: "#FFFFFF", warning: "#FF9500", error: "#D71921",
        border: "#2B2B30", navBackground: "#050506", navActive: "#D71921", navInactive: "#6B6B73",
        cardCornerRadiusDp: 12, borderWidthDp: 1, outerPaddingDp: 10, widgetSpacingDp: 7, hardShadowOffsetDp: 0,
        showCardBorders: true, dotGridOverlay: true, glassEnabled: false, navStyle: "nothing_dots", isMonospace: true, isLight: false
    )

    static let neoBrutalism = StudioThemeTokens(
        id: "neo_brutalism", baseId: "neo_brutalism",
        name: "Neo Brutalism", description: "Cream canvas, vivid color blocks, 2.4dp black outlines & hard offset shadows",
        style: "neo_brutalism", variant: "pop", complexity: "Light",
        background: "#FFF6E5", surface: "#FFD84D", surfaceElevated: "#FFFFFF",
        textPrimary: "#0A0A0A", textSecondary: "#222222", textMuted: "#444444",
        accent: "#0A0A0A", accentSecondary: "#FF5E5B", success: "#00A86B", warning: "#FF5E5B", error: "#D62828",
        border: "#000000", navBackground: "#FFF6E5", navActive: "#FFD84D", navInactive: "#333333",
        cardCornerRadiusDp: 4, borderWidthDp: 2.4, outerPaddingDp: 10, widgetSpacingDp: 9, hardShadowOffsetDp: 4,
        showCardBorders: true, dotGridOverlay: false, glassEnabled: false, navStyle: "brutal_tabs", isMonospace: false, isLight: true
    )

    static let retroTerminal = StudioThemeTokens(
        id: "retro_terminal", baseId: "retro_terminal",
        name: "Retro Terminal", description: "Authentic CRT green/amber/white phosphor with ASCII headers & scanlines",
        style: "retro_terminal", variant: "green", complexity: "Light",
        background: "#040A05", surface: "#07130A", surfaceElevated: "#0C1F11",
        textPrimary: "#42FF7B", textSecondary: "#2CC95C", textMuted: "#1E8A40",
        accent: "#42FF7B", accentSecondary: "#9BFFB8", success: "#42FF7B", warning: "#D6FF4A", error: "#FF5F56",
        border: "#26B853", navBackground: "#030804", navActive: "#42FF7B", navInactive: "#207A3B",
        cardCornerRadiusDp: 0, borderWidthDp: 1.2, outerPaddingDp: 8, widgetSpacingDp: 6, hardShadowOffsetDp: 0,
        showCardBorders: true, dotGridOverlay: false, glassEnabled: false, navStyle: "terminal_cmd", isMonospace: true, isLight: false
    )

    static let minimalMonochrome = StudioThemeTokens(
        id: "minimal_monochrome", baseId: "minimal_monochrome",
        name: "Minimal Monochrome", description: "Typography-led Swiss minimalism — zero borders, zero dots, lowest CPU/RAM",
        style: "minimal", variant: "black", complexity: "Ultra-Light",
        background: "#000000", surface: "#000000", surfaceElevated: "#121212",
        textPrimary: "#FFFFFF", textSecondary: "#9E9E9E", textMuted: "#5C5C5C",
        accent: "#FFFFFF", accentSecondary: "#BDBDBD", success: "#E0E0E0", warning: "#BDBDBD", error: "#FFFFFF",
        border: "#262626", navBackground: "#000000", navActive: "#FFFFFF", navInactive: "#5C5C5C",
        cardCornerRadiusDp: 0, borderWidthDp: 0, outerPaddingDp: 14, widgetSpacingDp: 12, hardShadowOffsetDp: 0,
        showCardBorders: false, dotGridOverlay: false, glassEnabled: false, navStyle: "minimal_text", isMonospace: false, isLight: false
    )

    static let maximalism = StudioThemeTokens(
        id: "maximalism", baseId: "maximalism",
        name: "Maximalism", description: "Electric Pop Art / Memphis / Editorial poster compositions & patterns",
        style: "maximalism", variant: "pop_art", complexity: "Moderate",
        background: "#1E3AFF", surface: "#FFF4D6", surfaceElevated: "#FFFFFF",
        textPrimary: "#0B0B10", textSecondary: "#2A2A35", textMuted: "#525266",
        accent: "#FF2E93", accentSecondary: "#1E3AFF", success: "#00B86B", warning: "#FF6B00", error: "#FF2E93",
        border: "#0B0B10", navBackground: "#0B0B10", navActive: "#C8FF00", navInactive: "#FFFFFF",
        cardCornerRadiusDp: 16, borderWidthDp: 2.6, outerPaddingDp: 10, widgetSpacingDp: 8, hardShadowOffsetDp: 3.5,
        showCardBorders: true, dotGridOverlay: false, glassEnabled: false, navStyle: "maximal_blocks", isMonospace: false, isLight: true
    )

    static let primarySeven: [StudioThemeTokens] = [
        .material3Expressive,
        .liquidGlass,
        .nothingOs,
        .neoBrutalism,
        .retroTerminal,
        .minimalMonochrome,
        .maximalism
    ]

    static func variants(for baseId: String) -> [(id: String, label: String)] {
        switch baseId {
        case "material3_expressive": return [("material3_expressive", "Dark"), ("material3_expressive_light", "Light")]
        case "liquid_glass": return [("liquid_glass", "Tahoe Twilight"), ("liquid_glass_high", "Alpine Light"), ("liquid_glass_eco", "Eco Dusk"), ("liquid_glass_optical_test", "Diagnostic Grid")]
        case "nothing_os": return [("nothing_os", "Dark"), ("nothing_os_light", "Light")]
        case "neo_brutalism": return [("neo_brutalism", "Pop Cream"), ("neo_brutalism_dark", "Acid Dark")]
        case "retro_terminal": return [("retro_terminal", "Green Phosphor"), ("retro_terminal_amber", "Amber"), ("retro_terminal_white", "White")]
        case "minimal_monochrome": return [("minimal_monochrome", "Pure Black"), ("minimal_monochrome_charcoal", "Charcoal"), ("minimal_monochrome_white", "Paper White")]
        case "maximalism": return [("maximalism", "Pop Art"), ("maximalism_memphis", "Memphis"), ("maximalism_editorial", "Editorial")]
        default: return [(baseId, "Default")]
        }
    }

    // Legacy aliases preserved for backward compatibility
    static var expressiveDark: StudioThemeTokens { material3Expressive }
    static var monochrome: StudioThemeTokens { minimalMonochrome }

    static func byId(_ id: String) -> StudioThemeTokens {
        switch id {
        case "material3_expressive", "expressive_dark", "material3_expressive_light": return material3Expressive
        case "liquid_glass", "liquid_glass_high", "liquid_glass_eco", "liquid_glass_optical_test": return liquidGlass
        case "nothing_os", "nothing_os_light": return nothingOs
        case "neo_brutalism", "neo_brutalism_dark": return neoBrutalism
        case "retro_terminal", "retro_terminal_amber", "retro_terminal_white": return retroTerminal
        case "minimal_monochrome", "monochrome", "minimal_monochrome_charcoal", "minimal_monochrome_white": return minimalMonochrome
        case "maximalism", "maximalism_memphis", "maximalism_editorial": return maximalism
        default: return material3Expressive
        }
    }

    static func resolve(themeId: String, pageOverrides: [String: JSONValue]?, widgetOverrides: [String: JSONValue]?) -> StudioThemeTokens {
        var t = byId(themeId)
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
