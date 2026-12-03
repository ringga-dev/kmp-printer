package ngga.ring.printer.manager

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType

/**
 * Fallback connector for hardware transports not yet bound in WasmJS.
 * Reports failure cleanly without throwing so callers can handle unsupported
 * transports safely.
 */
internal class UnsupportedWasmConnector : PrinterConnector {
    override suspend fun connect(config: PrinterConfig): Boolean = false
    override suspend fun sendData(data: ByteArray): Boolean = false
    override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
    override suspend fun disconnect() {}
    override fun isConnected(): Boolean = false
}

/**
 * WasmJS implementation of [PrinterConnectorFactory].
 *
 * Supports [VirtualPrinterConnector] for preview/testing workflows; browser
 * WebUSB/WebSerial Wasm bindings are tracked separately in issue #7.
 */
actual class PrinterConnectorFactory actual constructor() : PrinterConnectorProvider {
    actual override fun create(config: PrinterConfig): PrinterConnector {
        return when (PrinterConnectionType.normalize(config.connectionType)) {
            PrinterConnectionType.VIRTUAL -> VirtualPrinterConnector()
            else -> UnsupportedWasmConnector()
        }
    }

    actual override fun discovery(
        type: String,
        config: DiscoveryConfig,
        onLog: (String) -> Unit
    ): Flow<List<DiscoveredPrinter>> = flow {
        emit(emptyList())
    }
}
