package one.tearoom.looks

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The colours of the looks, computed from one hue in OKLCH (ADR-0009, from Paperboat's ADR-0023).
 * `looks/theme-vectors.json` holds the result for 48 cases from an independent version; this module and
 * Paperboat's Swift side both test against it.
 */
object Looks {
    private const val CLEAR = 0
    private val WHITE = argb(0xFFFFFFFF)
    private val BLACK = argb(0xFF000000)
    private val DARK_INK = argb(0xFF1B1B19)
    private val LIGHT_INK = argb(0xFFF6F4EE)

    /** The colours of the slider, one for every 30 degrees. */
    val strip: List<Int> = (0..12).map { tone(0.66, 0.13, it * 30.0) }

    /** The colours of [look] at [hue] (0 to 359 degrees), light or [dark]. */
    fun scheme(look: Look, hue: Int, dark: Boolean): Scheme {
        val h = hue.toDouble()
        val accent = tone(0.50, 0.13, h)
        val bright = tone(0.80, 0.11, h)
        val onBright = tone(0.22, 0.03, h)
        val held = tone(0.40, 0.12, h)
        val washes = listOf(tone(0.80 + lift(h) / 2, 0.11, h), tone(0.68 + lift(h), 0.14, h), tone(0.88 + lift(h) / 3, 0.08, sideways(h)))

        return when (look) {
            Look.PAPER -> if (dark) {
                paper(argb(0xFF161616), argb(0xFF212120), argb(0xFFECEAE6), argb(0xFFA29E97), argb(0xFF33322F), tone(0.75, 0.06, h), onBright)
            } else {
                paper(argb(0xFFF4F2EE), argb(0xFFFBFAF8), argb(0xFF22211F), argb(0xFF66625C), argb(0xFFE2DED7), tone(0.50, 0.07, h), WHITE)
            }
            Look.CONTRAST -> if (dark) {
                contrasted(BLACK, WHITE, argb(0xFFD0D0D0), argb(0xFF777777), tone(0.82, 0.11, h), BLACK)
            } else {
                contrasted(WHITE, BLACK, argb(0xFF333333), argb(0xFF888888), tone(0.48, 0.13, h), WHITE)
            }
            // Cards stay on one side of the whole ground, so that they cannot sink into it anywhere:
            // white on a tinted paper, or nearly black on a ground that keeps its colour.
            Look.WATERCOLOUR -> if (dark) {
                val paper = tone(0.38, 0.04, h)
                Scheme(
                    ground = paper, groundEnd = paper, groundInk = argb(0xFFF3F0EA), groundMuted = argb(0xFFF3F0EA),
                    groundAccent = bright, groundOnAccent = onBright, bar = alpha(BLACK, 0.42), surface = argb(0xFF14171A), sheet = argb(0xFF14171A),
                    ink = argb(0xFFF3F0EA), muted = argb(0xFFB9B6AE), line = alpha(WHITE, 0.14), accent = bright, onAccent = onBright, edge = CLEAR,
                    wash = listOf(tone(0.48, 0.11, h), tone(0.42, 0.14, h), tone(0.52, 0.08, sideways(h))), strength = 0.7, shadow = alpha(BLACK, 0.7),
                )
            } else {
                val paper = tone(0.84 + lift(h) / 4, 0.025, h)
                Scheme(
                    ground = paper, groundEnd = paper, groundInk = DARK_INK, groundMuted = DARK_INK,
                    groundAccent = held, groundOnAccent = WHITE, bar = alpha(WHITE, 0.62), surface = WHITE, sheet = WHITE,
                    ink = DARK_INK, muted = argb(0xFF55534D), line = alpha(BLACK, 0.1), accent = accent, onAccent = WHITE, edge = CLEAR,
                    wash = listOf(tone(0.78 + lift(h) / 2, 0.055, h), tone(0.66 + lift(h), 0.07, h), tone(0.86 + lift(h) / 3, 0.04, sideways(h))),
                    strength = 0.82, shadow = alpha(argb(0xFF282314), 0.22),
                )
            }
            Look.GRADIENT -> if (dark) {
                Scheme(
                    ground = tone(0.20, 0.035, h), groundEnd = tone(0.34, 0.08, h), groundInk = LIGHT_INK, groundMuted = alpha(LIGHT_INK, 0.85),
                    groundAccent = bright, groundOnAccent = onBright, bar = alpha(WHITE, 0.1), surface = alpha(WHITE, 0.09), sheet = tone(0.24, 0.02, h),
                    ink = LIGHT_INK, muted = alpha(LIGHT_INK, 0.72), line = alpha(WHITE, 0.18), accent = bright, onAccent = onBright, edge = CLEAR,
                )
            } else {
                Scheme(
                    ground = washes[2], groundEnd = washes[1], groundInk = DARK_INK, groundMuted = argb(0xFF23221F),
                    groundAccent = held, groundOnAccent = WHITE, bar = alpha(WHITE, 0.55), surface = alpha(WHITE, 0.86), sheet = argb(0xFFFBFAF8),
                    ink = DARK_INK, muted = argb(0xFF4A4944), line = alpha(BLACK, 0.1), accent = accent, onAccent = WHITE, edge = CLEAR,
                )
            }
            Look.DUSK -> dusk(h)
            Look.SOLID -> if (dark) {
                val strong = tone(0.38, 0.10, h)
                Scheme(
                    ground = strong, groundEnd = strong, groundInk = LIGHT_INK, groundMuted = alpha(LIGHT_INK, 0.85),
                    groundAccent = LIGHT_INK, groundOnAccent = strong, bar = alpha(BLACK, 0.28), surface = argb(0xFF161616), sheet = argb(0xFF1E1E1E),
                    ink = LIGHT_INK, muted = argb(0xFFC9C6BE), line = alpha(WHITE, 0.14), accent = bright, onAccent = onBright, edge = CLEAR,
                )
            } else {
                // Yellow is only strong when light, and then dark words read better on it.
                val solid = tone(0.50 + 2 * lift(h), 0.14, h)
                val white = contrast(WHITE, solid) >= contrast(BLACK, solid)
                val words = if (white) WHITE else BLACK
                Scheme(
                    ground = solid, groundEnd = solid, groundInk = words, groundMuted = words,
                    groundAccent = words, groundOnAccent = solid, bar = alpha(if (white) BLACK else WHITE, 0.25), surface = WHITE, sheet = WHITE,
                    ink = DARK_INK, muted = argb(0xFF55534D), line = alpha(BLACK, 0.1), accent = accent, onAccent = WHITE, edge = CLEAR,
                )
            }
        }
    }

    /**
     * Dark and dim in both light and dark (ADR-0010): for practice in a dark room, where even a dark
     * look glares. Words are a soft light, the accent a quiet glow; every pair still reads 4.5 : 1.
     */
    private fun dusk(h: Double): Scheme {
        val ground = tone(0.20, 0.03, h)
        val slip = tone(0.25, 0.025, h)
        val words = tone(0.76, 0.02, h)
        val quiet = tone(0.64, 0.02, h)
        val glow = tone(0.64, 0.08, h)
        val deep = tone(0.18, 0.03, h)
        return Scheme(
            ground = ground, groundEnd = ground, groundInk = words, groundMuted = quiet, groundAccent = glow, groundOnAccent = deep,
            bar = alpha(BLACK, 0.3), surface = slip, sheet = slip, ink = words, muted = quiet, line = alpha(WHITE, 0.1),
            accent = glow, onAccent = deep, edge = CLEAR,
        )
    }

    private fun paper(ground: Int, surface: Int, ink: Int, muted: Int, line: Int, accent: Int, onAccent: Int) = Scheme(
        ground, ground, ink, muted, accent, onAccent, line, surface, surface, ink, muted, line, accent, onAccent, CLEAR,
    )

    private fun contrasted(ground: Int, ink: Int, muted: Int, line: Int, accent: Int, onAccent: Int) = Scheme(
        ground, ground, ink, muted, accent, onAccent, ground, ground, ground, ink, muted, line, accent, onAccent, ink,
    )

    /**
     * What turns the wash picture into a ground, as a 4 by 5 colour matrix: each channel of the picture
     * holds how far one colour of the wash reaches, and the paper shows where none does.
     */
    fun washMatrix(scheme: Scheme): FloatArray {
        val paper = scheme.ground
        fun row(shift: Int): List<Float> {
            val base = paper shr shift and 0xFF
            val reach = scheme.wash.map { ((it shr shift and 0xFF) - base) * scheme.strength.toFloat() / 255f }
            return reach + listOf(0f, base.toFloat())
        }
        return (row(16) + row(8) + row(0) + listOf(0f, 0f, 0f, 0f, 255f)).toFloatArray()
    }

    /** A colour from lightness, chroma and hue in OKLCH; chroma gives way until it fits the screen. */
    fun tone(lightness: Double, chroma: Double, hue: Double): Int {
        val angle = hue * PI / 180
        fun linear(c: Double) = linear(lightness, c * cos(angle), c * sin(angle))

        var rgb = linear(chroma)
        if (rgb.any { it !in 0.0..1.0 }) {
            var low = 0.0
            var high = chroma
            repeat(16) {
                val middle = (low + high) / 2
                if (linear(middle).all { it in 0.0..1.0 }) low = middle else high = middle
            }
            rgb = linear(low)
        }
        return BLACK or (channel(rgb[0]) shl 16) or (channel(rgb[1]) shl 8) or channel(rgb[2])
    }

    private fun linear(l: Double, a: Double, b: Double): List<Double> {
        val x = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val y = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val z = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return listOf(
            4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z,
            -1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z,
            -0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z,
        )
    }

    private fun channel(value: Double): Int {
        val v = max(0.0, min(1.0, value))
        val encoded = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
        return (encoded * 255).roundToInt()
    }

    /** How much lighter a hue must be to keep its strength: yellow most, blue not at all. */
    private fun lift(hue: Double) = 0.12 * max(0.0, cos((hue - 100) * PI / 180)).pow(2)

    /** The neighbouring hue a wash runs into, towards yellow or green. */
    private fun sideways(hue: Double) = hue + 35 * sin((100 - hue) * PI / 180)

    private fun argb(value: Long) = value.toInt()

    private fun alpha(colour: Int, part: Double) = ((part * 255).roundToInt() shl 24) or (colour and 0xFFFFFF)

    /** [top] with its transparency laid over the solid [under]. */
    fun over(top: Int, under: Int): Int {
        val part = (top ushr 24) / 255.0
        fun mix(shift: Int) = (((top shr shift) and 0xFF) * part + ((under shr shift) and 0xFF) * (1 - part)).roundToInt()
        return BLACK or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    fun luminance(colour: Int): Double {
        fun part(shift: Int): Double {
            val v = ((colour shr shift) and 0xFF) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
    }

    /** The contrast of two solid colours, from 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}
