package one.tearoom.looks

import java.io.File

/** One case of `looks/theme-vectors.json`: a look at a hue, light or dark, with every colour it should give. */
data class Vector(val look: Look, val hue: Int, val dark: Boolean, val colours: Map<String, Int>, val wash: List<Int>, val strength: Double)

/**
 * Reads the vector file, the one reference for this module and Paperboat's Swift side. It is a flat
 * list of flat objects (strings, numbers, booleans, a list of strings), so a small reader is enough and
 * the module needs no JSON library.
 */
object Vectors {
    val file = File("theme-vectors.json")

    fun read(): List<Vector> {
        val text = file.readText()
        var at = 0

        fun space() { while (at < text.length && text[at].isWhitespace()) at++ }
        fun expect(c: Char) { space(); check(text[at] == c) { "expected $c at $at" }; at++ }
        fun peek(): Char { space(); return text[at] }

        fun string(): String {
            expect('"')
            val end = text.indexOf('"', at)
            return text.substring(at, end).also { at = end + 1 }
        }

        fun value(): Any = when (peek()) {
            '"' -> string()
            '[' -> {
                expect('[')
                buildList { while (peek() != ']') { add(value()); if (peek() == ',') at++ } }.also { expect(']') }
            }
            't' -> true.also { at += 4 }
            'f' -> false.also { at += 5 }
            else -> {
                val start = at
                while (at < text.length && (text[at].isDigit() || text[at] in "-+.eE")) at++
                text.substring(start, at).toDouble()
            }
        }

        fun row(): Map<String, Any> {
            expect('{')
            return buildMap { while (peek() != '}') { val key = string(); expect(':'); put(key, value()); if (peek() == ',') at++ } }.also { expect('}') }
        }

        expect('[')
        val rows = buildList { while (peek() != ']') { add(row()); if (peek() == ',') at++ } }

        fun colour(value: Any) = (value as String).toLong(16).toInt()

        return rows.map { row ->
            Vector(
                look = Look.valueOf((row["look"] as String).uppercase()),
                hue = (row["hue"] as Double).toInt(),
                dark = row["dark"] as Boolean,
                colours = row.filterValues { it is String }.filterKeys { it != "look" }.mapValues { colour(it.value) },
                wash = (row["wash"] as List<*>).map { colour(it!!) },
                strength = row["strength"] as Double,
            )
        }
    }
}
