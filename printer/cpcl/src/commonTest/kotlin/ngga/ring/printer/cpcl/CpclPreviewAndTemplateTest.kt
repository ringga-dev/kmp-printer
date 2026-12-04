package ngga.ring.printer.cpcl

import ngga.ring.printer.util.preview.LineType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CpclPreviewAndTemplateTest {

    @Test
    fun previewSortsPositionedElementsByYAndDetectsBarcodes() {
        val preview = CpclCommandBuilder(heightDots = 400)
            .pageWidth(576)
            .text(x = 24, y = 120, data = "SECOND LINE")
            .setBold(1)
            .text(x = 24, y = 20, data = "FIRST LINE")
            .setBold(0)
            .line(x0 = 24, y0 = 60, x1 = 540, y1 = 60)
            .barcode(x = 24, y = 170, data = "AWB-9910")
            .qrCode(x = 24, y = 270, data = "https://track.id/9910")
            .preview()

        val textLines = preview.virtualLines.filter { it.type == LineType.TEXT }
        assertEquals(listOf("FIRST LINE", "SECOND LINE"), textLines.map { it.content })
        assertTrue(textLines[0].isBold)
        assertTrue(preview.virtualLines.any { it.type == LineType.BARCODE && it.content == "AWB-9910" })
        assertTrue(preview.virtualLines.any { it.type == LineType.QR_CODE && it.content == "https://track.id/9910" })
    }

    @Test
    fun applyTemplateJsonRendersWaybillIntoCpclBuilder() {
        val json = """
            {
              "elements": [
                { "type": "header", "text": "EXPRESS COURIER" },
                { "type": "key_value", "key": "Resi", "value": "{{awb}}" },
                { "type": "divider" },
                { "type": "barcode", "data": "{{awb}}" }
              ]
            }
        """.trimIndent()

        val preview = CpclCommandBuilder(heightDots = 450)
            .applyTemplateJson(json, mapOf("awb" to "JNE-88123"))
            .preview()

        val combined = preview.virtualLines.joinToString("\n") { it.content }
        assertTrue(combined.contains("EXPRESS COURIER"))
        assertTrue(combined.contains("Resi: JNE-88123"))
        assertTrue(preview.virtualLines.any { it.type == LineType.BARCODE && it.content == "JNE-88123" })
    }
}
