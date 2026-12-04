package ngga.ring.printer.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterStatusMonitor
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterErrorCode
import ngga.ring.printer.model.PrinterStatus
import ngga.ring.printer.util.ConnectionState
import ngga.ring.printer.util.PrinterLogger
import ngga.ring.printer.util.ReconnectPolicy
import ngga.ring.printer.util.RetryExecutor
import kotlin.jvm.JvmOverloads

/**
 * Thread-safe default implementation of [PrinterSession] with exponential backoff retry,
 * auto-reconnect monitoring, and pluggable [PrintJobStore] offline print queue.
 */
class DefaultPrinterSession @JvmOverloads constructor(
    override val config: PrinterConfig,
    private val connector: PrinterConnector,
    private val statusMonitor: PrinterStatusMonitor = PrinterStatusMonitor(),
    private val jobStore: PrintJobStore = InMemoryPrintJobStore()
) : PrinterSession {

    private val mutex = Mutex()
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    override val isConnected: Boolean
        get() = connector.isConnected()

    override val sessionExtensions: MutableMap<String, Any> = mutableMapOf()

    private val scope = CoroutineScope(SupervisorJob())
    private var reconnectAttempt = 0
    private var healthCheckJob: kotlinx.coroutines.Job? = null
    private var isAutoReconnectEnabled = false
    private var jobSequence = 0L

    override suspend fun connect(): Boolean = mutex.withLock {
        if (connector.isConnected()) return true
        _connectionState.value = ConnectionState.Connecting
        val ok = RetryExecutor.retryConnect(connector, config, TAG)
        if (ok) {
            reconnectAttempt = 0
            _connectionState.value = ConnectionState.Connected(config.name, config.address)
            startAutoReconnect()
            flushPendingQueue()
        } else {
            _connectionState.value = ConnectionState.Error("Failed to connect to ${config.name}")
        }
        return ok
    }

    override suspend fun sendData(data: ByteArray): Boolean = mutex.withLock {
        if (!connector.isConnected() && !RetryExecutor.retryConnect(connector, config, TAG)) {
            return false
        }
        return RetryExecutor.retrySend(connector, config, data, TAG)
    }

    override fun printRaw(data: ByteArray): Flow<PrintStatus> = flow {
        var queued = false

        mutex.withLock {
            try {
                if (!connector.isConnected()) {
                    if (config.reconnectOnDrop && isAutoReconnectEnabled) {
                        PrinterLogger.info(TAG, "Printer offline — queueing print job (${data.size} bytes)")
                        enqueueJob(data)
                        queued = true
                        return@withLock
                    }

                    emit(PrintStatus.Connecting)
                    _connectionState.value = ConnectionState.Connecting

                    if (!RetryExecutor.retryConnect(connector, config, TAG)) {
                        val message = "Failed to connect to ${config.connectionType} printer (${config.address ?: config.name})"
                        _connectionState.value = ConnectionState.Error(message)
                        emit(PrintStatus.Error(message, PrinterErrorCode.CONNECTION_FAILED))
                        return@withLock
                    }
                }

                _connectionState.value = ConnectionState.Connected(config.name, config.address)
                emit(PrintStatus.Sending)

                if (RetryExecutor.retrySend(connector, config, data, TAG)) {
                    emit(PrintStatus.Success)
                } else {
                    val message = "Failed to send data after ${config.sendAttempts.coerceAtLeast(1)} attempt(s)"
                    _connectionState.value = ConnectionState.Error(message)
                    emit(PrintStatus.Error(message, PrinterErrorCode.SEND_FAILED))
                }
            } catch (e: Exception) {
                val message = e.message ?: "Unknown print error"
                _connectionState.value = ConnectionState.Error(message)
                emit(PrintStatus.Error(message, PrinterErrorCode.UNKNOWN, e::class.simpleName))
            }
        }

        if (queued) {
            emit(PrintStatus.Processing)
        }
    }

    override suspend fun queryStatus(protocol: PrinterProtocol): PrinterStatus = mutex.withLock {
        if (!connector.isConnected()) return PrinterStatus(isOnline = false)
        return statusMonitor.queryStatus(connector, protocol)
    }

    override fun monitorStatus(intervalMs: Long, protocol: PrinterProtocol): Flow<PrinterStatus> = flow {
        if (!connector.isConnected()) {
            emit(PrinterStatus(isOnline = false))
            return@flow
        }
        statusMonitor.monitor(connector, intervalMs, protocol).collect {
            emit(it)
        }
    }

    override suspend fun disconnect(): Unit = mutex.withLock {
        stopAutoReconnect()
        connector.disconnect()
        _connectionState.value = ConnectionState.Disconnected
    }

    fun startAutoReconnect() {
        if (!config.reconnectOnDrop) return
        isAutoReconnectEnabled = true
        reconnectAttempt = 0
        healthCheckJob?.cancel()
        healthCheckJob = scope.launch {
            while (isActive) {
                delay(config.healthCheckIntervalMs.coerceAtLeast(1000))
                checkHealthAndReconnect()
            }
        }
    }

    fun stopAutoReconnect() {
        isAutoReconnectEnabled = false
        healthCheckJob?.cancel()
        healthCheckJob = null
    }

    suspend fun pendingJobCount(): Int = jobStore.count()

    suspend fun pendingJobs(): List<QueuedPrintJob> = jobStore.peekAll()

    suspend fun clearPendingQueue() {
        jobStore.clear()
    }

    private suspend fun enqueueJob(data: ByteArray) {
        val seq = ++jobSequence
        val id = "job_${seq.toString().padStart(8, '0')}_${data.size}"
        jobStore.enqueue(QueuedPrintJob(id = id, payload = data))
    }

    private suspend fun checkHealthAndReconnect() {
        if (!isAutoReconnectEnabled) return
        if (connector.isConnected()) {
            val alive = mutex.withLock {
                try {
                    connector.probeConnection()
                } catch (_: Exception) {
                    false
                }
            }
            if (alive) {
                reconnectAttempt = 0
                return
            }
        }

        PrinterLogger.warn(TAG, "Health check failed — attempting reconnect (attempt ${reconnectAttempt + 1})")
        _connectionState.value = ConnectionState.Connecting

        val reconnected = mutex.withLock {
            if (RetryExecutor.retryConnect(connector, config, TAG)) {
                reconnectAttempt = 0
                _connectionState.value = ConnectionState.Connected(config.name, config.address)
                flushPendingQueue()
                true
            } else {
                false
            }
        }

        if (!reconnected) {
            reconnectAttempt++
            val backoff = ReconnectPolicy.calculateDelay(
                attempt = reconnectAttempt,
                baseDelayMs = config.retryDelayMs,
                multiplier = config.backoffMultiplier,
                maxDelayMs = config.maxBackoffMs,
                jitterMs = config.backoffJitterMs
            )
            PrinterLogger.warn(TAG, "Auto-reconnect failed — next attempt in ${backoff}ms")
            _connectionState.value = ConnectionState.Error("Reconnect failed, retrying in ${backoff}ms")
            delay(backoff)
        }
    }

    private suspend fun flushPendingQueue() {
        val jobs = jobStore.peekAll()
        if (jobs.isEmpty()) return

        PrinterLogger.info(TAG, "Flushing ${jobs.size} queued print job(s)")
        for (job in jobs) {
            val success = RetryExecutor.retrySend(connector, config, job.payload, TAG)
            if (success) {
                jobStore.remove(job.id)
            } else {
                jobStore.enqueue(job.copy(attemptCount = job.attemptCount + 1))
                break
            }
        }
    }

    fun dispose() {
        stopAutoReconnect()
        scope.cancel()
    }

    private companion object {
        const val TAG = "Session"
    }
}
