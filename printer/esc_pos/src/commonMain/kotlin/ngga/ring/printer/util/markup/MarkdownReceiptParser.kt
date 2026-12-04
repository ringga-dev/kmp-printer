package ngga.ring.printer.util.markup

import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Lightweight pure-Kotlin Markdown parser tailored for thermal receipts.
 *
 * Supports:
 * - Headings (`#`, `##`, `###`)
 * - Horizontal rules (`---`, `===`, `***`)
 * - Pipe tables (`| A | B |`) with alignment row (`| :--- | :---: | ---: |`)
 * - Bullet lists (`- `, `* `), ordered lists (`1. `), and task checkboxes (`[x]`, `[ ]`)
 * - Inline `<center>...</center>` blocks and inline `**bold**`, `__underline__`, `*italic*`, `` `code` ``
 */
object MarkdownReceiptParser {

    private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
    private val ORDERED_LIST_REGEX = Regex("^(\\d+)\\.\\s+(.+)$")
    private val CHECKBOX_REGEX = Regex("^[-*]?\\s*\\[([ xX])]\\s+(.+)$")
    private val CENTER_LINE_REGEX = Regex("^<center>(.*)</center>$", RegexOption.IGNORE_CASE)
    private val TABLE_SEPARATOR_CELL_REGEX = Regex("^(?:-{2,}|:-{1,}:?|:?-{1,}:)$")

    fun parse(markdown: String): List<MarkupBlock> {
        val lines = markdown.replace("\r\n", "\n").split('\n')
        val blocks = mutableListOf<MarkupBlock>()
        var index = 0
        var inCenterBlock = false

        while (index < lines.size) {
            val rawLine = lines[index]
            val trimmed = rawLine.trim()

            if (trimmed.equals("<center>", ignoreCase = true)) {
                inCenterBlock = true
                index++
                continue
            }
            if (trimmed.equals("</center>", ignoreCase = true)) {
                inCenterBlock = false
                index++
                continue
            }

            if (trimmed.isEmpty()) {
                if (blocks.lastOrNull() != MarkupBlock.Spacer) {
                    blocks.add(MarkupBlock.Spacer)
                }
                index++
                continue
            }

            if (isHorizontalRule(trimmed)) {
                val ruleChar = if (trimmed.startsWith('=')) '=' else '-'
                blocks.add(MarkupBlock.Divider(ruleChar))
                index++
                continue
            }

            if (trimmed.startsWith('|')) {
                val (tableBlock, nextIndex) = parseTable(lines, index)
                blocks.add(tableBlock)
                index = nextIndex
                continue
            }

            HEADING_REGEX.matchEntire(trimmed)?.let { match ->
                val level = match.groupValues[1].length.coerceIn(1, 3)
                val text = match.groupValues[2].trim()
                val alignment = if (inCenterBlock || level == 1) TextAlignment.CENTER else TextAlignment.LEFT
                blocks.add(MarkupBlock.Heading(level, parseInlineSpans(text), alignment))
                index++
                continue
            }

            CHECKBOX_REGEX.matchEntire(trimmed)?.let { match ->
                val checked = match.groupValues[1].equals("x", ignoreCase = true)
                val marker = if (checked) "[x]" else "[ ]"
                blocks.add(MarkupBlock.ListItem(marker, parseInlineSpans(match.groupValues[2])))
                index++
                continue
            }

            if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                blocks.add(MarkupBlock.ListItem("-", parseInlineSpans(trimmed.substring(2).trimStart())))
                index++
                continue
            }

            ORDERED_LIST_REGEX.matchEntire(trimmed)?.let { match ->
                blocks.add(MarkupBlock.ListItem("${match.groupValues[1]}.", parseInlineSpans(match.groupValues[2])))
                index++
                continue
            }

            val centerInline = CENTER_LINE_REGEX.matchEntire(trimmed)
            if (centerInline != null) {
                blocks.add(
                    MarkupBlock.Paragraph(
                        spans = parseInlineSpans(centerInline.groupValues[1].trim()),
                        alignment = TextAlignment.CENTER
                    )
                )
                index++
                continue
            }

            blocks.add(
                MarkupBlock.Paragraph(
                    spans = parseInlineSpans(trimmed),
                    alignment = if (inCenterBlock) TextAlignment.CENTER else TextAlignment.LEFT
                )
            )
            index++
        }

