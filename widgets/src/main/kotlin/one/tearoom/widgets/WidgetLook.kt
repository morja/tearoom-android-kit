package one.tearoom.widgets

import one.tearoom.looks.Look
import one.tearoom.looks.Looks
import one.tearoom.looks.Scheme

/*
 * The look of the home-screen widgets, apart from the look of the app (ADR-0011, after Weatherfold's
 * ADR 0008 and 0014, first built in Mellowbell ADR-0014): one of the kit's looks or the app's own, a
 * background in three steps, and a text colour that follows the wallpaper where the wallpaper shows
 * through. Pure Kotlin; the start look is the app's.
 */

/** How much of the widget's ground shows: all, half, or none, so the widget stands on the wallpaper (Weatherfold QA-17). */
enum class WidgetBackground(val alpha: Double) { OPAQUE(1.0), HALF(0.5), NONE(0.0) }

/** The text colour where no ground stands behind the text: chosen from the wallpaper, or always light or dark. */
enum class WidgetText { AUTO, LIGHT, DARK }

/** Light or dark: as the phone is set, or always one of them. */
enum class WidgetShade { SYSTEM, LIGHT, DARK }

/**
 * What the user chose on the widget page. [follow] takes the look, the hue and light or dark of the app,
 * so a change there reaches the widgets too; otherwise [look], [hue] and [shade] apply. [look] and [hue]
 * start as the app's start look ([start]); the kit has none of its own.
 */
data class WidgetLook(
    val look: Look,
    val hue: Int,
    val follow: Boolean = true,
    val shade: WidgetShade = WidgetShade.SYSTEM,
    val background: WidgetBackground = WidgetBackground.OPAQUE,
    val text: WidgetText = WidgetText.AUTO,
) {
    /** Look, hue and light or dark change something only where a ground shows. */
    val colourApplies: Boolean get() = background != WidgetBackground.NONE

    /** The hue and light or dark are the app's while the widgets follow it. */
    val ownColourApplies: Boolean get() = colourApplies && !follow

    /** The text colour is a choice only without a ground; with one, the text comes with the look or the wallpaper. */
    val textApplies: Boolean get() = background == WidgetBackground.NONE

    /** Whether the widgets are dark, for a phone that is [phoneDark] and an app that is [appDark] there. */
    fun dark(phoneDark: Boolean, appDark: Boolean): Boolean = when {
        follow -> appDark
        shade == WidgetShade.SYSTEM -> phoneDark
        else -> shade == WidgetShade.DARK
    }

    companion object {
        /** The look a new install starts with: it follows the app, with the app's start [look] and [hue] ready for its own. */
        fun start(look: Look, hue: Int): WidgetLook = WidgetLook(look = look, hue = hue)

        /** A stored line as written by [encode]; anything unreadable gives [start], which follows the app. */
        fun decode(line: String?, start: WidgetLook): WidgetLook {
            val parts = line?.split(SEPARATOR) ?: return start
            if (parts.size != PARTS) return start
            return WidgetLook(
                follow = parts[0] == "1",
                look = Look.entries.firstOrNull { it.name == parts[1] } ?: start.look,
                hue = parts[2].toIntOrNull()?.let { Math.floorMod(it, FULL_TURN) } ?: start.hue,
                shade = WidgetShade.entries.firstOrNull { it.name == parts[3] } ?: start.shade,
                background = WidgetBackground.entries.firstOrNull { it.name == parts[4] } ?: start.background,
                text = WidgetText.entries.firstOrNull { it.name == parts[5] } ?: start.text,
            )
        }

        fun encode(look: WidgetLook): String = listOf(
            if (look.follow) "1" else "0", look.look.name, look.hue, look.shade.name, look.background.name, look.text.name,
        ).joinToString(SEPARATOR)

        private const val SEPARATOR = ";"
        private const val PARTS = 6
        private const val FULL_TURN = 360
    }
}

/**
 * Every colour a widget draws with, as ARGB, for one state of light or dark. "Ground" is the widget's own
 * background (its [scheme], with [groundAlpha]); "card" is what stands on it, like a list. Without a ground
 * the card is clear and everything takes the text colour that reads on the wallpaper.
 */
