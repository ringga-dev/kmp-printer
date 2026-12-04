package ngga.ring.printer.util.markup

import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Styling flags for an inline run of receipt text.
 */
data class InlineStyle(
    val bold: Boolean = false,
    val underline: Boolean = false,
    val italic: Boolean = false
)

/**
 * A single styled span inside a paragraph or list item.
 */
data class InlineSpan(
    val text: String,
    val style: InlineStyle = InlineStyle()
)

/**
 * Platform-agnostic AST block produced by Markdown and Mini-HTML parsers
 * and consumed by [ReceiptMarkupRenderer].
 */
sealed interface MarkupBlock {
    data class Heading(
        val level: Int,
        val spans: List<InlineSpan>,
        val alignment: TextAlignment = if (level == 1) TextAlignment.CENTER else TextAlignment.LEFT
    ) : MarkupBlock

    data class Paragraph(
        val spans: List<InlineSpan>,
        val alignment: TextAlignment = TextAlignment.LEFT
    ) : MarkupBlock

    data class ListItem(
        val marker: String,
        val spans: List<InlineSpan>
    ) : MarkupBlock

    data class Divider(
        val char: Char = '-'
    ) : MarkupBlock

    data class Table(
        val rows: List<List<String>>,
        val alignments: List<TextAlignment> = emptyList(),
        val headerRowCount: Int = 0
    ) : MarkupBlock

    data object Spacer : MarkupBlock
}
