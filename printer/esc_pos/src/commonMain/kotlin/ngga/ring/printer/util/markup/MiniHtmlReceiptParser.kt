package ngga.ring.printer.util.markup

import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Lightweight pure-Kotlin Mini-HTML parser for thermal receipt markup.
 *
 * Supports: `<h1>`-`<h3>`, `<p>`, `<br>`, `<hr>`, `<center>`, `<b>`/`<strong>`,
 * `<u>`, `<i>`/`<em>`, `<ul>`/`<ol>`/`<li>`, and `<table>`/`<tr>`/`<th>`/`<td>`
 * (with `align="left|center|right"`).
 */
object MiniHtmlReceiptParser {

    private sealed interface HtmlToken {
        data class OpenTag(val name: String, val attrs: Map<String, String>, val selfClosing: Boolean) : HtmlToken
        data class CloseTag(val name: String) : HtmlToken
        data class Text(val content: String) : HtmlToken
    }

    private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")

    fun parse(html: String): List<MarkupBlock> {
        val tokens = tokenize(html)
        val blocks = mutableListOf<MarkupBlock>()

        var alignStack = TextAlignment.LEFT
        var boldDepth = 0
        var underlineDepth = 0
        var italicDepth = 0
        var headingLevel = 0

        val currentSpans = mutableListOf<InlineSpan>()
        var inListItem = false
        var listOrdered = false
        var listIndex = 0
        var currentListMarker = "-"

        // Table state
        var inTable = false
        var inTableRow = false
        var inTableCell = false
        var isHeaderCell = false
        val tableRows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cellBuffer = StringBuilder()
        val columnAlignments = mutableListOf<TextAlignment>()
        var tableHeaderRows = 0
        var rowHasHeader = false

        fun currentStyle() = InlineStyle(
            bold = boldDepth > 0 || isHeaderCell,
            underline = underlineDepth > 0,
            italic = italicDepth > 0
        )

        fun flushInlineLine() {
            if (currentSpans.isEmpty()) return
            val merged = currentSpans.toList()
            currentSpans.clear()
            when {
                headingLevel > 0 -> blocks.add(
                    MarkupBlock.Heading(
                        level = headingLevel.coerceIn(1, 3),
                        spans = merged,
                        alignment = if (alignStack != TextAlignment.LEFT) alignStack else if (headingLevel == 1) TextAlignment.CENTER else TextAlignment.LEFT
                    )
                )
                inListItem -> blocks.add(MarkupBlock.ListItem(currentListMarker, merged))
                else -> blocks.add(MarkupBlock.Paragraph(merged, alignStack))
            }
        }

        for (token in tokens) {
            when (token) {
                is HtmlToken.Text -> {
                    val decoded = decodeEntities(token.content)
                    val normalized = collapseWhitespace(decoded)
                    if (normalized.isEmpty()) continue

                    if (inTableCell) {
                        if (cellBuffer.isNotEmpty() && !normalized.startsWith(" ")) {
                            cellBuffer.append(' ')
                        }
                        cellBuffer.append(normalized.trim())
                    } else if (!inTable) {
                        currentSpans.add(InlineSpan(normalized, currentStyle()))
                    }
                }

                is HtmlToken.OpenTag -> {
                    when (token.name) {
                        "h1", "h2", "h3", "h4", "h5", "h6" -> {
                            flushInlineLine()
                            headingLevel = token.name.drop(1).toIntOrNull()?.coerceIn(1, 3) ?: 3
                        }
                        "p", "div" -> {
                            flushInlineLine()
                            parseAlignAttr(token.attrs["align"])?.let { alignStack = it }
                        }
                        "center" -> {
                            flushInlineLine()
                            alignStack = TextAlignment.CENTER
                        }
                        "br" -> flushInlineLine()
                        "hr" -> {
                            flushInlineLine()
                            blocks.add(MarkupBlock.Divider('-'))
                        }
                        "b", "strong" -> boldDepth++
                        "u" -> underlineDepth++
                        "i", "em" -> italicDepth++
                        "ul" -> {
                            flushInlineLine()
                            listOrdered = false
                            listIndex = 0
                        }
                        "ol" -> {
                            flushInlineLine()
                            listOrdered = true
                            listIndex = 0
                        }
                        "li" -> {
                            flushInlineLine()
                            inListItem = true
                            listIndex++
                            currentListMarker = if (listOrdered) "$listIndex." else "-"
                        }
                        "table" -> {
                            flushInlineLine()
                            inTable = true
                            tableRows.clear()
                            columnAlignments.clear()
                            tableHeaderRows = 0
                        }
                        "tr" -> if (inTable) {
                            inTableRow = true
                            currentRow.clear()
                            rowHasHeader = false
                        }
                        "th", "td" -> if (inTableRow) {
                            inTableCell = true
                            isHeaderCell = token.name == "th"
                            if (isHeaderCell) rowHasHeader = true
                            cellBuffer.clear()
                            val colIdx = currentRow.size
                            parseAlignAttr(token.attrs["align"])?.let { align ->
                                while (columnAlignments.size <= colIdx) {
                                    columnAlignments.add(TextAlignment.LEFT)
                                }
                                columnAlignments[colIdx] = align
                            }
                        }
                    }
                }

                is HtmlToken.CloseTag -> {
                    when (token.name) {
                        "h1", "h2", "h3", "h4", "h5", "h6" -> {
                            flushInlineLine()
                            headingLevel = 0
                        }
                        "p", "div" -> {
                            flushInlineLine()
                            alignStack = TextAlignment.LEFT
                        }
                        "center" -> {
                            flushInlineLine()
                            alignStack = TextAlignment.LEFT
                        }
                        "b", "strong" -> boldDepth = (boldDepth - 1).coerceAtLeast(0)
                        "u" -> underlineDepth = (underlineDepth - 1).coerceAtLeast(0)
                        "i", "em" -> italicDepth = (italicDepth - 1).coerceAtLeast(0)
                        "li" -> {
                            flushInlineLine()
                            inListItem = false
                        }
                        "th", "td" -> if (inTableCell) {
                            currentRow.add(cellBuffer.toString().trim())
                            cellBuffer.clear()
                            inTableCell = false
                            isHeaderCell = false
                        }
                        "tr" -> if (inTableRow) {
                            if (currentRow.isNotEmpty()) {
                                tableRows.add(currentRow.toList())
                                if (rowHasHeader && tableRows.size == 1) {
                                    tableHeaderRows = 1
                                }
                            }
                            currentRow.clear()
                            inTableRow = false
                        }
                        "table" -> if (inTable) {
                            if (tableRows.isNotEmpty()) {
                                blocks.add(
                                    MarkupBlock.Table(
                                        rows = tableRows.toList(),
                                        alignments = columnAlignments.toList(),
                                        headerRowCount = tableHeaderRows
                                    )
                                )
                            }
                            tableRows.clear()
                            inTable = false
                        }
                    }
                }
            }
        }

        flushInlineLine()
        return blocks
    }

