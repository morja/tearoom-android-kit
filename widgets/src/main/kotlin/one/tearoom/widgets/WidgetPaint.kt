package one.tearoom.widgets

import android.app.WallpaperManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import one.tearoom.looks.Scheme
import one.tearoom.looks.Wash
import kotlin.math.roundToInt

/*
 * Lays a widget look on RemoteViews (ADR-0011, from Mellowbell ADR-0014). It knows the ground, the
 * picture, the mark and the shapes of a card through the app's ids ([WidgetFrame]), nothing of what a
 * widget shows.
 */

/**
 * The app's ids for what every widget has: its [root] view (the ground, tinted), the ImageView of the ground's
 * [picture] over it, the debug build's [mark], and the two shapes of a card, filled ([card]) and as an outline
 * for the contrast look ([cardEdge]). The shapes carry the app's radii, so they stay the app's resources.
 */
class WidgetFrame(val root: Int, val picture: Int, val mark: Int, val card: Int, val cardEdge: Int)

/**
 * The colours of a widget for the light and the dark of the phone ([day], [night]; the same palette twice
 * when the look is always light or dark) and the one that applies now, whose ground [picture] (a gradient
 * or the watercolour) is drawn for this moment. [mark] puts the debug build's mark in the corner.
 */
class WidgetSkin(val day: WidgetPalette, val night: WidgetPalette, val now: WidgetPalette, val picture: Bitmap?, val mark: Boolean)

/** Draws the ground of [palette] as a picture: the watercolour from the kit, or a gradient; null for one colour. */
fun groundPicture(context: Context, palette: WidgetPalette): Bitmap? {
    if (!palette.hasGround) return null
    val scheme: Scheme = palette.scheme
    if (scheme.wash.isNotEmpty()) return Wash.tinted(context, scheme)
    if (scheme.ground == scheme.groundEnd) return null

    val picture = Bitmap.createBitmap(GRADIENT_PIXELS, GRADIENT_PIXELS, Bitmap.Config.ARGB_8888)
    val size = GRADIENT_PIXELS.toFloat()
    val paint = Paint().apply { shader = LinearGradient(0f, 0f, size, size, scheme.ground, scheme.groundEnd, Shader.TileMode.CLAMP) }
    Canvas(picture).drawRect(0f, 0f, size, size, paint)
    return picture
}

/**
 * The main colour of the home screen's wallpaper as Android reports it (no permission needed), null when it
 * does not, and before Android 8.1, which has no such report.
 */
fun wallpaperColour(context: Context): Int? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
    return try {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
    } catch (_: RuntimeException) {
        null
    }
}

/** Paints [views] in the colours of [skin]; every colour comes for light and for dark, so the launcher switches them. */
@RequiresApi(Build.VERSION_CODES.S)
class WidgetPaint(context: Context, private val views: RemoteViews, private val skin: WidgetSkin, private val frame: WidgetFrame) {
    private val density = context.resources.displayMetrics.density

    /** The ground: one colour, with the picture of a gradient or the watercolour over it, as opaque as chosen. */
    fun ground() {
        background(frame.root) { it.ground }
        val picture = skin.picture
        views.setViewVisibility(frame.picture, if (picture != null) View.VISIBLE else View.GONE)
        if (picture != null) {
            views.setImageViewBitmap(frame.picture, picture)
            views.setInt(frame.picture, "setImageAlpha", (skin.now.groundAlpha * FULL_ALPHA).roundToInt())
        }
        views.setViewVisibility(frame.mark, if (skin.mark) View.VISIBLE else View.GONE)
    }

    /** A card on the ground; the contrast look draws only its outline, and without a ground there is none. */
    fun card(id: Int) {
        if (skin.now.cardEdge != CLEAR) {
            views.setInt(id, "setBackgroundResource", frame.cardEdge)
            background(id) { it.cardEdge }
        } else {
            views.setInt(id, "setBackgroundResource", frame.card)
            background(id) { it.card }
        }
    }

    fun text(id: Int, pick: (WidgetPalette) -> Int) = views.setColorInt(id, "setTextColor", pick(skin.day), pick(skin.night))

    fun icon(id: Int, pick: (WidgetPalette) -> Int) =
        views.setColorStateList(id, "setImageTintList", ColorStateList.valueOf(pick(skin.day)), ColorStateList.valueOf(pick(skin.night)))

    fun background(id: Int, pick: (WidgetPalette) -> Int) =
        views.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(pick(skin.day)), ColorStateList.valueOf(pick(skin.night)))

    /** A round button on the ground, with its icon. */
    fun button(id: Int) {
        background(id) { it.button }
        icon(id) { it.buttonInk }
    }

    /** Text size in sp, so the phone's text size applies on top. */
    fun textSize(id: Int, sp: Float) = views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp)

    /** A square of [dp] with [inset] dp of room around its icon. */
    fun square(id: Int, dp: Float, inset: Float) {
        views.setViewLayoutWidth(id, dp, TypedValue.COMPLEX_UNIT_DIP)
        views.setViewLayoutHeight(id, dp, TypedValue.COMPLEX_UNIT_DIP)
        padding(id, inset, inset, inset, inset)
    }

    fun padding(id: Int, start: Float, top: Float, end: Float, bottom: Float) =
        views.setViewPadding(id, px(start), px(top), px(end), px(bottom))

    fun shown(id: Int, visible: Boolean) = views.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

    private fun px(dp: Float) = (dp * density).roundToInt()

    private companion object {
        const val FULL_ALPHA = 255
        const val CLEAR = 0
    }
}

private const val GRADIENT_PIXELS = 64
