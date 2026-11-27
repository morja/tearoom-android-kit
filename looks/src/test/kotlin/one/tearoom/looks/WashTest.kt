package one.tearoom.looks

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.imageio.ImageIO
import kotlin.math.abs

/** The Android side: the picture from the module's resources, tinted the way the tests compute it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class WashTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun noPictureOutsideWatercolour() {
        Look.entries.filter { it != Look.WATERCOLOUR }.forEach { look -> assertNull("$look", Wash.tinted(app, Looks.scheme(look, 205, false))) }
    }

    @Test
    fun theTintIsTheColourMatrix() {
        val source = ImageIO.read(WashPicture.file)
        listOf(false, true).forEach { dark ->
            listOf(50, 235).forEach { hue ->
                val scheme = Looks.scheme(Look.WATERCOLOUR, hue, dark)
                val tinted = Wash.tinted(app, scheme)
                assertNotNull(tinted)
                checkNotNull(tinted)
                assertEquals(source.width, tinted.width)
                assertEquals(source.height, tinted.height)

                val matrix = Looks.washMatrix(scheme)
                listOf(0 to 0, 90 to 150, 270 to 355, 130 to 600, 359 to 639, 180 to 320).forEach { (x, y) ->
                    val want = WashPicture.painted(matrix, source.getRGB(x, y))
                    val have = tinted.getPixel(x, y)
                    listOf(16, 8, 0).forEach { shift ->
                        assertTrue("hue $hue dark=$dark at $x,$y", abs((want shr shift and 0xFF) - (have shr shift and 0xFF)) <= 1)
                    }
                }
            }
        }
    }
}
