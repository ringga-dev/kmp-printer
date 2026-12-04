package ngga.ring.printer.manager

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.model.PrinterStatus
import kotlin.jvm.JvmOverloads

/**
 * Real-time printer status monitor.
 * Delegates query construction and response parsing to a [PrinterStatusCodec]
 * (defaults to ESC/POS `DLE EOT`, with support for TSPL, CPCL, and StarPRNT).
 */
class PrinterStatusMonitor(
    private val defaultCodec: PrinterStatusCodec = EscPosStatusCodec
) {

    /**
     * Continuously polls the printer for status updates using [protocol].
     */
    @JvmOverloads
    fun monitor(
        connector: PrinterConnector,
        intervalMs: Long = 2000,
        protocol: PrinterProtocol = defaultCodec.protocol
    ): Flow<PrinterStatus> = flow {
        val codec = PrinterStatusCodecs.forProtocol(protocol)
        while (connector.isConnected()) {
            emit(queryStatus(connector, codec))
            delay(intervalMs)
        }
    }

    /**
     * Performs a single status query using [protocol].
     */
    @JvmOverloads
    suspend fun queryStatus(
        connector: PrinterConnector,
        protocol: PrinterProtocol = defaultCodec.protocol
    ): PrinterStatus = queryStatus(connector, PrinterStatusCodecs.forProtocol(protocol))

    /**
     * Performs a single status query using an explicit [codec].
     */
    suspend fun queryStatus(
        connector: PrinterConnector,
        codec: PrinterStatusCodec
    ): PrinterStatus {
        return try {
            codec.query(connector)
        } catch (e: Exception) {
            PrinterStatus(
                isOnline = false,
                isError = true,
                isStatusSupported = false,
                message = e.message ?: "Status query failed."
            )
        }
    }
}
