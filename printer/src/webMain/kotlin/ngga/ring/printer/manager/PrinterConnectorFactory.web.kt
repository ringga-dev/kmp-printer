package ngga.ring.printer.manager

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType

actual class PrinterConnectorFactory actual constructor() : PrinterConnectorProvider {
    actual override fun create(config: PrinterConfig): PrinterConnector {
        return when (PrinterConnectionType.normalize(config.connectionType)) {
            PrinterConnectionType.BLUETOOTH,
            PrinterConnectionType.BLUETOOTH_LE -> WebBluetoothConnector()
            PrinterConnectionType.USB -> WebUsbConnector()
            PrinterConnectionType.SERIAL -> WebSerialConnector()
            PrinterConnectionType.VIRTUAL -> VirtualPrinterConnector()
            else -> object : PrinterConnector {
                override suspend fun connect(config: PrinterConfig) = false
                override suspend fun sendData(data: ByteArray) = false
                override suspend fun readData(count: Int, timeout: Long) = null
                override suspend fun disconnect() {}
                override fun isConnected() = false
            }
        }
    }

    actual override fun discovery(
        type: String,
        config: DiscoveryConfig,
        onLog: (String) -> Unit
    ): Flow<List<DiscoveredPrinter>> = flow {
        // Browser APIs require a user gesture picker rather than passive discovery.
        emit(emptyList())
    }
}
