package ngga.ring.printer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.model.NvStorageMode
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterDevice
import ngga.ring.printer.model.PrinterProfile
import ngga.ring.printer.model.PrinterTransportConfig
import ngga.ring.printer.session.PrinterSession
import ngga.ring.printer.usecase.PrintTestPageUseCase
import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.NvLogoCoordinator
import ngga.ring.printer.util.template.ReceiptTemplate

private const val KEY_RECEIPT_SERVICE = "escpos.receiptService"
private const val KEY_NV_COORDINATOR = "escpos.nvLogoCoordinator"

val KmpPrinter.receiptService: ReceiptService
    get() = runtimeExtensions.getOrPut(KEY_RECEIPT_SERVICE) { ReceiptService() } as ReceiptService

private fun KmpPrinter.nvCoordinator(): NvLogoCoordinator =
    runtimeExtensions.getOrPut(KEY_NV_COORDINATOR) { NvLogoCoordinator() } as NvLogoCoordinator

private fun PrinterSession.nvCoordinator(): NvLogoCoordinator =
    sessionExtensions.getOrPut(KEY_NV_COORDINATOR) { NvLogoCoordinator() } as NvLogoCoordinator

fun KmpPrinter.newCommandBuilder(config: PrinterConfig): ESCPosCommandBuilder =
    ESCPosCommandBuilder.fromPrinterConfig(config)

fun KmpPrinter.newCommandBuilder(config: PrinterTransportConfig): ESCPosCommandBuilder =
    newCommandBuilder(config.toPrinterConfig())

fun KmpPrinter.newCommandBuilder(
    device: PrinterDevice,
    profile: PrinterProfile = PrinterProfile.MM58
): ESCPosCommandBuilder = newCommandBuilder(device.toPrinterConfig(profile))

fun KmpPrinter.openCashDrawer(config: PrinterConfig, pin: Int = 0): Flow<PrintStatus> {
    val builder = newCommandBuilder(config).openCashDrawer(pin)
    return printRaw(config, builder.build())
}

fun KmpPrinter.openCashDrawer(
    device: PrinterDevice,
    pin: Int = 0,
    profile: PrinterProfile = PrinterProfile.MM58
): Flow<PrintStatus> = openCashDrawer(device.toPrinterConfig(profile), pin)

fun KmpPrinter.openCashDrawer(config: PrinterTransportConfig, pin: Int = 0): Flow<PrintStatus> =
    openCashDrawer(config.toPrinterConfig(), pin)

fun KmpPrinter.beep(config: PrinterConfig, count: Int = 1, duration: Int = 1): Flow<PrintStatus> {
    val builder = newCommandBuilder(config).beep(count, duration)
    return printRaw(config, builder.build())
}

fun KmpPrinter.beep(
    device: PrinterDevice,
    count: Int = 1,
    duration: Int = 1,
    profile: PrinterProfile = PrinterProfile.MM58
): Flow<PrintStatus> = beep(device.toPrinterConfig(profile), count, duration)

fun KmpPrinter.beep(
    config: PrinterTransportConfig,
    count: Int = 1,
    duration: Int = 1
): Flow<PrintStatus> = beep(config.toPrinterConfig(), count, duration)

fun KmpPrinter.printTestPage(config: PrinterConfig): Flow<PrintStatus> =
    PrintTestPageUseCase(receiptService) { cfg, bytes -> printRaw(cfg, bytes) }(config)

fun KmpPrinter.printTestPage(
    device: PrinterDevice,
    profile: PrinterProfile = PrinterProfile.MM58
): Flow<PrintStatus> = printTestPage(device.toPrinterConfig(profile))

suspend fun KmpPrinter.print(
    config: PrinterConfig,
    block: ESCPosCommandBuilder.() -> Unit
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = newCommandBuilder(config)
        .attachNvLogoCache(nvCoordinator().snapshotFor(config))
        .initialize()
    builder.block()
    printRaw(config, builder.build()).collect { status ->
        emit(status)
    }
}

suspend fun KmpPrinter.print(
    config: PrinterTransportConfig,
    block: ESCPosCommandBuilder.() -> Unit
): Flow<PrintStatus> = print(config.toPrinterConfig(), block)

suspend fun KmpPrinter.print(
    device: PrinterDevice,
    profile: PrinterProfile = PrinterProfile.MM58,
    block: ESCPosCommandBuilder.() -> Unit
): Flow<PrintStatus> = print(device.toPrinterConfig(profile), block)

fun KmpPrinter.printTemplate(
    config: PrinterConfig,
    template: ReceiptTemplate,
    variables: Map<String, String> = emptyMap()
): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = newCommandBuilder(config)
        .attachNvLogoCache(nvCoordinator().snapshotFor(config))
    template.renderAsync(builder, variables)
    printRaw(config, builder.build()).collect { status ->
        emit(status)
    }
}

