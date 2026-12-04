package ngga.ring.printer.ui

import ngga.ring.printer.ui.components.CurrencyFormatter
import ngga.ring.printer.ui.graphics.ReceiptBarcodeVisuals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PosUiHelpersTest {

    @Test
    fun barcodeModulesIncludeStartStopGuardsAndDeterministicWidth() {
        val a = ReceiptBarcodeVisuals.encodeBarcodeModules("INV-001")
        val b = ReceiptBarcodeVisuals.encodeBarcodeModules("INV-001")
        val c = ReceiptBarcodeVisuals.encodeBarcodeModules("INV-002")

        assertEquals(a, b)
        assertTrue(a.size > 15)
        assertTrue(a.all { it in 1..4 })
        assertFalse(a == c)
    }

    @Test
    fun qrPreviewMatrixDrawsAllThreeFinderPatterns() {
        val matrix = ReceiptBarcodeVisuals.buildQrPreviewMatrix("https://example.com")
        assertEquals(21, matrix.size)
        // Top-left 7x7 finder outer corners & center 3x3
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[3][3])
        assertFalse(matrix[1][1])
        // Top-right & bottom-left finder centers
        assertTrue(matrix[3][17])
        assertTrue(matrix[17][3])
    }

    @Test
    fun currencyFormatterFormatsAndParsesIndonesianRupiah() {
        assertEquals("Rp 150.000", CurrencyFormatter.format(150_000L))
        assertEquals("Rp 0", CurrencyFormatter.format(0L))
        assertEquals("-Rp 25.500", CurrencyFormatter.format(-25_500L))
        assertEquals(150_000L, CurrencyFormatter.parseDigits("Rp 150.000"))
        assertEquals(0L, CurrencyFormatter.parseDigits(""))
    }
}
