package one.tearoom.widgets

import android.app.Application
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Leaves and blocks taken from a laid-out widget (ADR-0011), as the sheets of Paperboat and Mellowbell lay theirs out. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class SheetViewsTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private val title = View.generateViewId()
    private val step = View.generateViewId()
    private val mark = View.generateViewId()

    // A 200 × 100 px widget: a card with a title and a step, a hidden line, an empty text and the mark in the corner.
    private fun widget(stepText: String): FrameLayout {
        val root = FrameLayout(app)
        val card = LinearLayout(app).apply {
            orientation = LinearLayout.VERTICAL
            background = ColorDrawable(0)
            addView(TextView(app).apply { id = title; text = "Sessions"; textSize = 12f; maxLines = 1 })
            addView(TextView(app).apply { id = step; text = stepText; textSize = 12f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            addView(TextView(app).apply { text = "hidden"; visibility = View.GONE })
            addView(TextView(app).apply { text = "" })
        }
        root.addView(card, FrameLayout.LayoutParams(160, 60).apply { leftMargin = 20; topMargin = 20 })
        root.addView(ImageView(app).apply { id = mark }, FrameLayout.LayoutParams(10, 10).apply { leftMargin = 190; topMargin = 90 })
        root.measure(View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 200, 100)
        return root
    }

    @Test
    fun visibleTextsAndIconsAreLeavesInWidgetCoordinates() {
        val views = SheetViews(widget("Breathe"), sentences = setOf(step), ornaments = setOf(mark))
        assertEquals(3, views.leaves.size)
        val first = views.leaves.first()
        assertEquals(20, first.box.left)
        assertEquals(20, first.box.top)
        assertEquals("Sessions", first.text?.text)
        assertTrue(views.leaves.last().ornament)
        // The card, then the two texts; the mark is no block.
        assertEquals(SheetBox(20, 20, 180, 80), views.blocks.first())
        assertEquals(3, views.blocks.size)
    }

    @Test
    fun aLongSentenceIsShortenedNotCut() {
        val root = widget("Breathe in slowly and let the shoulders sink with every breath out")
        val findings = SheetViews.check(root, density = 1f, sentences = setOf(step), ornaments = setOf(mark))
        assertTrue(findings.toString(), findings.any { it.rule == "shortened" && it.level == "warn" })
        val strict = SheetViews.check(root, density = 1f, sentences = emptySet(), ornaments = setOf(mark))
        assertTrue(strict.toString(), strict.any { it.rule == "cut" && it.level == "error" })
    }

    @Test
    fun nothingButTheFrameIsBlocked() {
        val root = widget("Breathe")
        (root.getChildAt(0) as ViewGroup).background = null
        val views = SheetViews(root, emptySet(), setOf(mark))
        assertEquals(2, views.blocks.size)
    }
}
