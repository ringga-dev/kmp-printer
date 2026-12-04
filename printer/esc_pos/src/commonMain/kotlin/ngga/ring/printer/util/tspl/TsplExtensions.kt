package ngga.ring.printer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.catalog.PrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterDevice
import ngga.ring.printer.model.PrinterProfile
import ngga.ring.printer.model.PrinterTransportConfig
import ngga.ring.printer.session.PrinterSession
import ngga.ring.printer.util.tspl.TsplCommandBuilder

/**
 * Prints a label using [TsplCommandBuilder] DSL via [KmpPrinter].
 */
fun KmpPrinter.printLabel(
    config: PrinterConfig,
    widthMm: Double = 40.0,
    heightMm: Double = 30.0,
    block: TsplCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = TsplCommandBuilder(widthMm, heightMm, config.charsetName)
    builder.block()
    printRaw(config, builder.build()).collect { status ->
        emit(status)
    }
}

fun KmpPrinter.printLabel(
    device: PrinterDevice,
    widthMm: Double = 40.0,
    heightMm: Double = 30.0,
    profile: PrinterProfile = PrinterProfile.MM58,
    block: TsplCommandBuilder.() -> Unit
): Flow<PrintStatus> = printLabel(device.toPrinterConfig(profile), widthMm, heightMm, block)

fun KmpPrinter.printLabel(
    config: PrinterTransportConfig,
    widthMm: Double = 40.0,
    heightMm: Double = 30.0,
    block: TsplCommandBuilder.() -> Unit
): Flow<PrintStatus> = printLabel(config.toPrinterConfig(), widthMm, heightMm, block)

fun PrinterSession.printLabel(
    widthMm: Double = 40.0,
    heightMm: Double = 30.0,
    block: TsplCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = TsplCommandBuilder(widthMm, heightMm, config.charsetName)
    builder.block()
    printRaw(builder.build()).collect { status ->
        emit(status)
    }
}

/**
 * Official catalog of TSPL desktop barcode/label printer brands & models.
 */
object TsplSupportedPrinters : PrinterCatalog {
    override val protocol: PrinterProtocol = PrinterProtocol.TSPL

    private val desktopUsbNet = setOf(PrinterConnection.USB, PrinterConnection.NETWORK, PrinterConnection.SERIAL)
    private val btAndUsb = setOf(PrinterConnection.BLUETOOTH, PrinterConnection.USB)

    override val supportedPrinters: List<SupportedPrinterSpec> = listOf(
        SupportedPrinterSpec("TSC", "TTP-244 Pro", PrinterProtocol.TSPL, desktopUsbNet, 108, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("TSC", "TE200", PrinterProtocol.TSPL, desktopUsbNet, 108, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("XPrinter", "XP-365B", PrinterProtocol.TSPL, btAndUsb, 80, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("XPrinter", "XP-420B", PrinterProtocol.TSPL, desktopUsbNet + PrinterConnection.BLUETOOTH, 108, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("XPrinter", "XP-470B", PrinterProtocol.TSPL, desktopUsbNet, 108, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Gprinter", "GP-1324D", PrinterProtocol.TSPL, desktopUsbNet, 108, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("HPRT", "N41", PrinterProtocol.TSPL, btAndUsb, 108, 203, PrinterProfile.MM80),
        SupportedPrinterSpec("Panda", "PRJ-L80", PrinterProtocol.TSPL, btAndUsb, 80, 203, PrinterProfile.MM80)
    )
}
