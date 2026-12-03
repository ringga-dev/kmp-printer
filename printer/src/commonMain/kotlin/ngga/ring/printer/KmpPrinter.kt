package ngga.ring.printer

import ngga.ring.printer.model.*
import ngga.ring.printer.util.ConnectionState
import kotlinx.coroutines.flow.*
import ngga.ring.printer.manager.PrinterPermissionManager
import ngga.ring.printer.manager.PrinterConnectorFactory
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.repository.PrinterRepository
import ngga.ring.printer.usecase.DiscoverPrintersUseCase
import ngga.ring.printer.usecase.GetPrinterDiagnosticsUseCase
import ngga.ring.printer.usecase.PrintRawUseCase
import ngga.ring.printer.usecase.PrintReceiptUseCase
import ngga.ring.printer.usecase.PrintTestPageUseCase
import ngga.ring.printer.util.PrinterLogEvent
import ngga.ring.printer.util.PrinterLogger
import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.NvLogoCoordinator
import ngga.ring.printer.util.template.ReceiptTemplate

/**
 * The "Satu Pintu" (Single Entry Point) for the printer library.
 * This class handles all printer operations using a unified Connector architecture.
 */
class KmpPrinter(
    val connectorFactory: PrinterConnectorFactory = PrinterConnectorFactory(),
    private val repository: PrinterRepository = DefaultPrinterRepository(connectorFactory)
) {

    /**
     * Platform-independent utility for managing printer-related permissions.
     */
    private val permissionManager = PrinterPermissionManager()

    val receiptService = ReceiptService()
    
    /**
     * Observe the current connection status of the printer.
     */
    val connectionState: StateFlow<ConnectionState> = repository.connectionState

    private val printRawUseCase = PrintRawUseCase(repository)
    private val printReceiptUseCase = PrintReceiptUseCase(printRawUseCase)
    private val printTestPageUseCase = PrintTestPageUseCase(receiptService, printRawUseCase)
    private val discoverPrintersUseCase = DiscoverPrintersUseCase(repository)
    private val diagnosticsUseCase = GetPrinterDiagnosticsUseCase()
    private val nvLogoCoordinator = NvLogoCoordinator()

    fun setLogger(logger: ((PrinterLogEvent) -> Unit)?) {
        PrinterLogger.setSink(logger)
    }

    /**
     * Checks and requests the necessary permissions for discovery and printing.
     * @param type The connection type (e.g., "BLUETOOTH", "USB", "NETWORK").
     * @param onResult Callback with the final permission state.
     */
    fun checkAndRequestPermissions(type: String, onResult: (Boolean) -> Unit) {
        if (permissionManager.hasPermissions(type)) {
            onResult(true)
        } else {
            permissionManager.requestPermissions(type, onResult)
        }
    }

    fun checkAndRequestPermissions(type: PrinterConnection, onResult: (Boolean) -> Unit) {
        checkAndRequestPermissions(type.value, onResult)
    }

    /**
     * Creates a new CommandBuilder pre-configured for the specific printer.
     */
    fun newCommandBuilder(config: PrinterConfig): ESCPosCommandBuilder {
        return ESCPosCommandBuilder.fromPrinterConfig(config)
    }

    fun newCommandBuilder(config: PrinterTransportConfig): ESCPosCommandBuilder {
        return newCommandBuilder(config.toPrinterConfig())
    }

    fun newCommandBuilder(device: PrinterDevice, profile: PrinterProfile = PrinterProfile.MM58): ESCPosCommandBuilder {
        return newCommandBuilder(device.toPrinterConfig(profile))
    }

    /**
     * Discovers printers based on the specified type.
     */
    fun discovery(
        type: String, 
        config: DiscoveryConfig = DiscoveryConfig(),
        onLog: (String) -> Unit = {}
    ): Flow<List<DiscoveredPrinter>> {
        return discoverPrintersUseCase(type, config, onLog)
    }

    fun discovery(
        type: PrinterConnection,
        config: DiscoveryConfig = DiscoveryConfig(),
        onLog: (String) -> Unit = {}
    ): Flow<List<DiscoveredPrinter>> {
        return discovery(type.value, config, onLog)
    }

    /**
     * Discovers printer devices returning strongly-typed [PrinterDevice] objects.
     */
    fun discoverDevices(
        type: PrinterConnection,
        config: DiscoveryConfig = DiscoveryConfig(),
        onLog: (String) -> Unit = {}
    ): Flow<List<PrinterDevice>> {
        return discovery(type, config, onLog).map { list ->
            list.map { it.toPrinterDevice() }
        }
    }

    fun discoverDevices(
        type: String,
        config: DiscoveryConfig = DiscoveryConfig(),
        onLog: (String) -> Unit = {}
    ): Flow<List<PrinterDevice>> {
        return discovery(type, config, onLog).map { list ->
            list.map { it.toPrinterDevice() }
        }
    }

    fun platformReport(): PrinterPlatformReport {
        return diagnosticsUseCase.report()
    }

    fun troubleshootingHint(connectionType: String): String {
        return diagnosticsUseCase.troubleshootingHint(connectionType)
    }

    fun troubleshootingHint(connectionType: PrinterConnection): String {
        return troubleshootingHint(connectionType.value)
    }

    fun diagnoseUsb(config: PrinterConfig): PrinterUsbDiagnostic {
        return diagnosticsUseCase.diagnoseUsb(config)
    }

    fun diagnoseBle(config: PrinterConfig): PrinterBleDiagnostic {
        return diagnosticsUseCase.diagnoseBle(config)
    }

    fun diagnoseSerial(config: PrinterConfig): PrinterSerialDiagnostic {
        return diagnosticsUseCase.diagnoseSerial(config)
    }

    suspend fun testConnection(config: PrinterConfig): PrintStatus {
        return repository.testConnection(config)
    }

    suspend fun testConnection(device: PrinterDevice, profile: PrinterProfile = PrinterProfile.MM58): PrintStatus {
        return testConnection(device.toPrinterConfig(profile))
    }

    /**
     * Prints a professionally styled receipt using the specified configuration and data.
     */
    fun printReceipt(
        config: PrinterConfig,
        data: ByteArray,
    ): Flow<PrintStatus> = printReceiptUseCase(config, data)

    fun printReceipt(
        device: PrinterDevice,
        data: ByteArray,
        profile: PrinterProfile = PrinterProfile.MM58
    ): Flow<PrintStatus> = printReceipt(device.toPrinterConfig(profile), data)

    /**
     * Sends raw ESC/POS bytes to the printer.
     * This is the lowest level call for custom printing logic.
     * 
     * @param config The target printer configuration.
     * @param data The raw byte array to send.
     */
    fun printRaw(config: PrinterConfig, data: ByteArray): Flow<PrintStatus> = printRawUseCase(config, data)

    fun printRaw(config: PrinterTransportConfig, data: ByteArray): Flow<PrintStatus> {
        return printRaw(config.toPrinterConfig(), data)
    }

    fun printRaw(device: PrinterDevice, data: ByteArray, profile: PrinterProfile = PrinterProfile.MM58): Flow<PrintStatus> {
        return printRaw(device.toPrinterConfig(profile), data)
    }

    /**
     * Direct shortcut to pulse the cash drawer kick pin to open the cash drawer.
     * @param pin Drawer kick pin (0 for Pin 2, 1 for Pin 5).
     */
    fun openCashDrawer(config: PrinterConfig, pin: Int = 0): Flow<PrintStatus> {
        val builder = newCommandBuilder(config).openCashDrawer(pin)
        return printRaw(config, builder.build())
    }

    fun openCashDrawer(device: PrinterDevice, pin: Int = 0, profile: PrinterProfile = PrinterProfile.MM58): Flow<PrintStatus> {
        return openCashDrawer(device.toPrinterConfig(profile), pin)
    }

    fun openCashDrawer(config: PrinterTransportConfig, pin: Int = 0): Flow<PrintStatus> {
        return openCashDrawer(config.toPrinterConfig(), pin)
    }

    /**
     * Direct shortcut to send a beep sound command to the printer buzzer.
     * @param count Number of beeps (1..9).
     * @param duration Duration multiplier (1..9 * 100ms).
     */
    fun beep(config: PrinterConfig, count: Int = 1, duration: Int = 1): Flow<PrintStatus> {
        val builder = newCommandBuilder(config).beep(count, duration)
        return printRaw(config, builder.build())
    }

    fun beep(device: PrinterDevice, count: Int = 1, duration: Int = 1, profile: PrinterProfile = PrinterProfile.MM58): Flow<PrintStatus> {
        return beep(device.toPrinterConfig(profile), count, duration)
    }

    fun beep(config: PrinterTransportConfig, count: Int = 1, duration: Int = 1): Flow<PrintStatus> {
        return beep(config.toPrinterConfig(), count, duration)
    }

    /**
     * Prints a professional hardware test page containing styles, barcodes, and QR codes.
     */
    fun printTestPage(config: PrinterConfig): Flow<PrintStatus> = printTestPageUseCase(config)

    fun printTestPage(device: PrinterDevice, profile: PrinterProfile = PrinterProfile.MM58): Flow<PrintStatus> {
        return printTestPage(device.toPrinterConfig(profile))
    }

    /**
     * Prints using a DSL-style builder.
     * Handles connection and data sending automatically.
     */
    suspend fun print(
        config: PrinterConfig,
        block: ESCPosCommandBuilder.() -> Unit
    ): Flow<PrintStatus> = flow {
        emit(PrintStatus.Processing)
        val builder = newCommandBuilder(config)
            .attachNvLogoCache(nvLogoCoordinator.snapshotFor(config))
            .initialize()
        builder.block()
        
        printRaw(config, builder.build()).collect { status: PrintStatus ->
            emit(status)
        }
    }

    suspend fun print(
        config: PrinterTransportConfig,
        block: ESCPosCommandBuilder.() -> Unit
    ): Flow<PrintStatus> {
        return print(config.toPrinterConfig(), block)
    }

    suspend fun print(
        device: PrinterDevice,
        profile: PrinterProfile = PrinterProfile.MM58,
        block: ESCPosCommandBuilder.() -> Unit
    ): Flow<PrintStatus> {
        return print(device.toPrinterConfig(profile), block)
    }

    /**
     * Prints a [ReceiptTemplate] (including built-in POS templates or JSON templates with Base64 images).
     */
    fun printTemplate(
        config: PrinterConfig,
        template: ReceiptTemplate,
        variables: Map<String, String> = emptyMap()
    ): Flow<PrintStatus> = flow {
        emit(PrintStatus.Processing)
        val builder = newCommandBuilder(config)
            .attachNvLogoCache(nvLogoCoordinator.snapshotFor(config))
        template.renderAsync(builder, variables)
        printRaw(config, builder.build()).collect { status ->
            emit(status)
        }
    }

    fun printTemplate(
        device: PrinterDevice,
        template: ReceiptTemplate,
        variables: Map<String, String> = emptyMap(),
        profile: PrinterProfile = PrinterProfile.MM58
    ): Flow<PrintStatus> = printTemplate(device.toPrinterConfig(profile), template, variables)

    fun printTemplate(
        config: PrinterConfig,
        templateJson: String,
        variables: Map<String, String> = emptyMap()
    ): Flow<PrintStatus> = printTemplate(config, ReceiptTemplate.fromJson(templateJson), variables)

    fun printTemplate(
        device: PrinterDevice,
        templateJson: String,
        variables: Map<String, String> = emptyMap(),
        profile: PrinterProfile = PrinterProfile.MM58
    ): Flow<PrintStatus> = printTemplate(device.toPrinterConfig(profile), templateJson, variables)

    /**
     * Registers (caches) a logo image file (PNG/JPEG/BMP/GIF/WebP) into the printer's
     * non-volatile (NV) memory for fast repeated printing via [ESCPosCommandBuilder.printNvLogo].
     *
     * Also keeps an in-memory bitonal raster copy so [print] automatically falls back to
     * direct `GS v 0` raster printing if NV flash storage fails or is marked unsupported.
     */
    fun registerNvLogo(
        config: PrinterConfig,
        key: Int = 1,
        imageBytes: ByteArray,
        storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
        fallbackToRaster: Boolean = true
    ): Flow<PrintStatus> {
        return nvLogoCoordinator.registerFromImageBytes(
            config = config,
            key = key,
            imageBytes = imageBytes,
            storageMode = storageMode,
            fallbackToRaster = fallbackToRaster,
            dispatchRaw = { bytes -> printRaw(config, bytes) }
        )
    }

    fun registerNvLogo(
        device: PrinterDevice,
        key: Int = 1,
        imageBytes: ByteArray,
        profile: PrinterProfile = PrinterProfile.MM58,
        storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
        fallbackToRaster: Boolean = true
    ): Flow<PrintStatus> {
        return registerNvLogo(device.toPrinterConfig(profile), key, imageBytes, storageMode, fallbackToRaster)
    }

    fun registerNvLogo(
        config: PrinterTransportConfig,
        key: Int = 1,
        imageBytes: ByteArray,
        storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
        fallbackToRaster: Boolean = true
    ): Flow<PrintStatus> {
        return registerNvLogo(config.toPrinterConfig(), key, imageBytes, storageMode, fallbackToRaster)
    }

    /**
     * Registers pre-packed 1-bit raster bytes into printer NV memory and local fallback cache.
     */
    fun registerNvLogoRaster(
        config: PrinterConfig,
        key: Int = 1,
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
        fallbackToRaster: Boolean = true
    ): Flow<PrintStatus> {
        return nvLogoCoordinator.registerFromRaster(
            config = config,
            key = key,
            rasterBytes = rasterBytes,
            width = width,
            height = height,
            storageMode = storageMode,
            fallbackToRaster = fallbackToRaster,
            dispatchRaw = { bytes -> printRaw(config, bytes) }
        )
    }

    /**
     * Marks cached NV logos for [config] as unsupported by printer firmware so future
     * [ESCPosCommandBuilder.printNvLogo] calls fall back to direct raster printing.
     */
    suspend fun markNvUnsupported(config: PrinterConfig) {
        nvLogoCoordinator.markNvUnsupported(config)
    }

    /**
     * Clears cached NV logo fallback entries (for [config], or all endpoints if `null`).
     */
    suspend fun clearNvLogoCache(config: PrinterConfig? = null) {
        nvLogoCoordinator.clear(config)
    }

    /**
     * Prints a label using TSPL command builder DSL.
     */
    suspend fun printLabel(
        config: PrinterConfig,
        widthMm: Double = 40.0,
        heightMm: Double = 30.0,
        block: ngga.ring.printer.util.tspl.TsplCommandBuilder.() -> Unit
    ): Flow<PrintStatus> = flow {
        emit(PrintStatus.Processing)
        val builder = ngga.ring.printer.util.tspl.TsplCommandBuilder(widthMm, heightMm)
        builder.block()
        printRaw(config, builder.build()).collect { status ->
            emit(status)
        }
    }

    suspend fun printLabel(
        device: PrinterDevice,
        widthMm: Double = 40.0,
        heightMm: Double = 30.0,
        profile: PrinterProfile = PrinterProfile.MM58,
        block: ngga.ring.printer.util.tspl.TsplCommandBuilder.() -> Unit
    ): Flow<PrintStatus> {
        return printLabel(device.toPrinterConfig(profile), widthMm, heightMm, block)
    }

    /**
     * Monitors the real-time status of the connected printer.
     * Emits PrinterStatus updates (online, paper out, cover open, etc.).
     *
     * @param config The printer configuration.
     * @param intervalMs Polling interval in milliseconds (default 2000ms).
     */
    fun monitorStatus(config: PrinterConfig, intervalMs: Long = 2000): Flow<PrinterStatus> {
        return repository.monitorStatus(config, intervalMs)
    }

    fun monitorStatus(device: PrinterDevice, profile: PrinterProfile = PrinterProfile.MM58, intervalMs: Long = 2000): Flow<PrinterStatus> {
        return monitorStatus(device.toPrinterConfig(profile), intervalMs)
    }

    /**
     * Queries the printer status once.
     */
    suspend fun queryStatus(): PrinterStatus {
        return repository.queryStatus()
    }

    /**
     * Creates an isolated, dedicated [PrinterSession] for this config.
     * Useful when managing multiple concurrent printers (e.g. Kitchen and Cashier).
     */
    fun openSession(config: PrinterConfig): ngga.ring.printer.session.PrinterSession {
        val connector = connectorFactory.create(config)
        return ngga.ring.printer.session.DefaultPrinterSession(config, connector)
    }

    fun openSession(device: PrinterDevice, profile: PrinterProfile = PrinterProfile.MM58): ngga.ring.printer.session.PrinterSession {
        return openSession(device.toPrinterConfig(profile))
    }

    fun openSession(config: PrinterTransportConfig): ngga.ring.printer.session.PrinterSession {
        return openSession(config.toPrinterConfig())
    }

    /**
     * Manually disconnects the current active connector.
     */
    suspend fun disconnect() {
        repository.disconnect()
    }
}
