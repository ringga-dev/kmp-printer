package ngga.ring.printer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.util.tspl.TsplCommandBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TsplCommandBuilderTest {

    @Test
    fun testBuildBasicLabel() {
        val bytes = TsplCommandBuilder(widthMm = 40.0, heightMm = 30.0)
            .direction(0)
            .text(x = 10, y = 10, content = "PRINTER TEST", font = "3")
            .barcode(x = 10, y = 40, data = "1234567890", type = "128", height = 40)
            .qrcode(x = 200, y = 40, data = "https://github.com/ringga-dev/kmp-printer")
            .print(1, 1)
            .build()

        val text = bytes.decodeToString()
        assertTrue(text.contains("SIZE ${40.0} mm, ${30.0} mm"))
        assertTrue(text.contains("CLS"))
        assertTrue(text.contains("TEXT 10,10,\"3\",0,1,1,\"PRINTER TEST\""))
        assertTrue(text.contains("BARCODE 10,40,\"128\",40,2,0,2,4,\"1234567890\""))
        assertTrue(text.contains("QRCODE 200,40,M,4,A,0,\"https://github.com/ringga-dev/kmp-printer\""))
        assertTrue(text.contains("PRINT 1,1"))
    }

    @Test
    fun testBitmapCommandOrder() {
        val bitmapData = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val bytes = TsplCommandBuilder(widthMm = 40.0, heightMm = 30.0)
            .cls()
            .bitmap(0, 0, 2, 2, 0, bitmapData)
            .print(1, 1)
            .build()

        val header = "BITMAP 0,0,2,2,0,".encodeToByteArray()
        val crlf = "\r\n".encodeToByteArray()

        fun indexOfSequence(source: ByteArray, target: ByteArray): Int {
            if (target.isEmpty()) return 0
            outer@ for (i in 0..source.size - target.size) {
                for (j in target.indices) {
                    if (source[i + j] != target[j]) continue@outer
                }
                return i
            }
            return -1
        }

        val headerIndex = indexOfSequence(bytes, header)
        assertTrue(headerIndex >= 0, "Expected BITMAP header not found in output bytes")

        val payloadStart = headerIndex + header.size
        for (i in bitmapData.indices) {
            assertEquals(bitmapData[i], bytes[payloadStart + i], "Byte at offset $i mismatch")
        }

        val crlfStart = payloadStart + bitmapData.size
        assertEquals(crlf[0], bytes[crlfStart], "CR byte mismatch")
        assertEquals(crlf[1], bytes[crlfStart + 1], "LF byte mismatch")
    }

    @Test
    fun testAutoAppendPrintCommand() {
        val bytes = TsplCommandBuilder(widthMm = 40.0, heightMm = 30.0)
            .cls()
            .text(10, 10, "NO PRINT EXPLICIT")
            .build()

        val text = bytes.decodeToString()
        assertTrue(text.endsWith("PRINT 1,1\r\n"))
    }

    @Test
    fun testExplicitPrintCommandNotOverridden() {
        val bytes = TsplCommandBuilder(widthMm = 40.0, heightMm = 30.0)
            .cls()
            .text(10, 10, "EXPLICIT PRINT")
            .print(3, 2)
            .build()

        val text = bytes.decodeToString()
        assertTrue(text.contains("PRINT 3,2\r\n"))
        assertFalse(text.contains("PRINT 1,1"))
    }

    @Test
    fun kmpPrinterAndSessionPrintLabelEndToEndWithCatalog() = runTest {
        val sent = mutableListOf<ByteArray>()
        val connector = object : PrinterConnector {
            private var connected = false
            override suspend fun connect(config: PrinterConfig): Boolean {
                connected = true
                return true
            }
            override suspend fun sendData(data: ByteArray): Boolean {
                sent.add(data)
                return true
            }
            override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
            override suspend fun disconnect() { connected = false }
            override fun isConnected(): Boolean = connected
        }
        val provider = object : PrinterConnectorProvider {
            override fun create(config: PrinterConfig): PrinterConnector = connector
            override fun discovery(type: String, config: DiscoveryConfig, onLog: (String) -> Unit): Flow<List<DiscoveredPrinter>> =
                flowOf(emptyList())
        }
        val printer = KmpPrinter(provider, DefaultPrinterRepository(provider))
        val tscSpec = TsplSupportedPrinters.findModel("TTP-244").first()
        assertEquals(PrinterProtocol.TSPL, tscSpec.protocol)
        val config = tscSpec.toPrinterConfig(address = "192.168.1.90", connection = PrinterConnection.NETWORK)

        val statuses = printer.printLabel(config, widthMm = 50.0, heightMm = 30.0) {
            text(10, 10, "TSPL-ITEM-01")
        }.toList()
        assertEquals(PrintStatus.Success, statuses.last())
        assertTrue(sent.last().decodeToString().contains("TSPL-ITEM-01"))

        val session = printer.openSession(config)
        val sessionStatuses = session.printLabel(widthMm = 50.0, heightMm = 30.0) {
            text(15, 25, "SESSION-TSPL")
        }.toList()
        assertEquals(PrintStatus.Success, sessionStatuses.last())
        assertTrue(sent.last().decodeToString().contains("SESSION-TSPL"))
    }
}
