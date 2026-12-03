package ngga.ring.printer.cpcl

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterDevice
import ngga.ring.printer.model.PrinterProfile
import ngga.ring.printer.model.PrinterTransportConfig
import ngga.ring.printer.session.PrinterSession

/**
 * Builds and prints a CPCL label/waybill using [CpclCommandBuilder].
 */
suspend fun KmpPrinter.printCpcl(
    config: PrinterConfig,
    heightDots: Int = 600,
    copies: Int = 1,
    dpi: Int = 200,
    block: CpclCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = CpclCommandBuilder(
        heightDots = heightDots,
        copies = copies,
        dpiX = dpi,
        dpiY = dpi,
        charset = config.charsetName
    )
    builder.block()
    printRaw(config, builder.build()).collect { status ->
        emit(status)
    }
}

suspend fun KmpPrinter.printCpcl(
    device: PrinterDevice,
    heightDots: Int = 600,
    copies: Int = 1,
    dpi: Int = 200,
    profile: PrinterProfile = PrinterProfile.MM58,
    block: CpclCommandBuilder.() -> Unit
): Flow<PrintStatus> = printCpcl(device.toPrinterConfig(profile), heightDots, copies, dpi, block)

suspend fun KmpPrinter.printCpcl(
    config: PrinterTransportConfig,
    heightDots: Int = 600,
    copies: Int = 1,
    dpi: Int = 200,
    block: CpclCommandBuilder.() -> Unit
): Flow<PrintStatus> = printCpcl(config.toPrinterConfig(), heightDots, copies, dpi, block)

suspend fun PrinterSession.printCpcl(
    heightDots: Int = 600,
    copies: Int = 1,
    dpi: Int = 200,
    block: CpclCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = CpclCommandBuilder(
        heightDots = heightDots,
        copies = copies,
        dpiX = dpi,
        dpiY = dpi,
        charset = config.charsetName
    )
    builder.block()
    printRaw(builder.build()).collect { status ->
        emit(status)
    }
}
