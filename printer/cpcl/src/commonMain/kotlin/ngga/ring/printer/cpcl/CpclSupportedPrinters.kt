package ngga.ring.printer.cpcl

import ngga.ring.printer.catalog.PrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterProfile

/**
 * Official catalog of CPCL mobile label / shipping waybill printer brands and models supported by `:printer:cpcl`.
 */
object CpclSupportedPrinters : PrinterCatalog {

    override val protocol: PrinterProtocol = PrinterProtocol.CPCL

    private val mobileBtUsb = setOf(PrinterConnection.BLUETOOTH, PrinterConnection.BLUETOOTH_LE, PrinterConnection.USB)
    private val mobileBtUsbNet = mobileBtUsb + PrinterConnection.NETWORK

    override val supportedPrinters: List<SupportedPrinterSpec> = listOf(
        // Zebra
        SupportedPrinterSpec("Zebra", "ZQ310", PrinterProtocol.CPCL, mobileBtUsb, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("Zebra", "ZQ320", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Zebra", "ZQ510", PrinterProtocol.CPCL, mobileBtUsbNet, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Zebra", "ZQ511", PrinterProtocol.CPCL, mobileBtUsbNet, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Zebra", "ZQ520", PrinterProtocol.CPCL, mobileBtUsbNet, 104, 203, PrinterProfile.MM80, "4-inch rugged courier waybill printer"),
        SupportedPrinterSpec("Zebra", "ZQ521", PrinterProtocol.CPCL, mobileBtUsbNet, 104, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Zebra", "ZQ610", PrinterProtocol.CPCL, mobileBtUsbNet, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("Zebra", "ZQ620", PrinterProtocol.CPCL, mobileBtUsbNet, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Zebra", "iMZ220", PrinterProtocol.CPCL, mobileBtUsb, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("Zebra", "iMZ320", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),

        // Bixolon
        SupportedPrinterSpec("Bixolon", "SPP-R200III", PrinterProtocol.CPCL, mobileBtUsb, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("Bixolon", "SPP-R310", PrinterProtocol.CPCL, mobileBtUsbNet, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Bixolon", "SPP-R410", PrinterProtocol.CPCL, mobileBtUsbNet, 104, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Bixolon", "XM7-20", PrinterProtocol.CPCL, mobileBtUsbNet, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("Bixolon", "XM7-40", PrinterProtocol.CPCL, mobileBtUsbNet, 104, 203, PrinterProfile.MM80),

        // HPRT
        SupportedPrinterSpec("HPRT", "HM-A300", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80, "Popular Indonesian logistics courier printer"),
        SupportedPrinterSpec("HPRT", "HM-T300", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("HPRT", "HM-E200", PrinterProtocol.CPCL, mobileBtUsb, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("HPRT", "HM-E300", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),

        // TSC
        SupportedPrinterSpec("TSC", "Alpha-2R", PrinterProtocol.CPCL, mobileBtUsb, 48, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("TSC", "Alpha-3R", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("TSC", "Alpha-4L", PrinterProtocol.CPCL, mobileBtUsb, 104, 203, PrinterProfile.MM80),

        // Rongta & Panda
        SupportedPrinterSpec("Rongta", "RPP300", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Rongta", "RPP320", PrinterProtocol.CPCL, mobileBtUsb, 72, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Panda", "PRJ-CX58B", PrinterProtocol.CPCL, mobileBtUsb, 58, 203, PrinterProfile.MM58),
        SupportedPrinterSpec("Panda", "PRJ-CX80B", PrinterProtocol.CPCL, mobileBtUsb, 80, 203, PrinterProfile.MM80)
    )
}
