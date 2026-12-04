package ngga.ring.printer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.manager.PrinterConnectorFactory
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.manager.PrinterPermissionManager
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterBleDiagnostic
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterDevice
import ngga.ring.printer.model.PrinterPlatformReport
import ngga.ring.printer.model.PrinterProfile
import ngga.ring.printer.model.PrinterSerialDiagnostic
import ngga.ring.printer.model.PrinterStatus
import ngga.ring.printer.model.PrinterTransportConfig
import ngga.ring.printer.model.PrinterUsbDiagnostic
import ngga.ring.printer.model.toPrinterDevice
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.repository.PrinterRepository
import ngga.ring.printer.session.DefaultPrinterSession
import ngga.ring.printer.session.InMemoryPrintJobStore
import ngga.ring.printer.session.PrintJobStore
import ngga.ring.printer.session.PrinterSession
import kotlin.jvm.JvmOverloads
import ngga.ring.printer.usecase.DiscoverPrintersUseCase
import ngga.ring.printer.usecase.GetPrinterDiagnosticsUseCase
import ngga.ring.printer.usecase.PrintRawUseCase
import ngga.ring.printer.usecase.PrintReceiptUseCase
import ngga.ring.printer.util.ConnectionState
import ngga.ring.printer.util.PrinterLogEvent
import ngga.ring.printer.util.PrinterLogger

/**
 * The "Satu Pintu" (Single Entry Point) for the printer library.
 * Handles discovery, transport connections, sessions, diagnostics, and raw dispatching.
 * Protocol-specific DSLs (`print`, `printCpcl`, `printStarPrnt`, `printLabel`) are provided
 * as extension functions by each protocol module.
 */
class KmpPrinter(
    val connectorFactory: PrinterConnectorProvider = PrinterConnectorFactory(),
    private val repository: PrinterRepository = DefaultPrinterRepository(connectorFactory)
) {

    private val permissionManager = PrinterPermissionManager()

    /**
     * Per-instance extension storage used by protocol modules (e.g., NV logo caching).
     */
    val runtimeExtensions: MutableMap<String, Any> = mutableMapOf()

    /**
     * Observe the current connection status of the printer.
     */
    val connectionState: StateFlow<ConnectionState> = repository.connectionState

    internal val printRawUseCase = PrintRawUseCase(repository)
    private val printReceiptUseCase = PrintReceiptUseCase(printRawUseCase)
    private val discoverPrintersUseCase = DiscoverPrintersUseCase(repository)
    private val diagnosticsUseCase = GetPrinterDiagnosticsUseCase()

    fun setLogger(logger: ((PrinterLogEvent) -> Unit)?) {
        PrinterLogger.setSink(logger)
    }

    /**
     * Checks and requests the necessary permissions for discovery and printing.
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

    fun platformReport(): PrinterPlatformReport = diagnosticsUseCase.report()

    fun troubleshootingHint(connectionType: String): String = diagnosticsUseCase.troubleshootingHint(connectionType)

    fun troubleshootingHint(connectionType: PrinterConnection): String = troubleshootingHint(connectionType.value)

    fun diagnoseUsb(config: PrinterConfig): PrinterUsbDiagnostic = diagnosticsUseCase.diagnoseUsb(config)

    fun diagnoseBle(config: PrinterConfig): PrinterBleDiagnostic = diagnosticsUseCase.diagnoseBle(config)

    fun diagnoseSerial(config: PrinterConfig): PrinterSerialDiagnostic = diagnosticsUseCase.diagnoseSerial(config)

    suspend fun testConnection(config: PrinterConfig): PrintStatus = repository.testConnection(config)

    suspend fun testConnection(device: PrinterDevice, profile: PrinterProfile = PrinterProfile.MM58): PrintStatus =
        testConnection(device.toPrinterConfig(profile))

    /**
     * Prints a pre-built receipt payload using the specified configuration and data.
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
     * Sends raw printer command bytes directly to the target device.
     */
    fun printRaw(config: PrinterConfig, data: ByteArray): Flow<PrintStatus> = printRawUseCase(config, data)

    fun printRaw(config: PrinterTransportConfig, data: ByteArray): Flow<PrintStatus> =
        printRaw(config.toPrinterConfig(), data)

    fun printRaw(device: PrinterDevice, data: ByteArray, profile: PrinterProfile = PrinterProfile.MM58): Flow<PrintStatus> =
        printRaw(device.toPrinterConfig(profile), data)

    /**
     * Monitors the real-time status of the connected printer.
     */
    @JvmOverloads
    fun monitorStatus(
        config: PrinterConfig,
        intervalMs: Long = 2000,
        protocol: PrinterProtocol = config.protocol
    ): Flow<PrinterStatus> = repository.monitorStatus(config, intervalMs, protocol)

    @JvmOverloads
    fun monitorStatus(
        device: PrinterDevice,
        profile: PrinterProfile = PrinterProfile.MM58,
        intervalMs: Long = 2000,
        protocol: PrinterProtocol = PrinterProtocol.ESC_POS
    ): Flow<PrinterStatus> = monitorStatus(device.toPrinterConfig(profile), intervalMs, protocol)

    /**
     * Queries the printer status once, defaulting to the active printer's protocol.
     */
    @JvmOverloads
    suspend fun queryStatus(protocol: PrinterProtocol? = null): PrinterStatus =
        repository.queryStatus(protocol)

    /**
     * Creates an isolated, dedicated [PrinterSession] for this config,
     * optionally backed by a persistent [PrintJobStore].
     */
    @JvmOverloads
    fun openSession(
        config: PrinterConfig,
        jobStore: PrintJobStore = InMemoryPrintJobStore()
    ): PrinterSession {
        val connector = connectorFactory.create(config)
        return DefaultPrinterSession(config, connector, jobStore = jobStore)
    }

    @JvmOverloads
    fun openSession(
        device: PrinterDevice,
        profile: PrinterProfile = PrinterProfile.MM58,
        jobStore: PrintJobStore = InMemoryPrintJobStore()
    ): PrinterSession = openSession(device.toPrinterConfig(profile), jobStore)

    @JvmOverloads
    fun openSession(
        config: PrinterTransportConfig,
        jobStore: PrintJobStore = InMemoryPrintJobStore()
    ): PrinterSession = openSession(config.toPrinterConfig(), jobStore)

    /**
     * Manually disconnects the current active connector.
     */
    suspend fun disconnect() {
        repository.disconnect()
    }
}
