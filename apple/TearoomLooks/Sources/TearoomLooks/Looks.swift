import Foundation

/// The six looks of `one.tearoom:looks` (kit ADR-0009, Dusk ADR-0010). The raw value is the name in
/// `looks/theme-vectors.json`; an app lists the looks it offers and stores the one chosen by name.
public enum Look: String, CaseIterable, Sendable {
    case paper, contrast, watercolour, gradient, solid, dusk
}

/// All colours of a look, as ARGB. The ground is what shows behind everything, from `ground` to
/// `groundEnd`; what stands on it directly has its own colours, and what stands on a slip or a card
/// the plain ones. `wash` are the three colours of a watercolour ground, laid on at `strength`, and
/// `shadow` is what a slip or a card throws on it, clear where it throws none.
public struct Scheme: Sendable, Equatable {
    public var ground, groundEnd, groundInk, groundMuted, groundAccent, groundOnAccent: UInt32
    public var bar, surface, sheet, ink, muted, line, accent, onAccent, edge: UInt32
    public var wash: [UInt32] = []
    public var strength = 0.0
    public var shadow: UInt32 = 0

    /// Whether the ground is lighter than its words, so that the system bars take dark symbols (as Android's
    /// `Scheme.lightGround`, which compares the ground's words with the ground).
    public var lightGround: Bool { Looks.luminance(groundInk) < Looks.luminance(ground) }
}

/// The colours of the looks, computed from one hue: the same numbers as the Android module `one.tearoom:looks`,
/// held equal by `looks/theme-vectors.json` (kit ADR-0012). No start hues: those are each app's own.
public enum Looks {
    private static let clear: UInt32 = 0
    private static let white: UInt32 = 0xFFFF_FFFF
    private static let black: UInt32 = 0xFF00_0000
    private static let darkInk: UInt32 = 0xFF1B_1B19
    private static let lightInk: UInt32 = 0xFFF6_F4EE

    /// The colours of the slider, one for every 30 degrees.
    public static let strip: [UInt32] = (0...12).map { tone(0.66, 0.13, Double($0) * 30) }

