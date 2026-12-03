package ngga.ring.printer

import ngga.ring.printer.catalog.PrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.cpcl.CpclSupportedPrinters
import ngga.ring.printer.escpos.EscPosSupportedPrinters
import ngga.ring.printer.starprnt.StarPrntSupportedPrinters

/**
 * Unified printer brand & model catalog across all protocols bundled in `kmp_printer` (`:printer:umbrella`).
 */
object KmpPrinterCatalog {
    val catalogs: List<PrinterCatalog> = listOf(
        EscPosSupportedPrinters,
        CpclSupportedPrinters,
        StarPrntSupportedPrinters,
        TsplSupportedPrinters
    )

    val allSupportedPrinters: List<SupportedPrinterSpec>
        get() = catalogs.flatMap { it.supportedPrinters }

    fun brands(): List<String> = allSupportedPrinters.map { it.brand }.distinct().sorted()

    fun byProtocol(protocol: PrinterProtocol): List<SupportedPrinterSpec> =
        allSupportedPrinters.filter { it.protocol == protocol }

    fun byBrand(brand: String): List<SupportedPrinterSpec> =
        allSupportedPrinters.filter { it.brand.equals(brand, ignoreCase = true) }

    fun findModel(query: String): List<SupportedPrinterSpec> =
        allSupportedPrinters.filter {
            it.brand.contains(query, ignoreCase = true) ||
                it.model.contains(query, ignoreCase = true)
        }
}