    private fun tokenize(html: String): List<HtmlToken> {
        val tokens = mutableListOf<HtmlToken>()
        var i = 0
        while (i < html.length) {
            val lt = html.indexOf('<', i)
            if (lt == -1) {
                tokens.add(HtmlToken.Text(html.substring(i)))
                break
            }
            if (lt > i) {
                tokens.add(HtmlToken.Text(html.substring(i, lt)))
            }
            val gt = html.indexOf('>', lt + 1)
            if (gt == -1) {
                tokens.add(HtmlToken.Text(html.substring(lt)))
                break
            }
            val inside = html.substring(lt + 1, gt).trim()
            if (inside.startsWith("!--")) {
                val endComment = html.indexOf("-->", lt + 4)
                i = if (endComment != -1) endComment + 3 else gt + 1
                continue
            }

            if (inside.startsWith('/')) {
                val name = inside.drop(1).trim().lowercase()
                tokens.add(HtmlToken.CloseTag(name))
            } else {
                val selfClosing = inside.endsWith('/')
                val cleaned = if (selfClosing) inside.dropLast(1).trim() else inside
                val parts = cleaned.split(Regex("\\s+"), limit = 2)
                val name = parts[0].lowercase()
                val attrs = if (parts.size > 1) parseAttrs(parts[1]) else emptyMap()
                tokens.add(HtmlToken.OpenTag(name, attrs, selfClosing))
            }
            i = gt + 1
        }
        return tokens
    }

    private fun parseAttrs(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        ATTR_REGEX.findAll(raw).forEach { m ->
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] }
            map[key] = value
        }
        return map
    }

    private fun parseAlignAttr(value: String?): TextAlignment? = when (value?.trim()?.lowercase()) {
        "center" -> TextAlignment.CENTER
        "right", "end" -> TextAlignment.RIGHT
        "left", "start" -> TextAlignment.LEFT
        else -> null
    }

    private fun collapseWhitespace(raw: String): String {
        val collapsed = raw.replace(Regex("[\\r\\n\\t ]+"), " ")
        return if (collapsed.isBlank()) "" else collapsed
    }

    private fun decodeEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
    }
}
