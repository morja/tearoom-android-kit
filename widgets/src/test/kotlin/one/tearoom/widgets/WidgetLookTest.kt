package one.tearoom.widgets

import one.tearoom.looks.Look
import one.tearoom.looks.Looks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The widget look and its palette (ADR-0011): the controls, the stored line and the text on every wallpaper. */
class WidgetLookTest {
    // An app's start look; the kit has none of its own.
    private val start = WidgetLook.start(Look.WATERCOLOUR, 50)

    private val darkWall = 0xFF1B2330.toInt()
    private val lightWall = 0xFFD8D1C5.toInt()

    @Test
    fun storedLineComesBack() {
        val look = WidgetLook(look = Look.GRADIENT, hue = 205, follow = false, shade = WidgetShade.DARK, background = WidgetBackground.HALF, text = WidgetText.LIGHT)
        assertEquals(look, WidgetLook.decode(WidgetLook.encode(look), start))
    }

    @Test
    fun unreadableLineFollowsTheApp() {
        assertEquals(start, WidgetLook.decode(null, start))
        assertEquals(start, WidgetLook.decode("nonsense", start))
        assertTrue(start.follow)
    }

    @Test
    fun unknownPartsTakeTheStart() {
        val other = WidgetLook.start(Look.PAPER, 205).copy(background = WidgetBackground.HALF)
        val read = WidgetLook.decode("0;NOPE;x;NOPE;NOPE;NOPE", other)
        assertEquals(other.copy(follow = false), read)
        assertEquals(10, WidgetLook.decode("1;PAPER;370;SYSTEM;OPAQUE;AUTO", start).hue)
    }

    @Test
    fun controlsShowOnlyWhereTheyChangeSomething() {
        assertTrue(start.copy(background = WidgetBackground.NONE).textApplies)
        assertFalse(start.copy(background = WidgetBackground.NONE).colourApplies)
        assertFalse(start.copy(follow = true).ownColourApplies)
        assertTrue(start.copy(follow = false).ownColourApplies)
        assertFalse(start.copy(background = WidgetBackground.HALF).textApplies)
    }

    @Test
    fun lightOrDarkFollowsTheChoice() {
        assertTrue(start.copy(follow = true).dark(phoneDark = false, appDark = true))
        assertTrue(start.copy(follow = false, shade = WidgetShade.SYSTEM).dark(phoneDark = true, appDark = false))
        assertFalse(start.copy(follow = false, shade = WidgetShade.LIGHT).dark(phoneDark = true, appDark = true))
    }

    @Test
    fun withoutGroundTheWallpaperPicksTheText() {
        val none = start.copy(background = WidgetBackground.NONE)
        val onDark = WidgetPalette.of(none, Look.WATERCOLOUR, 50, false, darkWall)
        val onLight = WidgetPalette.of(none, Look.WATERCOLOUR, 50, false, lightWall)
        assertTrue(Looks.luminance(onDark.ink) > Looks.luminance(onLight.ink))
        assertTrue(Looks.contrast(onDark.ink, darkWall) >= WidgetPalette.AA)
        assertTrue(Looks.contrast(onLight.ink, lightWall) >= WidgetPalette.AA)
        assertFalse(onDark.hasGround)
    }

    @Test
    fun chosenTextColourWins() {
        val light = WidgetPalette.of(start.copy(background = WidgetBackground.NONE, text = WidgetText.LIGHT), Look.PAPER, 50, false, lightWall)
        assertEquals(Looks.scheme(Look.PAPER, 50, true).ink, light.ink)
    }

    @Test
    fun opaqueKeepsTheLooksOwnInk() {
        for (look in Look.entries) for (dark in listOf(false, true)) {
            val palette = WidgetPalette.of(start.copy(follow = false, look = look, hue = 50), look, 50, dark, darkWall)
            assertEquals(Looks.scheme(look, 50, dark).groundInk, palette.ink)
        }
    }

    // Every look, every 30 degrees, light and dark, half ground on a dark and a light wallpaper: the text reads.
    @Test
    fun halfGroundReadsOnBothWallpapers() {
        for (look in Look.entries) for (hue in 0 until 360 step 30) for (dark in listOf(false, true)) for (wall in listOf(darkWall, lightWall)) {
            val settings = start.copy(follow = false, look = look, hue = hue, background = WidgetBackground.HALF)
            val palette = WidgetPalette.of(settings, look, hue, dark, wall)
            val behind = Looks.over(palette.ground, wall)
            val ratio = Looks.contrast(palette.ink, behind)
            assertTrue("$look $hue dark=$dark wall=${Integer.toHexString(wall)}: $ratio", ratio >= WidgetPalette.AA)
        }
    }
}
