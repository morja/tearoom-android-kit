package one.tearoom.widgets

import kotlin.math.abs

/*
 * The layout rules of the widget sheet (ADR-0011, Cockpit docs/android-widget-sheet.md), from Paperboat's
 * and Mellowbell's sheets. They run on rectangles, so a laid-out widget ([SheetViews]) and a painter that
 * records what it drew can both hand theirs over. Pure Kotlin.
 */

/** One finding, as the sheet lists it: `error` fails the run, `warn` is shown. */
data class SheetFinding(val level: String, val rule: String, val what: String)

/** A rectangle in px, with the semantics of Android's `Rect` (right and bottom exclusive, empty when not wider or higher than zero). */
data class SheetBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val isEmpty: Boolean get() = left >= right || top >= bottom

    fun contains(other: SheetBox): Boolean =
        !isEmpty && left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom

    fun intersects(other: SheetBox): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom

    /** The smallest box around both; an empty [other] changes nothing, an empty box becomes [other]. */
    fun union(other: SheetBox): SheetBox = when {
        other.isEmpty -> this
        isEmpty -> other
        else -> SheetBox(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))
    }
}

/**
 * How a text was laid out: whether a line ends in an ellipsis, and the height its lines [need] against the
 * [room] its view has, both in px.
 */
data class SheetLines(val ellipsized: Boolean, val need: Int, val room: Int)

/**
 * A text on the widget: its words, its size in px, whether it is a [sentence] that may end in an ellipsis by
 * design, and its [lines], null when it was not laid out.
 */
data class SheetText(val text: String, val size: Float, val sentence: Boolean, val lines: SheetLines?)

/**
 * A leaf of the widget, a text or an icon, by [name] and [box]. An [ornament] sits on purpose at the edge or
 * over a card (a badge, the debug mark, the ground's picture).
 */
data class SheetLeaf(val name: String, val box: SheetBox, val ornament: Boolean = false, val text: SheetText? = null)

/**
 * The rules on a widget of [width] × [height] px at [density]: cut text, hidden lines, clipped or overlapping
 * leaves, content nearer than [edge] dp to the edge (0 for a widget without a frame), tiny text and uneven
 * free space around the content.
 */
class SheetRules(private val width: Int, private val height: Int, private val density: Float, private val edge: Int = EDGE) {

    /** The findings for [leaves] and [blocks] (anything with a ground, leaves included), each once, in order. */
    fun check(leaves: List<SheetLeaf>, blocks: List<SheetBox>): List<SheetFinding> {
        val findings = mutableListOf<SheetFinding>()
        val box = SheetBox(0, 0, width, height)

        for (leaf in leaves) {
            leaf.text?.let { findings += text(leaf.name, it) }
            if (!box.contains(leaf.box)) findings += SheetFinding("error", "clipped", "${leaf.name} reaches past the widget")
            val rect = leaf.box
            if (!leaf.ornament && (rect.left < dp(edge) || rect.top < dp(edge) || box.right - rect.right < dp(edge) || box.bottom - rect.bottom < dp(edge))) {
                findings += SheetFinding("error", "edge", "${leaf.name} is closer than $edge dp to the edge")
            }
        }

        // Two texts or icons on top of each other.
        val plain = leaves.filter { !it.ornament }
        for (i in plain.indices) for (j in i + 1 until plain.size) {
            if (plain[i].box.intersects(plain[j].box)) {
                findings += SheetFinding("error", "overlap", "${plain[i].name} and ${plain[j].name} overlap")
            }
        }

        // Free space above and below, left and right of the content.
        if (blocks.isNotEmpty()) {
            val all = blocks.fold(blocks.first()) { around, next -> around.union(next) }
            if (abs(all.top - (box.bottom - all.bottom)) > dp(UNEVEN)) {
                findings += SheetFinding("error", "uneven-v", "free space above ${px(all.top)} dp, below ${px(box.bottom - all.bottom)} dp")
            }
            if (abs(all.left - (box.right - all.right)) > dp(UNEVEN)) {
                findings += SheetFinding("error", "uneven-h", "free space left ${px(all.left)} dp, right ${px(box.right - all.right)} dp")
            }
        }
        return findings.distinct()
    }

    private fun text(name: String, text: SheetText): List<SheetFinding> {
        val findings = mutableListOf<SheetFinding>()
        if (text.size / density < TINY) findings += SheetFinding("error", "tiny", "$name is ${text.size / density} dp")
        val lines = text.lines ?: return findings
        if (lines.ellipsized) {
            findings += if (text.sentence) SheetFinding("warn", "shortened", "$name ends in an ellipsis")
            else SheetFinding("error", "cut", "$name \"${text.text}\" ends in an ellipsis")
        }
        if (lines.need > lines.room + 1) findings += SheetFinding("error", "cut-lines", "$name needs ${px(lines.need)} dp, has ${px(lines.room)}")
        return findings
    }

    private fun dp(value: Int) = (value * density).toInt()
    private fun px(value: Int) = (value / density).toInt()

    companion object {
        /** Nothing but the frame comes nearer to the widget's edge, in dp. */
        const val EDGE = 8

        private const val UNEVEN = 4
        private const val TINY = 10f
    }
}
