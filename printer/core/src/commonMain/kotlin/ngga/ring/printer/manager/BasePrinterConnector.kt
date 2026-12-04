package ngga.ring.printer.manager

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.model.PrinterConfig

/**
 * Base implementation of [PrinterConnector] that provides concurrency protection
 * and flow control (chunked sending).
 */
abstract class BasePrinterConnector : PrinterConnector {
    private val mutex = Mutex()
    private var chunkSize: Int = 512
    private var chunkDelayMs: Long = 20
    private var configuredProtocol: PrinterProtocol = PrinterProtocol.ESC_POS

    /**
     * Internal implementation for sending raw data. 
     * To be implemented by platform-specific connectors.
     */
    protected abstract suspend fun sendRawData(data: ByteArray): Boolean

    protected fun configureFlowControl(config: PrinterConfig) {
        chunkSize = config.sendChunkSize.coerceAtLeast(64)
        chunkDelayMs = config.sendChunkDelayMs.coerceAtLeast(0)
        configuredProtocol = config.protocol
    }

    /**
     * Real liveness probe used by auto-reconnect health checks.
     *
     * Sends the protocol-appropriate status inquiry from [PrinterStatusCodecs.probeCommand]
     * (defaulting to ESC/POS `DLE EOT 1`, or TSPL/CPCL/StarPRNT when configured).
     * Subclasses on transports that should not probe may override [livenessProbe] to `null`.
     */
    override suspend fun probeConnection(): Boolean {
        if (!isConnected()) return false
        val probe = livenessProbe
        if (probe == null || probe.isEmpty()) return isConnected()
        return try {
            val sent = sendData(probe)
            if (!sent) return false
            try {
                readData(1, PROBE_READ_TIMEOUT_MS)
            } catch (_: Exception) {
                // No readback support or no response byte; not a failure.
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Bytes written by [probeConnection]; `null`/empty disables the probe. */
    protected open val livenessProbe: ByteArray?
        get() = PrinterStatusCodecs.probeCommand(configuredProtocol)

    /**
     * Public sendData with Mutex protection to prevent interleaving bytes 
     * from concurrent print jobs.
     */
    override suspend fun sendData(data: ByteArray): Boolean = mutex.withLock {
        var success = true
        
        var offset = 0
        while (offset < data.size) {
            val end = (offset + chunkSize).coerceAtMost(data.size)
            val chunk = data.copyOfRange(offset, end)
            
            if (!sendRawData(chunk)) {
                success = false
                break
            }
            
            offset += chunkSize
            // Small pause for the printer's mechanical buffer to breathe
            if (offset < data.size) {
                delay(chunkDelayMs)
            }
        }
        
        return success
    }

    private companion object {
        /** Brief wait for an optional one-byte status response when draining. */
        const val PROBE_READ_TIMEOUT_MS = 150L
    }
}
