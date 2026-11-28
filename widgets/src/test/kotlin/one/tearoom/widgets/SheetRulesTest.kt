package one.tearoom.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each layout rule of the widget sheet on a few rectangles (ADR-0011), at density 2: 8 dp are 16 px. */
class SheetRulesTest {
    private val rules = SheetRules(width = 200, height = 100, density = 2f)

    // A text block in the middle, 20 px from every side but its own size.
    private fun leaf(name: String, box: SheetBox, text: SheetText? = null, ornament: Boolean = false) = SheetLeaf(name, box, ornament, text)
    private fun words(size: Float = 28f, sentence: Boolean = false, lines: SheetLines? = SheetLines(false, 30, 30)) = SheetText("Morning", size, sentence, lines)
    private fun check(vararg leaves: SheetLeaf) = rules.check(leaves.toList(), leaves.filter { !it.ornament }.map { it.box })
    private fun rules(findings: List<SheetFinding>) = findings.map { it.rule }

    private val centred = SheetBox(20, 20, 180, 80)

    @Test
    fun aCalmWidgetHasNoFindings() {
        assertEquals(emptyList<SheetFinding>(), check(leaf("title", centred, words())))
    }

    @Test
    fun aCutValueIsAnErrorAndAShortenedSentenceAWarning() {
        val cut = check(leaf("time", centred, words(lines = SheetLines(true, 30, 30))))
        assertEquals(listOf(SheetFinding("error", "cut", "time \"Morning\" ends in an ellipsis")), cut)
        val shortened = check(leaf("step", centred, words(sentence = true, lines = SheetLines(true, 30, 30))))
        assertEquals(listOf(SheetFinding("warn", "shortened", "step ends in an ellipsis")), shortened)
    }

    @Test
    fun hiddenLinesTinyTextAndNoLayout() {
        assertEquals(listOf("cut-lines"), rules(check(leaf("name", centred, words(lines = SheetLines(false, 60, 40))))))
        // One px of slack, as a text view rounds.
        assertEquals(emptyList<String>(), rules(check(leaf("name", centred, words(lines = SheetLines(false, 41, 40))))))
        assertEquals(listOf("tiny"), rules(check(leaf("small", centred, words(size = 19f)))))
        assertEquals(emptyList<String>(), rules(check(leaf("unlaid", centred, words(lines = null)))))
    }

    @Test
    fun clippedAndNearTheEdge() {
        val past = check(leaf("icon", SheetBox(20, 20, 210, 80)))
        assertTrue(rules(past).containsAll(listOf("clipped", "edge")))
        val near = check(leaf("icon", SheetBox(10, 20, 190, 80)))
        assertEquals(listOf(SheetFinding("error", "edge", "icon is closer than 8 dp to the edge")), near)
    }

    @Test
    fun ornamentsMayTouchTheEdgeAndOverlap() {
        val mark = leaf("debug_mark", SheetBox(190, 90, 200, 100), ornament = true)
        assertEquals(emptyList<SheetFinding>(), check(leaf("title", centred, words()), mark))
    }

    @Test
    fun aWidgetWithoutFrameAllowsTheEdge() {
        val bare = SheetRules(200, 100, 2f, edge = 0)
        assertEquals(emptyList<String>(), rules(bare.check(listOf(leaf("circle", SheetBox(0, 0, 200, 100))), listOf(SheetBox(0, 0, 200, 100)))))
    }

    @Test
    fun overlapsAreFoundOnce() {
        val a = leaf("a", SheetBox(20, 20, 120, 80))
        val b = leaf("b", SheetBox(100, 20, 180, 80))
        assertEquals(listOf(SheetFinding("error", "overlap", "a and b overlap")), check(a, b))
        // Touching edges do not overlap.
        assertEquals(emptyList<SheetFinding>(), check(leaf("a", SheetBox(20, 20, 100, 80)), leaf("b", SheetBox(100, 20, 180, 80))))
    }

    @Test
    fun unevenFreeSpace() {
        val low = check(leaf("title", SheetBox(20, 40, 180, 84)))
        assertEquals(listOf(SheetFinding("error", "uneven-v", "free space above 20 dp, below 8 dp")), low)
        val left = check(leaf("title", SheetBox(20, 20, 160, 80)))
        assertEquals(listOf(SheetFinding("error", "uneven-h", "free space left 10 dp, right 20 dp")), left)
    }

    @Test
    fun boxesFollowAndroidsRect() {
        val empty = SheetBox(5, 5, 5, 20)
        assertTrue(empty.isEmpty)
        assertEquals(centred, centred.union(empty))
        assertEquals(centred, empty.union(centred))
        assertEquals(SheetBox(0, 0, 180, 80), centred.union(SheetBox(0, 0, 10, 10)))
        assertTrue(!empty.contains(empty))
    }
}
