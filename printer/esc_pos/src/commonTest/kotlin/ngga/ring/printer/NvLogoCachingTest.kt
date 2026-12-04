package ngga.ring.printer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterConnectorFactory
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.NvImageMode
import ngga.ring.printer.model.NvStorageMode
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterErrorCode
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.session.DefaultPrinterSession
import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.NVGraphicsHelper
import ngga.ring.printer.util.preview.ESCPosVirtualRenderer
import ngga.ring.printer.util.preview.LineType
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class NvLogoCachingTest {

    @Test
    fun legacyFsDefineAndPrintBytesMatchEscPosSpec() {
        val raster = byteArrayOf(0xAA.toByte(), 0x55.toByte()) // 8x2 pixels
        val defineBytes = NVGraphicsHelper.defineNVBitImageFromRaster(raster, width = 8, height = 2)
        // FS q 1 [xL=1 xH=0 yL=2 yH=0] [AA 55]
        assertContentEquals(
            byteArrayOf(0x1C, 0x71, 0x01, 0x01, 0x00, 0x02, 0x00, 0xAA.toByte(), 0x55),
            defineBytes
        )

        val printQuad = NVGraphicsHelper.printNVBitImage(index = 2, mode = NvImageMode.QUADRUPLE.code)
        // FS p 2 3
        assertContentEquals(byteArrayOf(0x1C, 0x70, 0x02, 0x03), printQuad)
    }

    @Test
    fun gsLDefineAndPrintBytesMatchEscPosSpec() {
        val raster = byteArrayOf(0xFF.toByte(), 0x00) // 8x2 pixels
        val (kc1, kc2) = NVGraphicsHelper.keyCodesForSlot(1) // '0', '1' -> 0x30, 0x31
        val defineBytes = NVGraphicsHelper.defineDownloadGraphicsFromRaster(raster, width = 8, height = 2, kc1, kc2)

        // GS ( L pL=12 pH=0 30 43 30 kc1 kc2 b=1 xL=8 xH=0 yL=2 yH=0 [FF 00]
        assertContentEquals(
            byteArrayOf(
                0x1D, 0x28, 0x4C, 0x0C, 0x00,
                0x30, 0x43, 0x30, kc1.toByte(), kc2.toByte(),
                0x01, 0x08, 0x00, 0x02, 0x00,
                0xFF.toByte(), 0x00
            ),
            defineBytes
        )

        val printDoubleW = NVGraphicsHelper.printDownloadGraphicsForSlot(key = 1, mode = NvImageMode.DOUBLE_WIDTH.code)
        // GS ( L 06 00 30 45 kc1 kc2 x=2 y=1
        assertContentEquals(
            byteArrayOf(
                0x1D, 0x28, 0x4C, 0x06, 0x00,
                0x30, 0x45, kc1.toByte(), kc2.toByte(),
                0x02, 0x01
            ),
            printDoubleW
        )
    }

    @Test
    fun commandBuilderPrintsNvLogoInLegacyAndGsLModes() {
        val legacyBytes = ESCPosCommandBuilder()
            .printNvLogo(key = 3, mode = NvImageMode.DOUBLE_HEIGHT, storageMode = NvStorageMode.LEGACY_FS, center = true)
            .build()
        // ESC a 1 | FS p 3 2 | ESC a 0
        assertContentEquals(
            byteArrayOf(0x1B, 0x61, 0x01, 0x1C, 0x70, 0x03, 0x02, 0x1B, 0x61, 0x00),
            legacyBytes
        )

        val (kc1, kc2) = NVGraphicsHelper.keyCodesForSlot(10) // '0', 'A'
        val gsLBytes = ESCPosCommandBuilder()
            .printNvImage(key = 10, mode = NvImageMode.QUADRUPLE, storageMode = NvStorageMode.GS_L, center = false)
            .build()
        assertContentEquals(
            byteArrayOf(
                0x1D, 0x28, 0x4C, 0x06, 0x00,
                0x30, 0x45, kc1.toByte(), kc2.toByte(),
                0x02, 0x02
            ),
            gsLBytes
        )
    }

    @Test
    fun kmpPrinterRegistersAndPrintsCachedNvLogoWithFallbackWhenUnsupported() = runTest {
        val connector = RecordingNvConnector(failNextSend = true)
        val printer = createTestPrinter(connector)
        val config = testConfig(connectAttempts = 1, sendAttempts = 1)
        val raster = byteArrayOf(0xF0.toByte(), 0x0F)

        // NV flash send fails, but fallbackToRaster=true caches the raster and succeeds
        val regStatuses = printer.registerNvLogoRaster(
            config = config,
            key = 1,
            rasterBytes = raster,
            width = 8,
            height = 2,
            storageMode = NvStorageMode.LEGACY_FS,
            fallbackToRaster = true
        ).toList()
        assertEquals(PrintStatus.Success, regStatuses.last())

        // Subsequent print automatically falls back to GS v 0 raster (1D 76 30 00 ...)
        connector.failNextSend = false
        val printStatuses = printer.print(config) {
            printNvLogo(key = 1)
            line("TOKO MAJU")
        }.toList()
        assertEquals(PrintStatus.Success, printStatuses.last())

        val sent = connector.sentPayloads.last()
        assertTrue(containsSubsequence(sent, byteArrayOf(0x1D, 0x76, 0x30, 0x00)), "Expected GS v 0 raster fallback")
        assertFalse(containsSubsequence(sent, byteArrayOf(0x1C, 0x70)), "Should not emit FS p when NV is unsupported")
    }

    @Test
    fun markNvUnsupportedSwitchesPreviouslyRegisteredLogoToRasterFallback() = runTest {
        val connector = RecordingNvConnector()
        val printer = createTestPrinter(connector)
        val config = testConfig()
        val raster = byteArrayOf(0xCC.toByte())

        val reg = printer.registerNvLogoRaster(
            config = config,
            key = 1,
            rasterBytes = raster,
            width = 8,
            height = 1,
            storageMode = NvStorageMode.GS_L
        ).toList()
        assertEquals(PrintStatus.Success, reg.last())

        // First print uses GS ( L
        printer.print(config) { printNvLogo(key = 1) }.toList()
        val firstPayload = connector.sentPayloads.last()
        assertTrue(containsSubsequence(firstPayload, byteArrayOf(0x1D, 0x28, 0x4C, 0x06, 0x00, 0x30, 0x45)))

        // Mark firmware unsupported -> next print falls back to GS v 0 raster
        printer.markNvUnsupported(config)
        printer.print(config) { printNvLogo(key = 1) }.toList()
        val secondPayload = connector.sentPayloads.last()
        assertTrue(containsSubsequence(secondPayload, byteArrayOf(0x1D, 0x76, 0x30, 0x00)))
    }

    @Test
    fun registerNvLogoWithoutFallbackEmitsErrorOnSendFailureOrInvalidImage() = runTest {
        val connector = RecordingNvConnector(failNextSend = true)
        val printer = createTestPrinter(connector)
        val config = testConfig(connectAttempts = 1, sendAttempts = 1)

        val errStatuses = printer.registerNvLogoRaster(
            config = config,
            key = 1,
            rasterBytes = byteArrayOf(0xFF.toByte()),
            width = 8,
            height = 1,
            fallbackToRaster = false
        ).toList()
        assertIs<PrintStatus.Error>(errStatuses.last())

        val decodeErr = printer.registerNvLogo(
            config = config,
            key = 1,
            imageBytes = byteArrayOf(0x01, 0x02, 0x03) // invalid image bytes
        ).toList()
        val lastDecodeStatus = decodeErr.last()
        assertIs<PrintStatus.Error>(lastDecodeStatus)
        assertEquals(PrinterErrorCode.INVALID_CONFIG, lastDecodeStatus.code)
    }

    @Test
    fun sessionRegisterNvLogoAndMarkUnsupportedWorks() = runTest {
        val connector = RecordingNvConnector()
        val session = DefaultPrinterSession(testConfig(), connector)
        val reg = session.registerNvLogoRaster(
            key = 1,
            rasterBytes = byteArrayOf(0xFF.toByte()),
            width = 8,
            height = 1,
            storageMode = NvStorageMode.LEGACY_FS
        ).toList()
        assertEquals(PrintStatus.Success, reg.last())

        session.print { printNvLogo(key = 1) }.toList()
        assertTrue(containsSubsequence(connector.sentPayloads.last(), byteArrayOf(0x1C, 0x70, 0x01, 0x00)))

        session.markNvUnsupported()
        session.print { printNvLogo(key = 1) }.toList()
        assertTrue(containsSubsequence(connector.sentPayloads.last(), byteArrayOf(0x1D, 0x76, 0x30, 0x00)))
    }

    @Test
    fun virtualRendererParsesFsQFsPAndGsLCleanly() {
        val payload = ESCPosCommandBuilder(ESCPosConfig())
            .initialize()
            .registerNvImage(key = 1, rasterBytes = byteArrayOf(0xFF.toByte()), width = 8, height = 1, storageMode = NvStorageMode.LEGACY_FS)
            .printNvLogo(key = 1, storageMode = NvStorageMode.LEGACY_FS)
            .registerNvImage(key = 2, rasterBytes = byteArrayOf(0xAA.toByte()), width = 8, height = 1, storageMode = NvStorageMode.GS_L)
            .printNvLogo(key = 2, storageMode = NvStorageMode.GS_L)
            .line("TOKO")
            .build()

        val lines = ESCPosVirtualRenderer.render(payload)
        val imageLines = lines.filter { it.type == LineType.IMAGE }
        assertEquals(2, imageLines.size)
        assertTrue(imageLines[0].content.contains("NV IMAGE #1"))
        assertTrue(imageLines[1].content.contains("NV GRAPHIC 02"))
        assertTrue(lines.any { it.type == LineType.TEXT && it.content == "TOKO" })
    }

    private fun createTestPrinter(connector: PrinterConnector): KmpPrinter {
        val provider = object : PrinterConnectorProvider {
            override fun create(config: PrinterConfig): PrinterConnector = connector
            override fun discovery(type: String, config: DiscoveryConfig, onLog: (String) -> Unit): Flow<List<DiscoveredPrinter>> =
                flowOf(emptyList())
        }
        return KmpPrinter(PrinterConnectorFactory(), DefaultPrinterRepository(provider))
    }

    private fun testConfig(
        connectAttempts: Int = 1,
        sendAttempts: Int = 1
    ) = PrinterConfig(
        name = "Test NV Printer",
        connection = PrinterConnection.VIRTUAL,
        address = "NV-TEST",
        connectAttempts = connectAttempts,
        sendAttempts = sendAttempts,
        retryDelayMs = 0
    )

    private fun containsSubsequence(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty()) return true
        if (haystack.size < needle.size) return false
        for (i in 0..(haystack.size - needle.size)) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return true
        }
        return false
    }
}

private class RecordingNvConnector(
    var failNextSend: Boolean = false
) : PrinterConnector {
    private var connected = false
    val sentPayloads = mutableListOf<ByteArray>()

    override suspend fun connect(config: PrinterConfig): Boolean {
        connected = true
        return true
    }

    override suspend fun sendData(data: ByteArray): Boolean {
        if (failNextSend) return false
        sentPayloads.add(data)
        return true
    }

    override suspend fun readData(count: Int, timeout: Long): ByteArray? = null

    override suspend fun disconnect() {
        connected = false
    }

    override fun isConnected(): Boolean = connected
}
