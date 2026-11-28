package one.tearoom.looks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The looks of ADR-0009, taken over with their tests from Paperboat (ADR-0023): the same colours as the
 * vectors that Paperboat's Swift side tests against too, and readable at every hue.
 */
class LooksTest {
    @Test
    fun coloursMatchTheVectorsOfBothSides() {
        val vectors = Vectors.read()
        assertEquals(48, vectors.size)
        vectors.forEach { row ->
            val scheme = Looks.scheme(row.look, row.hue, row.dark)
            val fields = mapOf(
                "ground" to scheme.ground, "ground_end" to scheme.groundEnd, "ground_ink" to scheme.groundInk,
                "ground_muted" to scheme.groundMuted, "ground_accent" to scheme.groundAccent, "ground_on_accent" to scheme.groundOnAccent,
                "bar" to scheme.bar, "surface" to scheme.surface, "sheet" to scheme.sheet, "ink" to scheme.ink, "muted" to scheme.muted,
                "line" to scheme.line, "accent" to scheme.accent, "on_accent" to scheme.onAccent, "edge" to scheme.edge, "shadow" to scheme.shadow,
            )
            assertEquals(fields.keys, row.colours.keys)
            fields.forEach { (name, value) -> assertSame("${row.look} ${row.hue} $name", row.colours.getValue(name), value) }
            assertEquals(row.wash.size, scheme.wash.size)
            row.wash.zip(scheme.wash).forEach { (want, have) -> assertSame("${row.look} wash", want, have) }
            assertEquals(row.strength, scheme.strength, 0.0)
        }
    }

    /** Rounding may differ by one step between a language and the next. */
    private fun assertSame(what: String, want: Int, have: Int) {
        listOf(24, 16, 8, 0).forEach { shift ->
            assertTrue("$what: ${want.toUInt().toString(16)} is not ${have.toUInt().toString(16)}", abs((want ushr shift and 0xFF) - (have ushr shift and 0xFF)) <= 1)
        }
    }

    /** What the ground can show: its two ends, and paper under the strongest wash. */
    private fun grounds(scheme: Scheme): List<Int> {
        val washed = scheme.wash.getOrNull(1)?.let { strongest ->
            val laid = (scheme.strength * 255).toInt() shl 24 or (strongest and 0xFFFFFF)
            Looks.over(laid, scheme.ground)
        }
        return listOfNotNull(scheme.ground, scheme.groundEnd, washed)
    }

    private fun readable(what: String, top: Int, under: Int, least: Double = 4.5) {
        val solid = Looks.over(top, under)
        assertTrue("$what: ${Looks.contrast(solid, under)}", Looks.contrast(solid, under) >= least - 0.02)
    }

    @Test
    fun everyLookReadsAtEveryHue() {
        Look.entries.forEach { look ->
            listOf(false, true).forEach { dark ->
                (0..359).forEach { hue ->
                    val scheme = Looks.scheme(look, hue, dark)
                    val what = "$look $hue dark=$dark"
                    grounds(scheme).forEach { ground ->
                        readable("$what words on the ground", scheme.groundInk, ground)
                        readable("$what quiet words on the ground", scheme.groundMuted, ground)
                        readable("$what the chosen tab on the ground", scheme.groundAccent, ground, least = 3.0)
                        readable("$what words on the bar", scheme.groundInk, Looks.over(scheme.bar, ground))
                        val slip = Looks.over(scheme.surface, ground)
                        readable("$what words on a slip", scheme.ink, slip)
                        readable("$what quiet words on a slip", scheme.muted, slip)
                        readable("$what links on a slip", scheme.accent, slip)
                    }
                    readable("$what words on the chosen tab", scheme.groundOnAccent, scheme.groundAccent)
                    readable("$what words on a button", scheme.onAccent, scheme.accent)
                    readable("$what words on a sheet", scheme.ink, scheme.sheet)
                    readable("$what quiet words on a sheet", scheme.muted, scheme.sheet)
                    readable("$what links on a sheet", scheme.accent, scheme.sheet)
                }
            }
        }
    }

    @Test
    fun cardsAndWordsHoldOverTheWholeWash() {
        val points = WashPicture.points()

        listOf(false, true).forEach { dark ->
            (0..359 step 5).forEach { hue ->
                val scheme = Looks.scheme(Look.WATERCOLOUR, hue, dark)
                val matrix = Looks.washMatrix(scheme)
                val what = "hue $hue dark=$dark"
                points.map { WashPicture.painted(matrix, it) }.distinct().forEach { ground ->
                    val card = Looks.over(scheme.surface, ground)
                    assertTrue("$what: a card ${Looks.contrast(card, ground)}", Looks.contrast(card, ground) >= CARD_APART)
                    readable("$what quiet words", scheme.groundMuted, ground)
                    readable("$what the chosen tab", scheme.groundAccent, ground, least = 3.0)
                    readable("$what words on the bar", scheme.groundInk, Looks.over(scheme.bar, ground))
                }
            }
        }
    }

    @Test
    fun onlyWatercolourHasAWash() {
        Look.entries.forEach { look ->
            listOf(false, true).forEach { dark -> assertEquals("$look", look == Look.WATERCOLOUR, Looks.scheme(look, 50, dark).wash.isNotEmpty()) }
        }
    }

    @Test
    fun duskIsTheSameInLightAndDark() {
        listOf(0, 50, 200, 300).forEach { hue -> assertEquals(Looks.scheme(Look.DUSK, hue, false), Looks.scheme(Look.DUSK, hue, true)) }
        assertTrue(Looks.scheme(Look.DUSK, 50, false).lightGround.not())
    }

    @Test
    fun theFiveFirstLooksKeepTheirSystemBars() {
        // Before Dusk the rule was "words below half the light"; the five looks keep what it gave.
        (Look.entries - Look.DUSK).forEach { look ->
            listOf(false, true).forEach { dark ->
                (0..359 step 15).forEach { hue ->
                    val scheme = Looks.scheme(look, hue, dark)
                    assertEquals("$look $hue dark=$dark", Looks.luminance(scheme.groundInk) < 0.5, scheme.lightGround)
                }
            }
        }
    }

    @Test
    fun theStripHasOneColourEveryThirtyDegrees() {
        assertEquals(13, Looks.strip.size)
        assertEquals(Looks.strip.first(), Looks.strip.last())
    }

    private companion object {
        /** How far a card stands out from the ground, at its weakest point. */
        const val CARD_APART = 1.2
    }
}

/** The watercolour picture as the tests read it, and the ground the colour matrix makes of one point. */
object WashPicture {
    val file = File("src/main/res/drawable-nodpi/looks_wash.png")

    /** Every fourth point of the picture in both directions, each colour once. */
    fun points(): List<Int> {
        val picture = ImageIO.read(file)
        return (0 until picture.height step 4).flatMap { y -> (0 until picture.width step 4).map { x -> picture.getRGB(x, y) } }.distinct()
    }

    fun painted(matrix: FloatArray, point: Int): Int {
        val reach = listOf(point shr 16 and 0xFF, point shr 8 and 0xFF, point and 0xFF)
        val channels = (0..2).map { row ->
            val value = (0..2).sumOf { (matrix[row * 5 + it] * reach[it]).toDouble() } + matrix[row * 5 + 4]
            value.roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channels[0] shl 16) or (channels[1] shl 8) or channels[2]
    }
}