    public static func scheme(_ look: Look, hue: Int, dark: Bool) -> Scheme {
        let h = Double(hue)
        let accent = tone(0.50, 0.13, h)
        let bright = tone(0.80, 0.11, h)
        let onBright = tone(0.22, 0.03, h)
        let held = tone(0.40, 0.12, h)
        let washes = [tone(0.80 + lift(h) / 2, 0.11, h), tone(0.68 + lift(h), 0.14, h), tone(0.88 + lift(h) / 3, 0.08, sideways(h))]

        switch (look, dark) {
        case (.paper, true):
            return paper(0xFF16_1616, 0xFF21_2120, 0xFFEC_EAE6, 0xFFA2_9E97, 0xFF33_322F, tone(0.75, 0.06, h), onBright)
        case (.paper, false):
            return paper(0xFFF4_F2EE, 0xFFFB_FAF8, 0xFF22_211F, 0xFF66_625C, 0xFFE2_DED7, tone(0.50, 0.07, h), white)
        case (.contrast, true):
            return contrasted(black, white, 0xFFD0_D0D0, 0xFF77_7777, tone(0.82, 0.11, h), black)
        case (.contrast, false):
            return contrasted(white, black, 0xFF33_3333, 0xFF88_8888, tone(0.48, 0.13, h), white)
        // Cards stay on one side of the whole ground, so that they cannot sink into it anywhere:
        // white on a tinted paper, or nearly black on a ground that keeps its colour.
        case (.watercolour, true):
            let paper = tone(0.38, 0.04, h)
            return Scheme(
                ground: paper, groundEnd: paper, groundInk: 0xFFF3_F0EA, groundMuted: 0xFFF3_F0EA,
                groundAccent: bright, groundOnAccent: onBright, bar: alpha(black, 0.42), surface: 0xFF14_171A, sheet: 0xFF14_171A,
                ink: 0xFFF3_F0EA, muted: 0xFFB9_B6AE, line: alpha(white, 0.14), accent: bright, onAccent: onBright, edge: clear,
                wash: [tone(0.48, 0.11, h), tone(0.42, 0.14, h), tone(0.52, 0.08, sideways(h))], strength: 0.7, shadow: alpha(black, 0.7)
            )
        case (.watercolour, false):
            let paper = tone(0.84 + lift(h) / 4, 0.025, h)
            return Scheme(
                ground: paper, groundEnd: paper, groundInk: darkInk, groundMuted: darkInk,
                groundAccent: held, groundOnAccent: white, bar: alpha(white, 0.62), surface: white, sheet: white,
                ink: darkInk, muted: 0xFF55_534D, line: alpha(black, 0.1), accent: accent, onAccent: white, edge: clear,
                wash: [tone(0.78 + lift(h) / 2, 0.055, h), tone(0.66 + lift(h), 0.07, h), tone(0.86 + lift(h) / 3, 0.04, sideways(h))],
                strength: 0.82, shadow: alpha(0xFF28_2314, 0.22)
            )
        case (.gradient, true):
            return Scheme(
                ground: tone(0.20, 0.035, h), groundEnd: tone(0.34, 0.08, h), groundInk: lightInk, groundMuted: alpha(lightInk, 0.85),
                groundAccent: bright, groundOnAccent: onBright, bar: alpha(white, 0.1), surface: alpha(white, 0.09), sheet: tone(0.24, 0.02, h),
                ink: lightInk, muted: alpha(lightInk, 0.72), line: alpha(white, 0.18), accent: bright, onAccent: onBright, edge: clear
            )
        case (.gradient, false):
            return Scheme(
                ground: washes[2], groundEnd: washes[1], groundInk: darkInk, groundMuted: 0xFF23_221F,
                groundAccent: held, groundOnAccent: white, bar: alpha(white, 0.55), surface: alpha(white, 0.86), sheet: 0xFFFB_FAF8,
                ink: darkInk, muted: 0xFF4A_4944, line: alpha(black, 0.1), accent: accent, onAccent: white, edge: clear
            )
        case (.solid, true):
            let strong = tone(0.38, 0.10, h)
            return Scheme(
                ground: strong, groundEnd: strong, groundInk: lightInk, groundMuted: alpha(lightInk, 0.85),
                groundAccent: lightInk, groundOnAccent: strong, bar: alpha(black, 0.28), surface: 0xFF16_1616, sheet: 0xFF1E_1E1E,
                ink: lightInk, muted: 0xFFC9_C6BE, line: alpha(white, 0.14), accent: bright, onAccent: onBright, edge: clear
            )
        case (.dusk, _):
            // Dark and dim in light and dark alike: for a dark room (kit ADR-0010).
            let ground = tone(0.20, 0.03, h)
            let slip = tone(0.25, 0.025, h)
            let words = tone(0.76, 0.02, h)
            let quiet = tone(0.64, 0.02, h)
            let glow = tone(0.64, 0.08, h)
            let deep = tone(0.18, 0.03, h)
            return Scheme(
                ground: ground, groundEnd: ground, groundInk: words, groundMuted: quiet, groundAccent: glow, groundOnAccent: deep,
                bar: alpha(black, 0.3), surface: slip, sheet: slip, ink: words, muted: quiet, line: alpha(white, 0.1),
                accent: glow, onAccent: deep, edge: clear
            )
        case (.solid, false):
            // Yellow is only strong when light, and then dark words read better on it.
            let solid = tone(0.50 + 2 * lift(h), 0.14, h)
            let isWhite = contrast(white, solid) >= contrast(black, solid)
            let words = isWhite ? white : black
            return Scheme(
                ground: solid, groundEnd: solid, groundInk: words, groundMuted: words,
                groundAccent: words, groundOnAccent: solid, bar: alpha(isWhite ? black : white, 0.25), surface: white, sheet: white,
                ink: darkInk, muted: 0xFF55_534D, line: alpha(black, 0.1), accent: accent, onAccent: white, edge: clear
            )
        }
    }

    private static func paper(_ ground: UInt32, _ surface: UInt32, _ ink: UInt32, _ muted: UInt32, _ line: UInt32, _ accent: UInt32, _ onAccent: UInt32) -> Scheme {
        Scheme(
            ground: ground, groundEnd: ground, groundInk: ink, groundMuted: muted, groundAccent: accent, groundOnAccent: onAccent,
            bar: line, surface: surface, sheet: surface, ink: ink, muted: muted, line: line, accent: accent, onAccent: onAccent, edge: clear
        )
    }

