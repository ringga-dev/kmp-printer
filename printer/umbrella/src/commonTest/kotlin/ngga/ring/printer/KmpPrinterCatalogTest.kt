package ngga.ring.printer

import ngga.ring.printer.catalog.PrinterProtocol
import kotlin.test.Test
import kotlin.test.assertTrue

class KmpPrinterCatalogTest {

    @Test
    fun umbrellaCatalogAggregatesAllProtocols() {
        assertTrue(KmpPrinterCatalog.byProtocol(PrinterProtocol.ESC_POS).isNotEmpty())
        assertTrue(KmpPrinterCatalog.byProtocol(PrinterProtocol.CPCL).isNotEmpty())
        assertTrue(KmpPrinterCatalog.byProtocol(PrinterProtocol.STAR_PRNT).isNotEmpty())
        assertTrue(KmpPrinterCatalog.byProtocol(PrinterProtocol.TSPL).isNotEmpty())

        val brands = KmpPrinterCatalog.brands()
        assertTrue(brands.contains("Epson"))
        assertTrue(brands.contains("Zebra"))
        assertTrue(brands.contains("Star Micronics"))
        assertTrue(brands.contains("TSC"))
    }
}
