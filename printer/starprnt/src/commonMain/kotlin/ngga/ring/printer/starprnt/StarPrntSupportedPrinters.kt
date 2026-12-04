package ngga.ring.printer.starprnt

import ngga.ring.printer.catalog.PrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterProfile

/**
 * Official catalog of Star Micronics StarPRNT / Star Line Mode printers supported by `:printer:starprnt`.
 */
object StarPrntSupportedPrinters : PrinterCatalog {

    override val protocol: PrinterProtocol = PrinterProtocol.STAR_PRNT

    private val desktopUsbNet = setOf(PrinterConnection.USB, PrinterConnection.NETWORK)
    private val allStarTransports = setOf(
        PrinterConnection.USB,
        PrinterConnection.NETWORK,
        PrinterConnection.BLUETOOTH,
        PrinterConnection.BLUETOOTH_LE
    )
    private val mobileStar = setOf(PrinterConnection.BLUETOOTH, PrinterConnection.BLUETOOTH_LE, PrinterConnection.USB)

    override val supportedPrinters: List<SupportedPrinterSpec> = listOf(
        SupportedPrinterSpec("Star Micronics", "TSP100III (TSP143III)", PrinterProtocol.STAR_PRNT, allStarTransports, 80, notes = "USB/LAN/WLAN/BT POS thermal printer"),
        SupportedPrinterSpec("Star Micronics", "TSP100IV", PrinterProtocol.STAR_PRNT, desktopUsbNet, 80),
        SupportedPrinterSpec("Star Micronics", "TSP650II (TSP654II)", PrinterProtocol.STAR_PRNT, allStarTransports, 80),
        SupportedPrinterSpec("Star Micronics", "TSP700II", PrinterProtocol.STAR_PRNT, desktopUsbNet, 80),
        SupportedPrinterSpec("Star Micronics", "TSP800II", PrinterProtocol.STAR_PRNT, desktopUsbNet, 112, defaultProfile = PrinterProfile.MM80),
        SupportedPrinterSpec("Star Micronics", "mPOP", PrinterProtocol.STAR_PRNT, setOf(PrinterConnection.BLUETOOTH, PrinterConnection.USB), 58, notes = "Integrated POS cash drawer + 58mm printer"),
        SupportedPrinterSpec("Star Micronics", "mC-Print2", PrinterProtocol.STAR_PRNT, allStarTransports, 58),
        SupportedPrinterSpec("Star Micronics", "mC-Print3", PrinterProtocol.STAR_PRNT, allStarTransports, 80),
        SupportedPrinterSpec("Star Micronics", "SM-S230i", PrinterProtocol.STAR_PRNT, mobileStar, 58),
        SupportedPrinterSpec("Star Micronics", "SM-L200", PrinterProtocol.STAR_PRNT, mobileStar, 58),
        SupportedPrinterSpec("Star Micronics", "SM-L300", PrinterProtocol.STAR_PRNT, mobileStar, 80),
        SupportedPrinterSpec("Star Micronics", "SM-T300i", PrinterProtocol.STAR_PRNT, mobileStar, 80),
        SupportedPrinterSpec("Star Micronics", "SP700", PrinterProtocol.STAR_PRNT, desktopUsbNet, 76, defaultProfile = PrinterProfile.MM80, notes = "Impact kitchen order printer")
    )
}
