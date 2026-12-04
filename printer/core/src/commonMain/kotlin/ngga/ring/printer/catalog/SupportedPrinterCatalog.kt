package ngga.ring.printer.catalog

import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterProfile

/**
 * Printing command protocols supported across KmpPrinter modules.
 */
enum class PrinterProtocol {
    ESC_POS,
    TSPL,
    CPCL,
    STAR_PRNT
}

/**
 * Metadata describing an officially supported printer brand & model.
 */
data class SupportedPrinterSpec(
    val brand: String,
    val model: String,
    val protocol: PrinterProtocol,
    val supportedConnections: Set<PrinterConnection>,
    val paperWidthMm: Int,
    val dpi: Int = 203,
    val defaultProfile: PrinterProfile = if (paperWidthMm >= 80) PrinterProfile.MM80 else PrinterProfile.MM58,
    val notes: String = ""
) {
    /**
     * Builds a ready-to-use [PrinterConfig] pre-populated with this printer's profile.
     */
    fun toPrinterConfig(
        address: String? = null,
        connection: PrinterConnection = supportedConnections.firstOrNull() ?: PrinterConnection.BLUETOOTH,
        name: String = "$brand $model"
    ): PrinterConfig = PrinterConfig(
        name = name,
        connection = connection,
        profile = defaultProfile,
        address = address,
        protocol = protocol
    )
}

/**
 * Catalog contract implemented by each printer protocol module (`esc_pos`, `cpcl`, `starprnt`, umbrella).
 */
interface PrinterCatalog {
    val protocol: PrinterProtocol
    val supportedPrinters: List<SupportedPrinterSpec>

    fun brands(): List<String> = supportedPrinters.map { it.brand }.distinct().sorted()

    fun byBrand(brand: String): List<SupportedPrinterSpec> =
        supportedPrinters.filter { it.brand.equals(brand, ignoreCase = true) }

    fun findModel(query: String): List<SupportedPrinterSpec> =
        supportedPrinters.filter {
            it.brand.contains(query, ignoreCase = true) ||
                it.model.contains(query, ignoreCase = true)
        }
}
