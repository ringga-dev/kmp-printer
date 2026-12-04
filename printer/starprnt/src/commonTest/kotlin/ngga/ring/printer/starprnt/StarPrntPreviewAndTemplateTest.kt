package ngga.ring.printer.starprnt

import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.preview.LineType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StarPrntPreviewAndTemplateTest {

    @Test
    fun previewParsesStyledTextBarcodeQrAndCut() {
        val preview = StarPrntCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .initialize()
            .alignCenter()
            .bold(true)
            .textSize(2, 2)
            .line("STAR CAFE")
            .textSize(1, 1)
            .bold(false)
            .segmentedLine("Total", "Rp 25.000")
            .barcode("12345678")
            .qrCode("https://example.com")
            .cut()
            .preview()

        assertTrue(preview.virtualLines.any { it.content == "STAR CAFE" && it.isBold && it.widthMultiplier == 2 })
        assertTrue(preview.virtualLines.any { it.type == LineType.BARCODE && it.content == "12345678" })
        assertTrue(preview.virtualLines.any { it.type == LineType.QR_CODE && it.content == "https://example.com" })
        assertTrue(preview.virtualLines.any { it.type == LineType.CUT && it.content.contains("CUT") })
    }

    @Test
    fun applyTemplateJsonRendersIntoStarPrntBuilder() {
        val json = """
            {
              "elements": [
                { "type": "header", "text": "{{store}}" },
                { "type": "key_value", "key": "Order", "value": "{{orderNo}}", "bold": true },
                { "type": "divider", "char": "=" },
                { "type": "qrcode", "data": "https://pay.test/{{orderNo}}" },
                { "type": "cut" }
              ]
            }
        """.trimIndent()

        val preview = StarPrntCommandBuilder()
            .initialize()
            .applyTemplateJson(json, mapOf("store" to "KOPI JAYA", "orderNo" to "ORD-77"))
            .preview()

        val text = preview.virtualLines.joinToString("\n") { it.content }
        assertTrue(text.contains("KOPI JAYA"))
        assertTrue(text.contains("Order"))
        assertTrue(text.contains("ORD-77"))
        assertEquals("https://pay.test/ORD-77", preview.virtualLines.first { it.type == LineType.QR_CODE }.content)
    }
}