    private static func contrasted(_ ground: UInt32, _ ink: UInt32, _ muted: UInt32, _ line: UInt32, _ accent: UInt32, _ onAccent: UInt32) -> Scheme {
        Scheme(
            ground: ground, groundEnd: ground, groundInk: ink, groundMuted: muted, groundAccent: accent, groundOnAccent: onAccent,
            bar: ground, surface: ground, sheet: ground, ink: ink, muted: muted, line: line, accent: accent, onAccent: onAccent, edge: ink
        )
    }

    /// What turns the wash picture into a ground, as a row per colour channel: how much of each of the
    /// picture's channels it takes, from 0 to 1, and the paper it starts from. Each channel of the picture
    /// holds how far one colour of the wash reaches.
    public static func washRows(_ scheme: Scheme) -> [(reach: [Double], base: Double)] {
        [16, 8, 0].map { (shift: UInt32) in
            let base = Double(scheme.ground >> shift & 0xFF)
            let reach = scheme.wash.map { (Double($0 >> shift & 0xFF) - base) * scheme.strength / 255 }
            return (reach, base / 255)
        }
    }

    /// A colour from lightness, chroma and hue in OKLCH; chroma gives way until it fits the screen.
    public static func tone(_ lightness: Double, _ chroma: Double, _ hue: Double) -> UInt32 {
        let angle = hue * .pi / 180
        func rgb(_ c: Double) -> [Double] { linear(lightness, c * cos(angle), c * sin(angle)) }
        func fits(_ values: [Double]) -> Bool { values.allSatisfy { (0...1).contains($0) } }

        var colour = rgb(chroma)
        if !fits(colour) {
            var low = 0.0
            var high = chroma
            for _ in 0..<16 {
                let middle = (low + high) / 2
                if fits(rgb(middle)) { low = middle } else { high = middle }
            }
            colour = rgb(low)
        }
        return black | channel(colour[0]) << 16 | channel(colour[1]) << 8 | channel(colour[2])
    }

    private static func linear(_ l: Double, _ a: Double, _ b: Double) -> [Double] {
        let x = pow(l + 0.3963377774 * a + 0.2158037573 * b, 3)
        let y = pow(l - 0.1055613458 * a - 0.0638541728 * b, 3)
        let z = pow(l - 0.0894841775 * a - 1.2914855480 * b, 3)
        return [
            4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z,
            -1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z,
            -0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z,
        ]
    }

    private static func channel(_ value: Double) -> UInt32 {
        let v = max(0, min(1, value))
        let encoded = v <= 0.0031308 ? 12.92 * v : 1.055 * pow(v, 1 / 2.4) - 0.055
        return UInt32((encoded * 255).rounded())
    }

    /// How much lighter a hue must be to keep its strength: yellow most, blue not at all.
    private static func lift(_ hue: Double) -> Double {
        0.12 * pow(max(0, cos((hue - 100) * .pi / 180)), 2)
    }

    /// The neighbouring hue a wash runs into, towards yellow or green.
    private static func sideways(_ hue: Double) -> Double {
        hue + 35 * sin((100 - hue) * .pi / 180)
    }

    private static func alpha(_ colour: UInt32, _ part: Double) -> UInt32 {
        UInt32((part * 255).rounded()) << 24 | colour & 0xFF_FFFF
    }

    /// `top` with its transparency laid over the solid `under`.
    public static func over(_ top: UInt32, _ under: UInt32) -> UInt32 {
        let part = Double(top >> 24) / 255
        func mix(_ shift: UInt32) -> UInt32 {
            UInt32((Double(top >> shift & 0xFF) * part + Double(under >> shift & 0xFF) * (1 - part)).rounded())
        }
        return black | mix(16) << 16 | mix(8) << 8 | mix(0)
    }

    public static func luminance(_ colour: UInt32) -> Double {
        func part(_ shift: UInt32) -> Double {
            let v = Double(colour >> shift & 0xFF) / 255
            return v <= 0.04045 ? v / 12.92 : pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
    }

    /// The contrast of two solid colours, from 1 to 21.
    public static func contrast(_ a: UInt32, _ b: UInt32) -> Double {
        let x = luminance(a)
        let y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}
