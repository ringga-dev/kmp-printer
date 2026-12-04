package ngga.ring.printer.starprnt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.util.escpos.ESCPosConfig
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StarPrntCommandBuilderTest {

    @Test
    fun emitsStarLineModeStylingAndCutBytes() {
        val bytes = StarPrntCommandBuilder()
            .initialize()
            .alignCenter()
            .bold(true)
            .textSize(width = 2, height = 2)
            .line("CAFE STAR")
            .bold(false)
            .textSize(1, 1)
            .alignLeft()
            .cut(full = true)
            .build()

        // Starts with ESC @, ESC GS a 1, ESC E, ESC i 1 1
        assertEquals(0x1B.toByte(), bytes[0])
        assertEquals(0x40.toByte(), bytes[1])
        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x1D, 0x61, 0x01)))
        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x45)))
        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x69, 0x01, 0x01)))
        // Ends with ESC d 2
        assertEquals(0x1B.toByte(), bytes[bytes.size - 3])
        assertEquals(0x64.toByte(), bytes[bytes.size - 2])
        assertEquals(0x02.toByte(), bytes[bytes.size - 1])
    }

    @Test
    fun emitsStarBarcodeQrRasterAndDrawerBytes() {
        val bytes = StarPrntCommandBuilder()
            .barcode("123456", type = StarPrntBarcode.CODE128, heightDots = 64)
            .qrCode("https://star.example", cellSize = 4)
            .image(byteArrayOf(0xFF.toByte(), 0x80.toByte()), width = 8, height = 2, center = false)
            .openCashDrawer(pin = 0)
            .build()

        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x62, 0x06, 0x02, 0x02, 0x40)))
        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x1D, 0x79, 0x50)))
        // Raster enter/exit: ESC * r A ... ESC * r B
        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x2A, 0x72, 0x41)))
        assertTrue(containsSubsequence(bytes, byteArrayOf(0x1B, 0x2A, 0x72, 0x42)))
        assertEquals(0x07.toByte(), bytes.last())
    }

    @Test
    fun kmpPrinterAndSessionPrintStarPrntExtensionsWork() = runTest {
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
        val config = PrinterConfig(name = "Star TSP100", connection = PrinterConnection.VIRTUAL)

        val statuses = printer.printStarPrnt(config) {
            line("STAR-01")
            cut()
        }.toList()
        assertEquals(PrintStatus.Success, statuses.last())
        assertTrue(containsSubsequence(sent.last(), "STAR-01".encodeToByteArray()))

        val session = printer.openSession(config)
        val sessionStatuses = session.printStarPrnt {
            line("SESSION-STAR")
        }.toList()
        assertEquals(PrintStatus.Success, sessionStatuses.last())
        assertTrue(containsSubsequence(sent.last(), "SESSION-STAR".encodeToByteArray()))
    }

    @Test
    fun starPrntCatalogContainsStarMicronicsModels() {
        val brands = StarPrntSupportedPrinters.brands()
        assertContentEquals(listOf("Star Micronics"), brands)
        assertTrue(StarPrntSupportedPrinters.supportedPrinters.all { it.protocol == PrinterProtocol.STAR_PRNT })
        assertTrue(StarPrntSupportedPrinters.findModel("mPOP").isNotEmpty())
        assertTrue(StarPrntSupportedPrinters.findModel("TSP100").isNotEmpty())
    }

    @Test
    fun grayscaleDitheringAndPosHelpersWorkEndToEnd() = runTest {
        val grayscale = intArrayOf(
            0, 255, 0, 255, 0, 255, 0, 255,
            255, 0, 255, 0, 255, 0, 255, 0
        )
        val payload = StarPrntCommandBuilder()
            .initialize()
            .underline(true)
            .invert(true)
            .segmentedLine("TOTAL", "Rp 50.000")
            .divider('=')
            .invert(false)
            .underline(false)
            .image(grayscale = grayscale, width = 8, height = 2)
            .beep(count = 1, duration = 2)
            .build()

        assertTrue(containsSubsequence(payload, "TOTAL".encodeToByteArray()))
        assertTrue(containsSubsequence(payload, "Rp 50.000".encodeToByteArray()))
        assertTrue(containsSubsequence(payload, byteArrayOf(0x1B, 0x2A, 0x72, 0x41)))
        assertTrue(containsSubsequence(payload, byteArrayOf(0x1B, 0x1D, 0x07, 0x01, 0x02, 0x01)))

        val sent = mutableListOf<ByteArray>()
        val connector = object : PrinterConnector {
            private var connected = false
            override suspend fun connect(config: PrinterConfig): Boolean { connected = true; return true }
            override suspend fun sendData(data: ByteArray): Boolean { sent.add(data); return true }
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
        val tspSpec = StarPrntSupportedPrinters.findModel("TSP100III").first()
        val statuses = printer.printStarPrnt(tspSpec.toPrinterConfig(address = "192.168.1.77")) {
            line("CATALOG-STAR")
            cut(full = false)
        }.toList()
        assertEquals(PrintStatus.Success, statuses.last())
        assertTrue(containsSubsequence(sent.last(), "CATALOG-STAR".encodeToByteArray()))
    }

    @Test
    fun barcodeAndQrUseConfiguredCharset() {
        val bytes = StarPrntCommandBuilder(ESCPosConfig(charset = "GBK"))
            .barcode("中", center = false)
            .qrCode("中", center = false)
            .build()

        // GBK encodes '中' as D6 D0; UTF-8 would be E4 B8 AD.
        val gbk = byteArrayOf(0xD6.toByte(), 0xD0.toByte())
        val utf8 = byteArrayOf(0xE4.toByte(), 0xB8.toByte(), 0xAD.toByte())

        assertTrue(countOccurrences(bytes, gbk) >= 2, "Barcode and QR payload must use the configured GBK charset")
        assertEquals(0, countOccurrences(bytes, utf8), "No payload should leak UTF-8 when GBK is configured")
    }

    private fun countOccurrences(source: ByteArray, target: ByteArray): Int {
        if (target.isEmpty() || source.size < target.size) return 0
        var count = 0
        for (i in 0..(source.size - target.size)) {
            if ((target.indices).all { j -> source[i + j] == target[j] }) count++
        }
        return count
    }

    private fun containsSubsequence(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty()) return true
        if (haystack.size < needle.size) return false
        for (i in 0..(haystack.size - needle.size)) {
            if ((0 until needle.size).all { j -> haystack[i + j] == needle[j] }) return true
        }
        return false
    }
}