data class WidgetPalette(
    val scheme: Scheme,
    val groundAlpha: Double,
    val ink: Int,
    val muted: Int,
    val main: Int,
    val onMain: Int,
    val button: Int,
    val buttonInk: Int,
    val card: Int,
    val cardInk: Int,
    val cardMuted: Int,
    val cardLine: Int,
    val cardAccent: Int,
    val cardAccentSoft: Int,
    /** The outline of a card in the contrast look, clear in the others. */
    val cardEdge: Int,
) {
    /** The flat colour of the ground with its alpha; a gradient or wash is drawn as a picture over it. */
    val ground: Int get() = alpha(scheme.ground, groundAlpha)

    val hasGround: Boolean get() = groundAlpha > 0.0

    companion object {
        /**
         * The palette for [settings] when the widgets are [dark], with the app's look and hue for a
         * widget look that follows the app. [wallpaper] is the main colour of the wallpaper as Android
         * reports it, null when unknown; it decides the text where the wallpaper shows through.
         */
        fun of(settings: WidgetLook, appLook: Look, appHue: Int, dark: Boolean, wallpaper: Int?): WidgetPalette {
            val look = if (settings.follow) appLook else settings.look
            val hue = if (settings.follow) appHue else settings.hue
            val scheme = Looks.scheme(look, hue, dark)

            // The two plain inks of every hue: the paper look's, which read on any light or dark wallpaper.
            val darkInk = Looks.scheme(Look.PAPER, hue, false).ink
            val lightInk = Looks.scheme(Look.PAPER, hue, true).ink

            return when (settings.background) {
                WidgetBackground.OPAQUE -> grounded(scheme, WidgetBackground.OPAQUE.alpha, scheme.groundInk, scheme.groundMuted, darkInk, lightInk)
                WidgetBackground.HALF -> {
                    // Half the wallpaper shows through, so the text must read on the mix of both (Weatherfold QA-17 F4).
                    val half = WidgetBackground.HALF.alpha
                    val behind = wallpaper?.let { Looks.over(alpha(scheme.ground, half), opaque(it)) }
                    // Where neither plain ink reaches 4.5 : 1 on the mix, black or white (Lazy Moves WidgetInk).
                    val black = Looks.scheme(Look.CONTRAST, hue, false).groundInk
                    val white = Looks.scheme(Look.CONTRAST, hue, true).groundInk
                    val ink = if (behind == null) scheme.groundInk else readable(behind, listOf(scheme.groundInk, darkInk, lightInk, black, white))
                    grounded(scheme, half, ink, if (ink == scheme.groundInk) scheme.groundMuted else alpha(ink, MUTED), darkInk, lightInk)
                }
                WidgetBackground.NONE -> {
                    val ink = when (settings.text) {
                        WidgetText.LIGHT -> lightInk
                        WidgetText.DARK -> darkInk
                        WidgetText.AUTO -> wallpaper?.let { readable(opaque(it), listOf(lightInk, darkInk)) } ?: lightInk
                    }
                    bare(scheme, ink, if (ink == lightInk) darkInk else lightInk)
                }
            }
        }

        // With a ground: the look's own colours; the cards keep theirs.
        private fun grounded(scheme: Scheme, groundAlpha: Double, ink: Int, muted: Int, darkInk: Int, lightInk: Int): WidgetPalette {
            // The look's accent belongs to its own ink; with an ink from the wallpaper the buttons take that ink.
            val own = ink == scheme.groundInk
            return WidgetPalette(
                scheme = scheme, groundAlpha = groundAlpha, ink = ink, muted = muted,
                main = if (own) scheme.groundAccent else ink,
                onMain = if (own) scheme.groundOnAccent else if (Looks.luminance(ink) > HALF_LIGHT) darkInk else lightInk,
                button = if (own) scheme.bar else alpha(ink, BUTTON),
                buttonInk = ink,
                card = scheme.surface, cardInk = scheme.ink, cardMuted = scheme.muted, cardLine = scheme.line,
                cardAccent = scheme.accent, cardAccentSoft = alpha(scheme.accent, SOFT),
                cardEdge = scheme.edge,
            )
        }

        // Without a ground: no card either; everything takes the ink that reads on the wallpaper.
        private fun bare(scheme: Scheme, ink: Int, other: Int) = WidgetPalette(
            scheme = scheme, groundAlpha = 0.0, ink = ink, muted = alpha(ink, MUTED),
            main = ink, onMain = other, button = alpha(ink, BUTTON), buttonInk = ink,
            card = CLEAR, cardInk = ink, cardMuted = alpha(ink, MUTED), cardLine = alpha(ink, LINE),
            cardAccent = ink, cardAccentSoft = alpha(ink, BUTTON), cardEdge = CLEAR,
        )

        // The first ink that reaches 4.5 : 1 on [behind], else the one that comes closest.
        internal fun readable(behind: Int, inks: List<Int>): Int =
            inks.firstOrNull { Looks.contrast(it, behind) >= AA } ?: inks.maxBy { Looks.contrast(it, behind) }

        private fun opaque(colour: Int): Int = colour or OPAQUE_ALPHA

        internal fun alpha(colour: Int, part: Double): Int {
            val base = (colour ushr ALPHA_SHIFT) / FULL
            val value = Math.round(base * part * FULL).toInt()
            return (value shl ALPHA_SHIFT) or (colour and RGB)
        }

        /** WCAG AA for normal text. */
        const val AA = 4.5

        private const val MUTED = 0.78
        private const val BUTTON = 0.16
        private const val SOFT = 0.12
        private const val LINE = 0.2
        private const val HALF_LIGHT = 0.5
        private const val CLEAR = 0
        private const val FULL = 255.0
        private const val ALPHA_SHIFT = 24
        private const val RGB = 0xFFFFFF
        private const val OPAQUE_ALPHA = -0x1000000
    }
}