fun KmpPrinter.printTemplate(
    device: PrinterDevice,
    template: ReceiptTemplate,
    variables: Map<String, String> = emptyMap(),
    profile: PrinterProfile = PrinterProfile.MM58
): Flow<PrintStatus> = printTemplate(device.toPrinterConfig(profile), template, variables)

fun KmpPrinter.printTemplate(
    config: PrinterConfig,
    templateJson: String,
    variables: Map<String, String> = emptyMap()
): Flow<PrintStatus> = printTemplate(config, ReceiptTemplate.fromJson(templateJson), variables)

fun KmpPrinter.printTemplate(
    device: PrinterDevice,
    templateJson: String,
    variables: Map<String, String> = emptyMap(),
    profile: PrinterProfile = PrinterProfile.MM58
): Flow<PrintStatus> = printTemplate(device.toPrinterConfig(profile), templateJson, variables)

fun KmpPrinter.registerNvLogo(
    config: PrinterConfig,
    key: Int = 1,
    imageBytes: ByteArray,
    storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    fallbackToRaster: Boolean = true
): Flow<PrintStatus> = nvCoordinator().registerFromImageBytes(
    config = config,
    key = key,
    imageBytes = imageBytes,
    storageMode = storageMode,
    fallbackToRaster = fallbackToRaster,
    dispatchRaw = { bytes -> printRaw(config, bytes) }
)

fun KmpPrinter.registerNvLogo(
    device: PrinterDevice,
    key: Int = 1,
    imageBytes: ByteArray,
    profile: PrinterProfile = PrinterProfile.MM58,
    storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    fallbackToRaster: Boolean = true
): Flow<PrintStatus> = registerNvLogo(device.toPrinterConfig(profile), key, imageBytes, storageMode, fallbackToRaster)

fun KmpPrinter.registerNvLogo(
    config: PrinterTransportConfig,
    key: Int = 1,
    imageBytes: ByteArray,
    storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    fallbackToRaster: Boolean = true
): Flow<PrintStatus> = registerNvLogo(config.toPrinterConfig(), key, imageBytes, storageMode, fallbackToRaster)

fun KmpPrinter.registerNvLogoRaster(
    config: PrinterConfig,
    key: Int = 1,
    rasterBytes: ByteArray,
    width: Int,
    height: Int,
    storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    fallbackToRaster: Boolean = true
): Flow<PrintStatus> = nvCoordinator().registerFromRaster(
    config = config,
    key = key,
    rasterBytes = rasterBytes,
    width = width,
    height = height,
    storageMode = storageMode,
    fallbackToRaster = fallbackToRaster,
    dispatchRaw = { bytes -> printRaw(config, bytes) }
)

suspend fun KmpPrinter.markNvUnsupported(config: PrinterConfig) {
    nvCoordinator().markNvUnsupported(config)
}

suspend fun KmpPrinter.clearNvLogoCache(config: PrinterConfig? = null) {
    nvCoordinator().clear(config)
}

// ── PrinterSession ESC/POS Extensions ────────────────────────────────────

suspend fun PrinterSession.print(block: ESCPosCommandBuilder.() -> Unit): Flow<PrintStatus> = flow {
    emit(PrintStatus.Processing)
    val builder = ESCPosCommandBuilder.fromPrinterConfig(config)
        .attachNvLogoCache(nvCoordinator().snapshotFor(config))
        .initialize()
    builder.block()
    printRaw(builder.build()).collect { status ->
        emit(status)
    }
}

suspend fun PrinterSession.openCashDrawer(pin: Int = 0): Boolean {
    val builder = ESCPosCommandBuilder.fromPrinterConfig(config).openCashDrawer(pin)
    return sendData(builder.build())
}

suspend fun PrinterSession.beep(count: Int = 1, duration: Int = 1): Boolean {
    val builder = ESCPosCommandBuilder.fromPrinterConfig(config).beep(count, duration)
    return sendData(builder.build())
}

fun PrinterSession.registerNvLogo(
    key: Int = 1,
    imageBytes: ByteArray,
    storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    fallbackToRaster: Boolean = true
): Flow<PrintStatus> = nvCoordinator().registerFromImageBytes(
    config = config,
    key = key,
    imageBytes = imageBytes,
    storageMode = storageMode,
    fallbackToRaster = fallbackToRaster,
    dispatchRaw = { bytes -> printRaw(bytes) }
)

fun PrinterSession.registerNvLogoRaster(
    key: Int = 1,
    rasterBytes: ByteArray,
    width: Int,
    height: Int,
    storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    fallbackToRaster: Boolean = true
): Flow<PrintStatus> = nvCoordinator().registerFromRaster(
    config = config,
    key = key,
    rasterBytes = rasterBytes,
    width = width,
    height = height,
    storageMode = storageMode,
    fallbackToRaster = fallbackToRaster,
    dispatchRaw = { bytes -> printRaw(bytes) }
)

suspend fun PrinterSession.markNvUnsupported() {
    nvCoordinator().markNvUnsupported(config)
}
