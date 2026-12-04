package ngga.ring.printer.manager

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import ngga.ring.printer.model.PrinterConfig

/**
 * Base implementation of [PrinterConnector] that provides concurrency protection
 * and flow control (chunked sending).
 */
abstract class BasePrinterConnector : PrinterConnector {
    private val mutex = Mutex()
    private var chunkSize: Int = 512
    private var chunkDelayMs: Long = 20

    /**
     * Internal implementation for sending raw data. 
     * To be implemented by platform-specific connectors.
     */
    protected abstract suspend fun sendRawData(data: ByteArray): Boolean

    protected fun configureFlowControl(config: PrinterConfig) {
        chunkSize = config.sendChunkSize.coerceAtLeast(64)
        chunkDelayMs = config.sendChunkDelayMs.coerceAtLeast(0)
    }

    /**
     * Real liveness probe used by auto-reconnect health checks.
     *
     * A zero-length write is a no-op for most transports, so it cannot detect a
     * silently dropped connection. Instead we send an ESC/POS real-time status
     * request (DLE EOT 1), which is harmless to the printed output but forces the
     * underlying transport to perform an actual write. If the link is stale the
     * write fails and this returns `false`.
     *
     * `DLE EOT 1` is ESC/POS-specific. Printers speaking CPCL/TSPL/StarPRNT
     * share this base class; subclasses on non-ESC/POS transports should
     * override [probeConnection] or set [livenessProbe] to `null`/empty, or
     * rely on the [PrinterConnector.probeConnection] default `isConnected()`.
     *
     * After sending, one optional response byte is drained when the transport
     * supports readback so it is not misread by a later status query.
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
    protected open val livenessProbe: ByteArray? get() = LIVENESS_PROBE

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
        /** ESC/POS real-time status request: DLE EOT 1 (printer status). */
        val LIVENESS_PROBE = byteArrayOf(0x10, 0x04, 0x01)

        /** Brief wait for an optional one-byte status response when draining. */
        const val PROBE_READ_TIMEOUT_MS = 150L
    }
}
