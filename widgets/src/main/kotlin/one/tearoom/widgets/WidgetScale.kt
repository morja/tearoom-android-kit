package one.tearoom.widgets

import kotlin.math.min

/*
 * The mechanism of a widget's sizes (ADR-0011, after Weatherfold ADR 0013): every size is a share of the
 * widget's size, k = its size ÷ a reference size, held between two bounds. The numbers on top (frame, type
 * roles, buttons) are each app's design and live in its own metrics.
 */

/** A widget size as a launcher lays it out, in dp. */
data class WidgetReference(val w: Float, val h: Float) {
    companion object {
        // Nova on Mathis' phone (Cockpit docs/android-widget-sheet.md): 2×2, 5×2 and 5×4 as laid out.
        val NOVA_2X2 = WidgetReference(160f, 168f)
        val NOVA_5X2 = WidgetReference(327f, 168f)
        val NOVA_5X4 = WidgetReference(327f, 364f)
    }
}

object WidgetScale {
    /**
     * k for a widget laid out at [w] × [h] dp against [reference]: the smaller of the two ratios, so the
     * content fits both ways, held between [min] and [max].
     */
    fun k(w: Float, h: Float, reference: WidgetReference, min: Float, max: Float): Float =
        min(w / reference.w, h / reference.h).coerceIn(min, max)
}
