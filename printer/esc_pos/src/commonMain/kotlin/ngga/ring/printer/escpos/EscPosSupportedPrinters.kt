package ngga.ring.printer.escpos

import ngga.ring.printer.catalog.PrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterProfile

/**
 * Official catalog of ESC/POS receipt printer brands and models supported by `:printer:esc_pos`.
 */
object EscPosSupportedPrinters : PrinterCatalog {

    override val protocol: PrinterProtocol = PrinterProtocol.ESC_POS

    private val desktopUsbNet = setOf(PrinterConnection.USB, PrinterConnection.NETWORK, PrinterConnection.SERIAL)
    private val btAndUsb = setOf(PrinterConnection.BLUETOOTH, PrinterConnection.USB)
    private val allReceiptTransports = setOf(
        PrinterConnection.USB,
        PrinterConnection.NETWORK,
        PrinterConnection.BLUETOOTH,
        PrinterConnection.SERIAL
    )

    override val supportedPrinters: List<SupportedPrinterSpec> = listOf(
        // Epson
        SupportedPrinterSpec("Epson", "TM-T82", PrinterProtocol.ESC_POS, desktopUsbNet, 80, notes = "Standard retail 80mm thermal printer"),
        SupportedPrinterSpec("Epson", "TM-T82X", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Epson", "TM-T88V", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Epson", "TM-T88VI", PrinterProtocol.ESC_POS, allReceiptTransports, 80, notes = "Supports GS ( L NV graphics"),
        SupportedPrinterSpec("Epson", "TM-M30II", PrinterProtocol.ESC_POS, allReceiptTransports, 80),
        SupportedPrinterSpec("Epson", "TM-P20", PrinterProtocol.ESC_POS, setOf(PrinterConnection.BLUETOOTH, PrinterConnection.BLUETOOTH_LE, PrinterConnection.USB), 58),
        SupportedPrinterSpec("Epson", "TM-P80", PrinterProtocol.ESC_POS, setOf(PrinterConnection.BLUETOOTH, PrinterConnection.USB), 80),

        // XPrinter
        SupportedPrinterSpec("XPrinter", "XP-58IIH", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("XPrinter", "XP-58IIL", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("XPrinter", "XP-80C", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("XPrinter", "XP-N160II", PrinterProtocol.ESC_POS, setOf(PrinterConnection.USB, PrinterConnection.NETWORK, PrinterConnection.BLUETOOTH), 80),
        SupportedPrinterSpec("XPrinter", "XP-Q200", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("XPrinter", "XP-P300", PrinterProtocol.ESC_POS, btAndUsb, 58, notes = "Mobile 58mm receipt printer"),

        // Bixolon
        SupportedPrinterSpec("Bixolon", "SRP-350III", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Bixolon", "SRP-350plusIII", PrinterProtocol.ESC_POS, allReceiptTransports, 80),
        SupportedPrinterSpec("Bixolon", "SRP-275III", PrinterProtocol.ESC_POS, desktopUsbNet, 76, defaultProfile = PrinterProfile.MM80),

        // Rongta
        SupportedPrinterSpec("Rongta", "RP58", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("Rongta", "RP80", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Rongta", "RP326", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Rongta", "RPP200", PrinterProtocol.ESC_POS, btAndUsb, 58),

        // Panda
        SupportedPrinterSpec("Panda", "PRJ-58D", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("Panda", "PRJ-80B", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Panda", "PRJ-R58B", PrinterProtocol.ESC_POS, btAndUsb, 58),

        // Zjiang
        SupportedPrinterSpec("Zjiang", "ZJ-5802", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("Zjiang", "ZJ-5805", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("Zjiang", "ZJ-8001", PrinterProtocol.ESC_POS, desktopUsbNet, 80),
        SupportedPrinterSpec("Zjiang", "ZJ-8330", PrinterProtocol.ESC_POS, desktopUsbNet, 80),

        // Sunmi
        SupportedPrinterSpec("Sunmi", "InnerPrinter 58mm", PrinterProtocol.ESC_POS, setOf(PrinterConnection.BLUETOOTH, PrinterConnection.SERIAL), 58, notes = "Built-in Sunmi POS terminal printer"),
        SupportedPrinterSpec("Sunmi", "InnerPrinter 80mm", PrinterProtocol.ESC_POS, setOf(PrinterConnection.BLUETOOTH, PrinterConnection.SERIAL), 80),
        SupportedPrinterSpec("Sunmi", "NT310", PrinterProtocol.ESC_POS, desktopUsbNet, 80),

        // Eppos
        SupportedPrinterSpec("Eppos", "EP5802AI", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("Eppos", "EP-RPP02N", PrinterProtocol.ESC_POS, btAndUsb, 58),
        SupportedPrinterSpec("Eppos", "EP802", PrinterProtocol.ESC_POS, desktopUsbNet, 80)
    )
}
