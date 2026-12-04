package ngga.ring.printer.util

import kotlinx.coroutines.delay
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.model.PrinterConfig

/**
 * Shared retry/backoff execution helpers used by both [DefaultPrinterRepository]
 * and [DefaultPrinterSession] so connection and dispatch retries behave identically.
 */
internal object RetryExecutor {

    suspend fun retryConnect(
        connector: PrinterConnector,
        config: PrinterConfig,
        tag: String
    ): Boolean {
        val attempts = config.connectAttempts.coerceAtLeast(1)
        repeat(attempts) { index ->
            if (connector.connect(config)) return true
            if (index < attempts - 1) {
                val backoffMs = ReconnectPolicy.calculateDelay(
                    attempt = index,
                    baseDelayMs = config.retryDelayMs.coerceAtLeast(0),
                    multiplier = config.backoffMultiplier.coerceAtLeast(1.0),
                    maxDelayMs = config.maxBackoffMs.coerceAtLeast(0),
                    jitterMs = config.backoffJitterMs.coerceAtLeast(0)
                )
                PrinterLogger.debug(tag, "Connect retry ${index + 1}/$attempts — waiting ${backoffMs}ms")
                if (backoffMs > 0) delay(backoffMs)
            }
        }
        return false
    }

    suspend fun retrySend(
        connector: PrinterConnector,
        config: PrinterConfig,
        data: ByteArray,
        tag: String
    ): Boolean {
        val attempts = config.sendAttempts.coerceAtLeast(1)
        repeat(attempts) { index ->
            if (connector.sendData(data)) return true
            if (config.reconnectOnSendFailure) {
                connector.disconnect()
                if (!retryConnect(connector, config, tag)) return false
            }
            if (index < attempts - 1) {
                val backoffMs = ReconnectPolicy.calculateDelay(
                    attempt = index,
                    baseDelayMs = config.retryDelayMs.coerceAtLeast(0),
                    multiplier = config.backoffMultiplier.coerceAtLeast(1.0),
                    maxDelayMs = config.maxBackoffMs.coerceAtLeast(0),
                    jitterMs = config.backoffJitterMs.coerceAtLeast(0)
                )
                if (backoffMs > 0) delay(backoffMs)
            }
        }
        return false
    }
}
