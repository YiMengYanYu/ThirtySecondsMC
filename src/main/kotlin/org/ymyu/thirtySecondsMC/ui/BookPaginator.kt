package org.ymyu.thirtySecondsMC.ui

/**
 * 成书自动分页引擎。不会拆开颜色格式代码对；
 * 中文/表情按两个显示宽度计算，ASCII 按一个计算。
 */
object BookPaginator {
    fun paginate(text: String?, lineWidth: Int, linesPerPage: Int, maxCharsPerPage: Int): List<String> {
        val widthLimit = lineWidth.coerceAtLeast(4)
        val lineLimit = linesPerPage.coerceAtLeast(1)
        val charLimit = maxCharsPerPage.coerceAtLeast(1)
        val normalized = (text ?: "")
            .replace("\r\n", "\n").replace('\r', '\n')
            .replace("<br>", "\n").replace("<br/>", "\n").replace("<br />", "\n")
        val wrapped = wrapAll(normalized, widthLimit)
        val pages = mutableListOf<String>()
        val page = StringBuilder()
        var linesOnPage = 0
        for (line in wrapped) {
            val extra = line.length + if (page.isEmpty()) 0 else 1
            if (linesOnPage >= lineLimit || page.length + extra > charLimit) {
                if (page.isNotEmpty()) pages.add(page.toString())
                page.setLength(0); linesOnPage = 0
            }
            if (line.length > charLimit) {
                var start = 0
                while (start < line.length) {
                    var end = minOf(line.length, start + charLimit)
                    if (end < line.length && Character.isHighSurrogate(line[end - 1])) end--
                    if (end <= start) end = minOf(line.length, start + 1)
                    pages.add(line.substring(start, end)); start = end
                }
                continue
            }
            if (page.isNotEmpty()) page.append('\n')
            page.append(line); linesOnPage++
        }
        if (page.isNotEmpty()) pages.add(page.toString())
        if (pages.isEmpty()) pages.add("")
        return pages
    }

    fun wrapAll(text: String, lineWidth: Int): List<String> {
        val result = mutableListOf<String>()
        for (paragraph in text.split("\n")) {
            if (paragraph.isEmpty()) result.add("") else result.addAll(wrap(paragraph, lineWidth))
        }
        while (result.isNotEmpty() && result.first().isEmpty()) result.removeAt(0)
        while (result.isNotEmpty() && result.last().isEmpty()) result.removeAt(result.size - 1)
        if (result.isEmpty()) result.add("")
        return result
    }

    fun wrap(paragraph: String, lineWidth: Int): List<String> {
        val lines = mutableListOf<String>()
        var remaining = paragraph.trim()
        if (remaining.isEmpty()) { lines.add(""); return lines }
        while (remaining.isNotEmpty()) {
            var width = 0
            var i = 0
            var lastSpace = -1
            var lastBreak = 0
            while (i < remaining.length) {
                val cp = remaining.codePointAt(i)
                val chars = Character.charCount(cp)
                if (cp == '§'.code && i + chars < remaining.length) {
                    i += chars
                    val next = remaining.codePointAt(i)
                    i += Character.charCount(next)
                    lastBreak = i
                    continue
                }
                val w = charWidth(cp)
                if (width + w > lineWidth) break
                width += w; i += chars
                if (Character.isWhitespace(cp)) lastSpace = i
                lastBreak = i
            }
            if (i >= remaining.length) {
                lines.add(remaining.trimEnd()); break
            }
            var breakAt = when {
                lastSpace > 0 -> lastSpace
                lastBreak > 0 -> lastBreak
                else -> Character.charCount(remaining.codePointAt(0))
            }
            if (breakAt <= 0) break
            val head = remaining.substring(0, breakAt).trimEnd()
            if (head.isNotEmpty()) lines.add(head)
            remaining = remaining.substring(breakAt).trimStart()
        }
        if (lines.isEmpty()) lines.add("")
        return lines
    }

    fun displayWidth(text: String): Int {
        var width = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val chars = Character.charCount(cp)
            if (cp == '§'.code && i + chars < text.length) {
                i += chars
                i += Character.charCount(text.codePointAt(i))
                continue
            }
            width += charWidth(cp); i += chars
        }
        return width
    }

    private fun charWidth(cp: Int): Int {
        if (cp == 0) return 0
        if (cp >= 0x1100 && (
                (cp in 0x2E80..0xA4CF && cp != 0x303F) || cp in 0xAC00..0xD7A3 ||
                cp in 0xF900..0xFAFF || cp in 0xFE30..0xFE6F || cp in 0xFF00..0xFF60 ||
                cp in 0xFFE0..0xFFE6 || cp in 0x1F300..0x1FAFF || cp in 0x20000..0x3FFFD
            )) return 2
        return 1
    }
}
