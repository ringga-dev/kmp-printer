package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.manager.BasePrinterConnector
import ngga.ring.printer.model.PrinterConfig
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Regression tests for the connection liveness probe used by auto-reconnect.
 *
 * A zero-length write is a no-op for [BasePrinterConnector.sendData], so it can
 * never detect a stale connection. [BasePrinterConnector.probeConnection] must
 * perform a real write instead.
 */
class ConnectionProbeTest {

    private open class FakeConnector(
        private var connected: Boolean = true,
        private val writesSucceed: Boolean = true
    ) : BasePrinterConnector() {
        var writtenBytes: Int = 0
            private set
        var lastWritten: ByteArray = ByteArray(0)
            private set

        fun configureFor(config: PrinterConfig) {
            configureFlowControl(config)
        }

        override suspend fun connect(config: PrinterConfig): Boolean {
            configureFlowControl(config)
            connected = true
            return true
        }

        override suspend fun sendRawData(data: ByteArray): Boolean {
            writtenBytes += data.size
            lastWritten = data.copyOf()
            return writesSucceed && connected
        }

        override suspend fun readData(count: Int, timeout: Long): ByteArray? {
            reads++
            return readResponse
        }

        var reads: Int = 0
            private set
        var readResponse: ByteArray? = null

        override suspend fun disconnect() {
            connected = false
        }

        override fun isConnected(): Boolean = connected
    }

    @Test
    fun `probe performs a real write instead of a zero-length no-op`() = runTest {
        val connector = FakeConnector()

        assertTrue(connector.probeConnection())
        assertTrue(connector.writtenBytes > 0, "Probe must write real bytes to the transport")
    }

    @Test
    fun `probe fails when the underlying transport write fails`() = runTest {
        val connector = FakeConnector(writesSucceed = false)

        assertFalse(connector.probeConnection())
    }

    @Test
    fun `probe fails without writing when connector reports disconnected`() = runTest {
        val connector = FakeConnector(connected = false)

        assertFalse(connector.probeConnection())
        assertEquals(0, connector.writtenBytes)
    }

    @Test
    fun `probe drains one optional response byte when readback is supported`() = runTest {
        val connector = FakeConnector().apply { readResponse = byteArrayOf(0x12) }

        assertTrue(connector.probeConnection())
        assertEquals(1, connector.reads)
    }

    @Test
    fun `probe succeeds even when readback is unsupported`() = runTest {
        val connector = FakeConnector() // readResponse null

        assertTrue(connector.probeConnection())
        assertEquals(1, connector.reads)
    }

    @Test
    fun `liveness probe can be disabled per transport`() = runTest {
        val connector = object : FakeConnector() {
            override val livenessProbe: ByteArray? = null
        }

        assertTrue(connector.probeConnection())
        assertEquals(0, connector.writtenBytes, "A null/empty livenessProbe disables the write")
        assertEquals(0, connector.reads)
    }

    @Test
    fun `probe uses protocol-appropriate bytes for TSPL, CPCL, and StarPRNT`() = runTest {
        val connector = FakeConnector()

        connector.configureFor(PrinterConfig("TSPL", "USB", protocol = PrinterProtocol.TSPL))
        assertTrue(connector.probeConnection())
        assertContentEquals(byteArrayOf(0x1B, 0x21, 0x3F), connector.lastWritten)

        connector.configureFor(PrinterConfig("CPCL", "BLUETOOTH", protocol = PrinterProtocol.CPCL))
        assertTrue(connector.probeConnection())
        assertContentEquals(byteArrayOf(0x1B, 0x68), connector.lastWritten)

        connector.configureFor(PrinterConfig("Star", "NETWORK", protocol = PrinterProtocol.STAR_PRNT))
        assertTrue(connector.probeConnection())
        assertContentEquals(byteArrayOf(0x1B, 0x06, 0x01), connector.lastWritten)
    }
}
