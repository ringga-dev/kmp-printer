package ngga.ring.printer.manager

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBPeripheral
import platform.Foundation.NSNumber
import platform.darwin.NSObject

/**
 * iOS factory and discovery entry point for printer transports.
 */
actual class PrinterConnectorFactory actual constructor() : PrinterConnectorProvider {

    actual override fun create(config: PrinterConfig): PrinterConnector {
        return when (PrinterConnectionType.normalize(config.connectionType)) {
            PrinterConnectionType.BLUETOOTH,
            PrinterConnectionType.BLUETOOTH_LE -> IosBluetoothConnector()
            PrinterConnectionType.NETWORK -> IosNetworkConnector()
            PrinterConnectionType.VIRTUAL -> VirtualPrinterConnector()
            else -> UnsupportedIosConnector
        }
    }

    actual override fun discovery(
        type: String,
        config: DiscoveryConfig,
        onLog: (String) -> Unit
    ): Flow<List<DiscoveredPrinter>> = callbackFlow {
        val normalizedType = PrinterConnectionType.normalize(type)
        onLog("Scanning for $normalizedType...")
        val discoveredDevices = mutableListOf<DiscoveredPrinter>()

        if (config.showVirtualDevices) {
            discoveredDevices.add(
                DiscoveredPrinter(
                    name = "[VIRTUAL] $type iOS Printer",
                    connectionType = normalizedType,
                    address = if (normalizedType == PrinterConnectionType.NETWORK) "192.168.1.102" else "UUID-IOS-TEST-1234"
                )
            )
            trySend(discoveredDevices.toList())
        }

        when (normalizedType) {
            PrinterConnectionType.BLUETOOTH,
            PrinterConnectionType.BLUETOOTH_LE -> {
                val delegate = object : NSObject(), CBCentralManagerDelegateProtocol {
                    override fun centralManagerDidUpdateState(central: CBCentralManager) {
                        when (central.state) {
                            CBManagerStatePoweredOn -> central.scanForPeripheralsWithServices(null, null)
                            CBManagerStatePoweredOff -> onLog("Bluetooth is OFF")
                            else -> Unit
                        }
                    }

                    override fun centralManager(
                        central: CBCentralManager,
                        didDiscoverPeripheral: CBPeripheral,
                        advertisementData: Map<Any?, *>,
                        RSSI: NSNumber
                    ) {
                        val name = didDiscoverPeripheral.name ?: "Unknown Device"
                        val address = didDiscoverPeripheral.identifier.UUIDString
                        if (discoveredDevices.none { it.address == address }) {
                            discoveredDevices.add(
                                DiscoveredPrinter(name, PrinterConnectionType.BLUETOOTH_LE, address)
                            )
                            trySend(discoveredDevices.toList())
                        }
                    }
                }

                val centralManager = CBCentralManager(delegate = delegate, queue = null)
                awaitClose { centralManager.stopScan() }
            }

            PrinterConnectionType.NETWORK -> {
                val job = launch {
                    IosNetworkDiscovery.discover(onLog).collectLatest { bonjourDevices ->
                        val merged = (discoveredDevices + bonjourDevices)
                            .distinctBy { "${it.address}:${it.port}" }
                        trySend(merged)
                    }
                }
                awaitClose { job.cancel() }
            }

            else -> {
                trySend(discoveredDevices.toList())
                awaitClose { }
            }
        }
    }

    private object UnsupportedIosConnector : PrinterConnector {
        override suspend fun connect(config: PrinterConfig) = false
        override suspend fun sendData(data: ByteArray) = false
        override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
        override suspend fun disconnect() = Unit
        override fun isConnected() = false
    }
}
