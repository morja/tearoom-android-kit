package one.tearoom.looks

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

/**
 * The ground of the Watercolour look: one small picture (`looks/make-wash`) whose red, green and blue
 * say how far each of the three colours of [Scheme.wash] reaches, tinted with [Looks.washMatrix]. One
 * picture serves every hue and every app; an AGSL shader would need Android 13 (Paperboat's ADR-0023).
 */
object Wash {
    /**
     * The untinted picture, as a drawable resource. Compose paints it with its own colour filter:
     * `paint(painterResource(Wash.picture), contentScale = ContentScale.Crop,
     * colorFilter = ColorFilter.colorMatrix(ColorMatrix(Looks.washMatrix(scheme))))`.
     */
    val picture: Int get() = R.drawable.looks_wash

    /**
     * The picture tinted for [scheme], at its own size (360 by 640), for what draws a bitmap: a
     * widget, a notification, a canvas. Null when the scheme has no wash, that is, outside Watercolour.
     */
    fun tinted(context: Context, scheme: Scheme): Bitmap? {
        if (scheme.wash.isEmpty()) return null
        val wash = BitmapFactory.decodeResource(context.resources, picture) ?: return null
        val tinted = Bitmap.createBitmap(wash.width, wash.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(Looks.washMatrix(scheme)) }
        Canvas(tinted).drawBitmap(wash, 0f, 0f, paint)
        return tinted
    }
}
