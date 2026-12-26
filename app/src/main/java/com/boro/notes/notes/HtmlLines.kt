package com.boro.notes.notes

/**
 * A text block's saved HTML cut into its lines (paragraphs, list items, blank lines), so a photo
 * can be put between two of them. Follows what the rich text editor writes: `<p>` or `<li>` per
 * line, `<br>` for a blank one, lists nested directly inside each other.
 */
internal data class HtmlLine(val html: String, /** The lists it sits in, outermost first: "ul" or "ol". */ val lists: List<String> = emptyList()) {
    val blank get() = html.startsWith("<br")
}

internal object HtmlLines {
    private val tag = Regex("<(/?)([a-zA-Z][a-zA-Z0-9-]*)([^>]*)>")
    private val childless = setOf("br", "img", "hr")

    fun split(html: String): List<HtmlLine> {
        val lines = mutableListOf<HtmlLine>()
        val lists = ArrayDeque<String>()
        var start = -1 // where the line being read began
        var depth = 0
        fun close(end: Int) {
            if (start >= 0) lines += HtmlLine(html.substring(start, end), lists.toList())
            start = -1
            depth = 0
        }
        var at = 0
        for (m in tag.findAll(html)) {
            val name = m.groupValues[2].lowercase()
            val closing = m.groupValues[1].isNotEmpty()
            val single = name in childless || m.groupValues[3].endsWith("/")
            // Loose words outside any tag still make a line.
            if (start < 0 && html.substring(at, m.range.first).isNotBlank()) start = at
            at = m.range.last + 1
            if (depth == 0) when {
                name == "ul" || name == "ol" -> {
                    close(m.range.first)
                    if (closing) lists.removeLastOrNull() else lists.addLast(name)
                    continue
                }
                name == "br" -> {
                    if (start >= 0) close(m.range.first) else lines += HtmlLine(m.value, lists.toList())
                    continue
                }
                !closing && (name == "p" || name == "li") -> close(m.range.first)
            }
            if (start < 0) start = m.range.first
            if (single) continue
            if (!closing) depth++
            else if (depth > 0 && --depth == 0 && (name == "p" || name == "li")) close(at)
        }
        if (start < 0 && html.substring(at).isNotBlank()) start = at
        close(html.length)
        return lines
    }

    fun join(lines: List<HtmlLine>): String = buildString {
        var open = emptyList<String>()
        for (line in lines) {
            val shared = open.zip(line.lists).takeWhile { (a, b) -> a == b }.size
            open.drop(shared).asReversed().forEach { append("</$it>") }
            line.lists.drop(shared).forEach { append("<$it>") }
            append(line.html)
            open = line.lists
        }
        open.asReversed().forEach { append("</$it>") }
    }
}
