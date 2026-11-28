package one.tearoom.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

/** k from a widget's size against a reference, held between two bounds (ADR-0011). */
class WidgetScaleTest {
    private fun k(w: Float, h: Float, reference: WidgetReference = WidgetReference.NOVA_2X2) = WidgetScale.k(w, h, reference, 0.9f, 1.3f)

    @Test
    fun theReferenceIsOne() {
        assertEquals(1f, k(160f, 168f), 0.0001f)
        assertEquals(1f, k(327f, 168f, WidgetReference.NOVA_5X2), 0.0001f)
        assertEquals(1f, k(327f, 364f, WidgetReference.NOVA_5X4), 0.0001f)
    }

    @Test
    fun theTighterSideDecides() {
        // Twice as wide but only a little higher: the height holds k down.
        assertEquals(184.8f / 168f, k(320f, 184.8f), 0.0001f)
    }

    @Test
    fun kStaysBetweenItsBounds() {
        assertEquals(0.9f, k(100f, 100f), 0.0001f)
        assertEquals(1.3f, k(400f, 400f), 0.0001f)
    }
}
