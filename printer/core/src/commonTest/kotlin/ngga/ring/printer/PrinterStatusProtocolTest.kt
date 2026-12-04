package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.manager.CpclStatusCodec
import ngga.ring.printer.manager.EscPosStatusCodec
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterProtocol
import ngga.ring.printer.manager.PrinterStatusMonitor
import ngga.ring.printer.manager.StarPrntStatusCodec
import ngga.ring.printer.manager.TsplStatusCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrinterStatusProtocolTest {

    private class FakeStatusConnector(private val replies: ArrayDeque<ByteArray>) : PrinterConnector {
        val sent = mutableListOf<ByteArray>()
        override suspend fun connect(config: ngga.ring.printer.model.PrinterConfig) = true
        override suspend fun sendData(data: ByteArray): Boolean {
            sent.add(data)
            return true
        }
        override suspend fun readData(count: Int, timeout: Long): ByteArray? =
            if (replies.isEmpty()) null else replies.removeFirst()
        override suspend fun disconnect() = Unit
        override fun isConnected() = true
    }

    @Test
    fun tsplCodecParsesHeadOpenAndPaperOut() {
        val paperOut = TsplStatusCodec.parseByte(0x04.toByte())
        assertTrue(paperOut.isPaperOut)
        assertFalse(paperOut.isOnline)

        val ready = TsplStatusCodec.parseByte(0x00.toByte())
        assertTrue(ready.isOnline)
        assertFalse(ready.isError)
    }

    @Test
    fun cpclCodecParsesCompactAndAsciiResponses() {
        val headOpen = CpclStatusCodec.parseResponse(byteArrayOf(0x04))
        assertTrue(headOpen.isCoverOpen)
        assertFalse(headOpen.isOnline)

        val asciiPaperOut = CpclStatusCodec.parseResponse("Paper Out".encodeToByteArray())
        assertTrue(asciiPaperOut.isPaperOut)
        assertFalse(asciiPaperOut.isOnline)
    }

    @Test
    fun starPrntCodecParsesAsbResponse() {
        val asb = byteArrayOf(0x23, 0x00, 0x28, 0x08, 0x00, 0x08, 0x00, 0x00, 0x00)
        val status = StarPrntStatusCodec.parseAsb(asb)
        assertFalse(status.isOnline)
        assertTrue(status.isCoverOpen)
        assertTrue(status.isPaperOut)
        assertTrue(status.isError)
    }

    @Test
    fun monitorDispatchesTsplQueryAndDecodesResponse() = runTest {
        val connector = FakeStatusConnector(ArrayDeque(listOf(byteArrayOf(0x01))))
        val monitor = PrinterStatusMonitor()
        val status = monitor.queryStatus(connector, PrinterProtocol.TSPL)
        assertEquals(listOf<Byte>(0x1B, 0x21, 0x3F), connector.sent.single().toList())
        assertTrue(status.isCoverOpen)
        assertFalse(status.isOnline)
    }

    @Test
    fun escPosCodecParsesFourByteResponse() {
        val status = EscPosStatusCodec.parseBytes(listOf(0x12, 0x16, 0x12, 0x72))
        assertTrue(status.isOnline)
        assertTrue(status.isCoverOpen)
        assertTrue(status.isPaperOut)
    }
}
