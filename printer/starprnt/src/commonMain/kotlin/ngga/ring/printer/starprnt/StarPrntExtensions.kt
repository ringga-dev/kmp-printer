package ngga.ring.printer.starprnt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterDevice
import ngga.ring.printer.model.PrinterProfile
import ngga.ring.printer.model.PrinterTransportConfig
import ngga.ring.printer.session.PrinterSession
import ngga.ring.printer.util.escpos.ESCPosConfig

/**
 * Builds and prints a Star Micronics receipt using [StarPrntCommandBuilder].
 */
suspend fun KmpPrinter.printStarPrnt(
    config: PrinterConfig,
    block: StarPrntCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = StarPrntCommandBuilder(
        ESCPosConfig(
            charsPerLine = config.characterPerLine.coerceAtLeast(1),
            paperWidthDots = if (config.paperWidthDots > 0) config.paperWidthDots else ((config.paperWidth - 10) * 8).coerceAtLeast(384),
            charset = config.charsetName
        )
    ).initialize()
    builder.block()
    printRaw(config, builder.build()).collect { status ->
        emit(status)
    }
}

suspend fun KmpPrinter.printStarPrnt(
    device: PrinterDevice,
    profile: PrinterProfile = PrinterProfile.MM80,
    block: StarPrntCommandBuilder.() -> Unit
): Flow<PrintStatus> = printStarPrnt(device.toPrinterConfig(profile), block)

suspend fun KmpPrinter.printStarPrnt(
    config: PrinterTransportConfig,
    block: StarPrntCommandBuilder.() -> Unit
): Flow<PrintStatus> = printStarPrnt(config.toPrinterConfig(), block)

suspend fun PrinterSession.printStarPrnt(
    block: StarPrntCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = StarPrntCommandBuilder(
        ESCPosConfig(
            charsPerLine = config.characterPerLine.coerceAtLeast(1),
            paperWidthDots = if (config.paperWidthDots > 0) config.paperWidthDots else ((config.paperWidth - 10) * 8).coerceAtLeast(384),
            charset = config.charsetName
        )
    ).initialize()
    builder.block()
    printRaw(builder.build()).collect { status ->
        emit(status)
    }
}
