package one.tearoom.looks

/**
 * All colours of a look, as ARGB. The ground is what shows behind everything, from [ground] to
 * [groundEnd]; what stands on it directly takes the `ground…` colours, and what stands on a slip, a
 * card or a sheet ([surface], [sheet]) the plain ones. [bar] is laid over the ground under a top or
 * bottom bar, [line] divides on a surface, [edge] is the hard outline of the contrast look (clear in the
 * others). [wash] are the three colours of a watercolour ground, laid on at [strength] (see [Wash]),
 * and [shadow] is what a card throws on it, clear where it throws none.
 *
 * Each app maps these to its own tokens; the kit has no theme layer (ADR-0004, ADR-0009).
 */
data class Scheme(
    val ground: Int,
    val groundEnd: Int,
    val groundInk: Int,
    val groundMuted: Int,
    val groundAccent: Int,
    val groundOnAccent: Int,
    val bar: Int,
    val surface: Int,
    val sheet: Int,
    val ink: Int,
    val muted: Int,
    val line: Int,
    val accent: Int,
    val onAccent: Int,
    val edge: Int,
    val wash: List<Int> = emptyList(),
    val strength: Double = 0.0,
    val shadow: Int = 0,
) {
    /**
     * The ground is light, so the system bars over it take dark symbols: its words are darker than the
     * ground itself. Compared with the ground, not a fixed line, because Dusk's words are a dim light.
     */
    val lightGround: Boolean get() = Looks.luminance(groundInk) < Looks.luminance(ground)
}
