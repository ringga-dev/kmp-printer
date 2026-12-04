package ngga.ring.printer

import ngga.ring.printer.util.preview.LineType
import ngga.ring.printer.util.tspl.TsplCommandBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TsplVirtualRendererTest {

    @Test
    fun previewParsesTsplTextBarcodeAndQrSortedByY() {
        val preview = TsplCommandBuilder.label(widthMm = 50.0, heightMm = 30.0) {
            text(x = 10, y = 90, content = "Rp 15.000", xMultiplication = 2, yMultiplication = 2)
            text(x = 10, y = 20, content = "KOPI \"SPESIAL\"")
            barcode(x = 10, y = 140, data = "89912345")
            qrcode(x = 220, y = 40, data = "https://menu.id/1")
            print()
        }.preview()

        val texts = preview.virtualLines.filter { it.type == LineType.TEXT }
        assertEquals(listOf("KOPI \"SPESIAL\"", "Rp 15.000"), texts.map { it.content })
        assertEquals(2, texts[1].widthMultiplier)
        assertTrue(preview.virtualLines.any { it.type == LineType.QR_CODE && it.content == "https://menu.id/1" })
        assertTrue(preview.virtualLines.any { it.type == LineType.BARCODE && it.content == "89912345" })
    }
}
