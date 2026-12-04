package ngga.ring.printer.util.markup

import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.ESCPosTextLayout
import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Renders [MarkupBlock] AST nodes produced by [MarkdownReceiptParser] or
 * [MiniHtmlReceiptParser] into an [ESCPosCommandBuilder].
 */
object ReceiptMarkupRenderer {

    fun render(builder: ESCPosCommandBuilder, blocks: List<MarkupBlock>) {
        blocks.forEach { block ->
            when (block) {
                is MarkupBlock.Spacer -> builder.breakLine()
                is MarkupBlock.Divider -> builder.divider(block.char)
                is MarkupBlock.Heading -> renderHeading(builder, block)
                is MarkupBlock.Paragraph -> renderParagraph(builder, block.spans, block.alignment)
                is MarkupBlock.ListItem -> renderListItem(builder, block)
                is MarkupBlock.Table -> renderTable(builder, block)
            }
        }
    }

    private fun renderHeading(builder: ESCPosCommandBuilder, heading: MarkupBlock.Heading) {
        val (widthMult, heightMult) = when (heading.level) {
            1 -> 2 to 2
            2 -> 1 to 2
            else -> 1 to 1
        }
        val plain = heading.spans.joinToString("") { it.text }.trim()
        if (plain.isEmpty()) return

        builder.withAlignment(heading.alignment) {
            withBold(true) {
                withTextSize(widthMult, heightMult) {
                    lineWrapped(plain)
                }
            }
        }
    }

    private fun renderParagraph(
        builder: ESCPosCommandBuilder,
        spans: List<InlineSpan>,
        alignment: TextAlignment
    ) {
        if (spans.isEmpty()) return

        val trimmedSpans = trimEdgeSpaces(spans)
        if (trimmedSpans.isEmpty()) return

        // Fast path: uniform style across the whole paragraph uses lineWrapped directly
        // so previewBlocks and hardware line wrapping stay identical.
        val firstStyle = trimmedSpans.first().style
        val uniformStyle = trimmedSpans.all { it.style == firstStyle }
        if (uniformStyle) {
            val content = trimmedSpans.joinToString("") { it.text }
            builder.withAlignment(alignment) {
                applyStyle(builder, firstStyle)
                lineWrapped(content)
                resetStyle(builder, firstStyle)
            }
            return
        }

        // Mixed inline styles (e.g. "**Total:** Rp 50.000"): wrap word-by-word while
        // preserving per-word inline bold/underline attributes.
        val maxChars = (builder.config.charsPerLine - 1).coerceAtLeast(1)
        val wrappedLines = wrapStyledSpans(trimmedSpans, maxChars)
        builder.withAlignment(alignment) {
            wrappedLines.forEach { lineSpans ->
                lineSpans.forEach { span ->
                    applyStyle(builder, span.style)
                    text(span.text)
                    resetStyle(builder, span.style)
                }
                breakLine()
            }
        }
    }

    private fun renderListItem(builder: ESCPosCommandBuilder, item: MarkupBlock.ListItem) {
        val prefix = "${item.marker} "
        val styled = listOf(InlineSpan(prefix)) + item.spans
        renderParagraph(builder, styled, TextAlignment.LEFT)
    }

    private fun renderTable(builder: ESCPosCommandBuilder, table: MarkupBlock.Table) {
        if (table.rows.isEmpty()) return
        val colCount = table.rows.maxOf { it.size }.coerceAtLeast(1)
        val weights = List(colCount) { 1 }
        val alignments = List(colCount) { idx ->
            table.alignments.getOrElse(idx) { TextAlignment.LEFT }
        }

        table.rows.forEachIndexed { rowIndex, row ->
            val paddedRow = List(colCount) { idx -> row.getOrElse(idx) { "" } }
            val isHeader = rowIndex < table.headerRowCount
            if (isHeader) builder.bold(true)
            builder.tableRowWrapped(paddedRow, weights, alignments)
            if (isHeader) {
                builder.bold(false)
                builder.divider('-')
            }
        }
    }

    private fun applyStyle(builder: ESCPosCommandBuilder, style: InlineStyle) {
        if (style.bold) builder.bold(true)
        if (style.underline) builder.underline(true)
    }

    private fun resetStyle(builder: ESCPosCommandBuilder, style: InlineStyle) {
        if (style.underline) builder.underline(false)
        if (style.bold) builder.bold(false)
    }

    private fun trimEdgeSpaces(spans: List<InlineSpan>): List<InlineSpan> {
        val mutable = spans.toMutableList()
        while (mutable.isNotEmpty() && mutable.first().text.isBlank()) mutable.removeAt(0)
        while (mutable.isNotEmpty() && mutable.last().text.isBlank()) mutable.removeAt(mutable.lastIndex)
        if (mutable.isNotEmpty()) {
            mutable[0] = mutable[0].copy(text = mutable[0].text.trimStart())
            val lastIdx = mutable.lastIndex
            mutable[lastIdx] = mutable[lastIdx].copy(text = mutable[lastIdx].text.trimEnd())
        }
        return mutable.filter { it.text.isNotEmpty() }
    }

    private fun wrapStyledSpans(spans: List<InlineSpan>, maxWidth: Int): List<List<InlineSpan>> {
        val plain = spans.joinToString("") { it.text }
        if (plain.length <= maxWidth) return listOf(mergeAdjacentSpans(spans))

        // Map each character index in plain text to its style, then wrap along word lines.
        val charStyles = buildList(plain.length) {
            spans.forEach { span ->
                repeat(span.text.length) { add(span.style) }
            }
        }

        val wrappedLines = ESCPosTextLayout.wrapText(plain, maxWidth)
        val result = mutableListOf<List<InlineSpan>>()
        var searchFrom = 0

        for (line in wrappedLines) {
            val foundAt = plain.indexOf(line, searchFrom)
            if (foundAt == -1) {
                result.add(listOf(InlineSpan(line, charStyles.getOrElse(searchFrom) { InlineStyle() })))
                continue
            }
            val lineSpans = buildList {
                for (offset in line.indices) {
                    val style = charStyles[foundAt + offset]
                    add(InlineSpan(line[offset].toString(), style))
                }
            }
            result.add(mergeAdjacentSpans(lineSpans))
            searchFrom = foundAt + line.length
            while (searchFrom < plain.length && plain[searchFrom] == ' ') searchFrom++
        }
        return result
    }

    private fun mergeAdjacentSpans(spans: List<InlineSpan>): List<InlineSpan> {
        if (spans.isEmpty()) return emptyList()
        val merged = mutableListOf<InlineSpan>()
        for (span in spans) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.style == span.style) {
                merged[merged.lastIndex] = prev.copy(text = prev.text + span.text)
            } else {
                merged.add(span)
            }
        }
        return merged
    }
}

/**
 * Parses and prints Markdown receipt content into this [ESCPosCommandBuilder].
 */
fun ESCPosCommandBuilder.markdown(content: String): ESCPosCommandBuilder {
    ReceiptMarkupRenderer.render(this, MarkdownReceiptParser.parse(content))
    return this
}

/**
 * Parses and prints Mini-HTML receipt content into this [ESCPosCommandBuilder].
 */
fun ESCPosCommandBuilder.html(content: String): ESCPosCommandBuilder {
    ReceiptMarkupRenderer.render(this, MiniHtmlReceiptParser.parse(content))
    return this
}
