package ngga.ring.printer

import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.escpos.EscPosSupportedPrinters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EscPosSupportedPrintersTest {

    @Test
    fun catalogContainsMajorEscPosBrandsAndModels() {
        val brands = EscPosSupportedPrinters.brands()
        assertTrue(brands.contains("Epson"))
        assertTrue(brands.contains("XPrinter"))
        assertTrue(brands.contains("Bixolon"))
        assertTrue(brands.contains("Sunmi"))
        assertTrue(EscPosSupportedPrinters.supportedPrinters.all { it.protocol == PrinterProtocol.ESC_POS })

        val epsonModels = EscPosSupportedPrinters.byBrand("epson")
        assertTrue(epsonModels.any { it.model == "TM-T82" })

        val found = EscPosSupportedPrinters.findModel("XP-58")
        assertTrue(found.isNotEmpty())
        assertEquals("XPrinter", found.first().brand)
    }
}
