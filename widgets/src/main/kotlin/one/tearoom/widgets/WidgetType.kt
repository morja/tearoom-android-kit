package one.tearoom.widgets

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint

/**
 * Text on a widget measured with the real font at the phone's text size (ADR-0011): a widget sets its text
 * in sp, so the text size applies on top, and its heights and widths are measured, never guessed per
 * letter. Results in dp.
 */
class WidgetType(private val context: Context) {

    /** The faces widgets use: regular text, medium for names and buttons, light for large numbers and clocks. */
    enum class Face(val family: String) { REGULAR("sans-serif"), MEDIUM("sans-serif-medium"), LIGHT("sans-serif-light") }

    /** Height of one line of [sp] in dp, as a text view lays it out (with the font's padding). */
    fun line(sp: Float, face: Face = Face.REGULAR): Float {
        val metrics = paint(sp, face).fontMetrics
        return (metrics.bottom - metrics.top) / density
    }

    /** Height of one line without the font's padding, for a text view that leaves it out (a clock). */
    fun tightLine(sp: Float, face: Face = Face.REGULAR): Float {
        val metrics = paint(sp, face).fontMetrics
        return (metrics.descent - metrics.ascent) / density
    }

    /** Width of [text] in dp at [sp]; [tabular] for digits of equal width, as clocks have them. */
    fun width(text: String, sp: Float, face: Face = Face.REGULAR, tabular: Boolean = false): Float =
        paint(sp, face).apply { if (tabular) fontFeatureSettings = TABULAR }.measureText(text) / density

    /** Whether [text] at [sp] fits [room] dp. */
    fun fits(text: String, sp: Float, room: Float, face: Face = Face.REGULAR, tabular: Boolean = false): Boolean =
        width(text, sp, face, tabular) <= room

    private val density get() = context.resources.displayMetrics.density

    private fun paint(sp: Float, face: Face): TextPaint {
        // Computed outside `apply`: TextPaint has a `density` of its own (1.0), which would shadow ours (Weatherfold).
        val px = sp * context.resources.configuration.fontScale * density
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = px
            typeface = Typeface.create(face.family, Typeface.NORMAL)
        }
    }

    private companion object {
        const val TABULAR = "tnum"
    }
}
