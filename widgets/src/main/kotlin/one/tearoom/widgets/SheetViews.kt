package one.tearoom.widgets

import android.content.res.Resources
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

/**
 * The leaves and blocks of a laid-out widget for [SheetRules] (ADR-0011): leaves are the visible texts and
 * icons, blocks anything with a ground. The app names the [sentences] that may end in an ellipsis and the
 * [ornaments] that sit on purpose at the edge or over a card, by view id.
 */
class SheetViews(private val root: View, private val sentences: Set<Int>, private val ornaments: Set<Int>) {
    val leaves = mutableListOf<SheetLeaf>()
    val blocks = mutableListOf<SheetBox>()

    init {
        walk(root, 0, 0)
    }

    // Visible views by their place in the widget.
    private fun walk(view: View, x: Int, y: Int) {
        if (view.visibility != View.VISIBLE) return
        val left = x + view.left
        val top = y + view.top
        val box = SheetBox(left, top, left + view.width, top + view.height)
        val ornament = view.id in ornaments
        if (view is ViewGroup) {
            if (view !== root && view.background != null && !ornament) blocks += box
            for (i in 0 until view.childCount) walk(view.getChildAt(i), left, top)
        } else if (view is TextView || view is ImageView) {
            if ((view as? TextView)?.text?.isEmpty() == true) return
            leaves += SheetLeaf(name(view), box, ornament, (view as? TextView)?.let(::text))
            if (!ornament) blocks += box
        }
    }

    private fun text(view: TextView): SheetText {
        val layout = view.layout
        val lines = layout?.let {
            val ellipsized = (0 until it.lineCount).any { line -> it.getEllipsisCount(line) > 0 }
            SheetLines(ellipsized, it.height, view.height - view.compoundPaddingTop - view.compoundPaddingBottom)
        }
        return SheetText(view.text.toString(), view.textSize, view.id in sentences, lines)
    }

    // The id's name from the app's resources; a view without one (or with a generated id) by its class.
    private fun name(view: View): String {
        if (view.id == View.NO_ID) return view.javaClass.simpleName
        return try {
            view.resources.getResourceEntryName(view.id)
        } catch (_: Resources.NotFoundException) {
            "${view.javaClass.simpleName}#${view.id}"
        }
    }

    companion object {
        /** The findings of [SheetRules] on [root], laid out at [density]; [edge] in dp, 0 for a widget without a frame. */
        fun check(root: View, density: Float, sentences: Set<Int>, ornaments: Set<Int>, edge: Int = SheetRules.EDGE): List<SheetFinding> {
            val views = SheetViews(root, sentences, ornaments)
            return SheetRules(root.width, root.height, density, edge).check(views.leaves, views.blocks)
        }
    }
}
