package ngga.ring.printer

import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.markup.MarkdownReceiptParser
import ngga.ring.printer.util.markup.MarkupBlock
import ngga.ring.printer.util.markup.MiniHtmlReceiptParser
import ngga.ring.printer.util.markup.html
import ngga.ring.printer.util.markup.markdown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReceiptMarkupTest {

    @Test
    fun markdownParsesHeadingsTablesCheckboxesAndInlineBold() {
        val md = """
            # WARUNG MAKAN BU SITI
            Jl. Kebon Jeruk No. 12
            ---
            **Meja:** 05 | **Pelanggan:** Hendra
            | Menu | Qty | Harga |
            | --- | :-: | ---: |
            | Ayam Bakar | 2 | 50.000 |
            | Es Teh | 2 | 10.000 |
            ---
            [x] Lunas via QRIS
        """.trimIndent()

        val blocks = MarkdownReceiptParser.parse(md)
        assertTrue(blocks[0] is MarkupBlock.Heading)
        assertEquals(1, (blocks[0] as MarkupBlock.Heading).level)
        assertEquals(TextAlignment.CENTER, (blocks[0] as MarkupBlock.Heading).alignment)

        val table = blocks.filterIsInstance<MarkupBlock.Table>().single()
        assertEquals(1, table.headerRowCount)
        assertEquals(3, table.rows.size)
        assertEquals(
            listOf(TextAlignment.LEFT, TextAlignment.CENTER, TextAlignment.RIGHT),
            table.alignments
        )

        val checkbox = blocks.filterIsInstance<MarkupBlock.ListItem>().single()
        assertEquals("[x]", checkbox.marker)
    }

    @Test
    fun markdownBuilderEmitsEscPosBytesAndPreview() {
        val builder = ESCPosCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .initialize()
            .markdown(
                """
                # TOKO SERBA ADA
                ---
                **Total:** Rp 28.500
                <center>Terima Kasih!</center>
                """.trimIndent()
            )
            .cut()

        val preview = builder.preview()
        val renderedText = preview.virtualLines.joinToString("\n") { it.content }

        assertTrue(renderedText.contains("TOKO SERBA ADA"))
        assertTrue(renderedText.contains("Total: Rp 28.500"))
        assertTrue(renderedText.contains("Terima Kasih!"))
        assertTrue(preview.totalBytes > 0)
    }

    @Test
    fun miniHtmlParsesTagsTablesAndEntitiesSafely() {
        val html = """
            <center>
              <h2>CAFE KITA</h2>
              <p>Wi-Fi: Guest &amp; Staff</p>
            </center>
            <hr/>
            <table>
              <tr><th>Item</th><th align="right">Harga</th></tr>
              <tr><td>Kopi Tubruk</td><td>15.000</td></tr>
            </table>
            <b>TOTAL: Rp 15.000</b>
        """.trimIndent()

        val blocks = MiniHtmlReceiptParser.parse(html)
        val heading = blocks.filterIsInstance<MarkupBlock.Heading>().single()
        assertEquals(2, heading.level)
        assertEquals(TextAlignment.CENTER, heading.alignment)

        val paragraph = blocks.filterIsInstance<MarkupBlock.Paragraph>().first()
        assertEquals("Wi-Fi: Guest & Staff", paragraph.spans.joinToString("") { it.text })

        val table = blocks.filterIsInstance<MarkupBlock.Table>().single()
        assertEquals(2, table.rows.size)
        assertEquals(listOf(TextAlignment.LEFT, TextAlignment.RIGHT), table.alignments)
    }

    @Test
    fun htmlBuilderRendersValidReceiptOutput() {
        val builder = ESCPosCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .initialize()
            .html("<h3>STRUK</h3><hr/><p>Status: <b>LUNAS</b></p><ul><li>Item A</li></ul>")
            .cut()

        val lines = builder.preview().virtualLines.joinToString("\n") { it.content }
        assertTrue(lines.contains("STRUK"))
        assertTrue(lines.contains("Status: LUNAS"))
        assertTrue(lines.contains("- Item A"))
    }
}