        // Trim leading/trailing spacers so callers control feed() explicitly.
        while (blocks.firstOrNull() == MarkupBlock.Spacer) blocks.removeAt(0)
        while (blocks.lastOrNull() == MarkupBlock.Spacer) blocks.removeAt(blocks.lastIndex)
        return blocks
    }

    private fun isHorizontalRule(trimmed: String): Boolean {
        if (trimmed.length < 3) return false
        val first = trimmed[0]
        if (first != '-' && first != '=' && first != '*') return false
        return trimmed.all { it == first || it == ' ' } && trimmed.count { it == first } >= 3
    }

    private fun parseTable(lines: List<String>, startIndex: Int): Pair<MarkupBlock.Table, Int> {
        val rawRows = mutableListOf<List<String>>()
        var cursor = startIndex
        while (cursor < lines.size) {
            val line = lines[cursor].trim()
            if (!line.startsWith('|')) break
            rawRows.add(splitTableRow(line))
            cursor++
        }

        val alignments = mutableListOf<TextAlignment>()
        val dataRows = mutableListOf<List<String>>()
        var headerCount = 0

        if (rawRows.size >= 2 && isSeparatorRow(rawRows[1])) {
            alignments.addAll(rawRows[1].map(::parseColumnAlignment))
            dataRows.add(rawRows[0])
            headerCount = 1
            dataRows.addAll(rawRows.drop(2))
        } else {
            dataRows.addAll(rawRows)
        }

        return MarkupBlock.Table(
            rows = dataRows,
            alignments = alignments,
            headerRowCount = headerCount
        ) to cursor
    }

    private fun splitTableRow(line: String): List<String> {
        val stripped = line.trim().removePrefix("|").removeSuffix("|")
        return stripped.split('|').map { it.trim() }
    }

    private fun isSeparatorRow(cells: List<String>): Boolean {
        return cells.isNotEmpty() && cells.all { TABLE_SEPARATOR_CELL_REGEX.matches(it.replace(" ", "")) }
    }

    private fun parseColumnAlignment(cell: String): TextAlignment {
        val clean = cell.replace(" ", "")
        val startsColon = clean.startsWith(':')
        val endsColon = clean.endsWith(':')
        return when {
            startsColon && endsColon -> TextAlignment.CENTER
            endsColon -> TextAlignment.RIGHT
            else -> TextAlignment.LEFT
        }
    }

    /**
     * Parses inline `**bold**`, `__underline__`, `*italic*`, and `` `code` `` spans.
     */
    internal fun parseInlineSpans(text: String, baseStyle: InlineStyle = InlineStyle()): List<InlineSpan> {
        if (text.isEmpty()) return emptyList()
        val spans = mutableListOf<InlineSpan>()
        val plain = StringBuilder()
        var i = 0

        fun flushPlain() {
            if (plain.isNotEmpty()) {
                spans.add(InlineSpan(plain.toString(), baseStyle))
                plain.clear()
            }
        }

        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        flushPlain()
                        spans.addAll(parseInlineSpans(text.substring(i + 2, end), baseStyle.copy(bold = true)))
                        i = end + 2
                    } else {
                        plain.append(text[i++])
                    }
                }
                text.startsWith("__", i) -> {
                    val end = text.indexOf("__", i + 2)
                    if (end != -1) {
                        flushPlain()
                        spans.addAll(parseInlineSpans(text.substring(i + 2, end), baseStyle.copy(underline = true)))
                        i = end + 2
                    } else {
                        plain.append(text[i++])
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        flushPlain()
                        spans.addAll(parseInlineSpans(text.substring(i + 1, end), baseStyle.copy(italic = true)))
                        i = end + 1
                    } else {
                        plain.append(text[i++])
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end != -1 && end > i + 1) {
                        flushPlain()
                        spans.add(InlineSpan(text.substring(i + 1, end), baseStyle))
                        i = end + 1
                    } else {
                        plain.append(text[i++])
                    }
                }
                else -> plain.append(text[i++])
            }
        }

        flushPlain()
        return spans
    }
}
