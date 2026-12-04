package ngga.ring.printer

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.session.DefaultPrinterSession
import ngga.ring.printer.session.InMemoryPrintJobStore
import ngga.ring.printer.session.PrintJobFrameCodec
import ngga.ring.printer.session.QueuedPrintJob
import ngga.ring.printer.util.RetryExecutor
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrintJobStoreAndRetryTest {

    private class FlakyConnector(
        private val failConnects: Int = 0,
        private val failSends: Int = 0
    ) : PrinterConnector {
        var connectCalls = 0
        var sendCalls = 0
        var connected = false
        val sentPayloads = mutableListOf<ByteArray>()

        override suspend fun connect(config: PrinterConfig): Boolean {
            connectCalls++
            if (connectCalls <= failConnects) return false
            connected = true
            return true
        }

        override suspend fun sendData(data: ByteArray): Boolean {
            sendCalls++
            if (sendCalls <= failSends) return false
            sentPayloads.add(data)
            return true
        }

        override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
        override suspend fun disconnect() {
            connected = false
        }
        override fun isConnected() = connected
    }

    @Test
    fun frameCodecRoundTripsJobAndRejectsCorruptInput() {
        val original = QueuedPrintJob(
            id = "job_0001",
            payload = byteArrayOf(0x1B, 0x40, 0x41, 0x42, 0x0A),
            createdAtEpochMs = 1796309282609L,
            attemptCount = 2
        )
        val encoded = PrintJobFrameCodec.encode(original)
        val decoded = assertNotNull(PrintJobFrameCodec.decode(encoded))

        assertEquals(original, decoded)
        assertContentEquals(original.payload, decoded.payload)
        assertNull(PrintJobFrameCodec.decode(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun retryExecutorRetriesConnectAndSendWithConfiguredAttempts() = runTest {
        val connector = FlakyConnector(failConnects = 2, failSends = 1)
        val config = PrinterConfig(
            name = "Flaky",
            connectionType = "NETWORK",
            address = "127.0.0.1",
            connectAttempts = 3,
            sendAttempts = 2,
            retryDelayMs = 1L,
            backoffJitterMs = 0L,
            reconnectOnSendFailure = false
        )

        assertTrue(RetryExecutor.retryConnect(connector, config, "Test"))
        assertEquals(3, connector.connectCalls)
        assertTrue(RetryExecutor.retrySend(connector, config, byteArrayOf(0x41), "Test"))
        assertEquals(2, connector.sendCalls)
    }

    @Test
    fun sharedJobStoreFlushesPendingJobsAcrossSessionRecreations() = runTest {
        val store = InMemoryPrintJobStore()
        val config = PrinterConfig(
            name = "POS",
            connectionType = "VIRTUAL",
            reconnectOnDrop = true,
            retryDelayMs = 1L,
            backoffJitterMs = 0L
        )

        // First session goes offline with auto-reconnect enabled and queues a job.
        val firstConnector = FlakyConnector(failConnects = 10)
        val firstSession = DefaultPrinterSession(config, firstConnector, jobStore = store)
        firstSession.startAutoReconnect()
        val statuses = firstSession.printRaw(byteArrayOf(0x1B, 0x40, 0x31)).toList()
        assertEquals(listOf(PrintStatus.Processing), statuses)
        assertEquals(1, store.count())
        firstSession.dispose()

        // Second session (simulating app restart) connects and drains the shared store.
        val secondConnector = FlakyConnector()
        val secondSession = DefaultPrinterSession(config, secondConnector, jobStore = store)
        assertTrue(secondSession.connect())
        assertEquals(0, store.count())
        assertEquals(1, secondConnector.sentPayloads.size)
        assertContentEquals(byteArrayOf(0x1B, 0x40, 0x31), secondConnector.sentPayloads.single())
        secondSession.dispose()
    }
}
