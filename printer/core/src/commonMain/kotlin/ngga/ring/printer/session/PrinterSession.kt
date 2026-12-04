package ngga.ring.printer.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterStatus
import ngga.ring.printer.util.ConnectionState

/**
 * Represents an isolated, stateful connection session to a specific printer.
 * Allows multiple printers (e.g. Cashier + Kitchen) to be used concurrently
 * without cross-talk or race conditions.
 */
interface PrinterSession {
    val config: PrinterConfig
    val connectionState: StateFlow<ConnectionState>
    val isConnected: Boolean

    /**
     * Per-session extension storage used by protocol modules (e.g., NV logo caching).
     */
    val sessionExtensions: MutableMap<String, Any>

    suspend fun connect(): Boolean

    suspend fun sendData(data: ByteArray): Boolean

    fun printRaw(data: ByteArray): Flow<PrintStatus>

    suspend fun queryStatus(protocol: PrinterProtocol = config.protocol): PrinterStatus

    fun monitorStatus(
        intervalMs: Long = 2000,
        protocol: PrinterProtocol = config.protocol
    ): Flow<PrinterStatus>

    suspend fun disconnect()
}
