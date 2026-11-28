package one.tearoom.widgets

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Text measured with the real font at the phone's text size (ADR-0011), drawn with Robolectric's native graphics. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class WidgetTypeTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun at(fontScale: Float): Context =
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { this.fontScale = fontScale })

    @Test
    fun theTextSizeOfThePhoneAppliesOnTop() {
        val normal = WidgetType(at(1f))
        val large = WidgetType(at(1.3f))
        // Glyph advances round per size, so the width grows by about the text size, not exactly.
        val expected = normal.width("Morning practice", 16f) * 1.3f
        assertEquals(expected, large.width("Morning practice", 16f), expected * 0.05f)
        assertTrue(large.line(16f) > normal.line(16f))
    }

    @Test
    fun aLineIsTallerThanItsTightLine() {
        val type = WidgetType(at(1f))
        assertTrue(type.line(22f) >= type.tightLine(22f))
        assertTrue(type.tightLine(22f) > 22f * 0.9f)
    }

    @Test
    fun tabularDigitsAreEqualInWidth() {
        val type = WidgetType(at(1f))
        assertEquals(type.width("11:11", 30f, WidgetType.Face.LIGHT, tabular = true), type.width("88:88", 30f, WidgetType.Face.LIGHT, tabular = true), 0.01f)
    }

    @Test
    fun fitsComparesWithTheRoom() {
        val type = WidgetType(at(1f))
        val width = type.width("Go on", 15f, WidgetType.Face.MEDIUM)
        assertTrue(type.fits("Go on", 15f, width + 1f, WidgetType.Face.MEDIUM))
        assertFalse(type.fits("Go on", 15f, width - 1f, WidgetType.Face.MEDIUM))
    }
}
