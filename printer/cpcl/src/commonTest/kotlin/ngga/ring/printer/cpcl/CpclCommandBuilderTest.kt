package ngga.ring.printer.cpcl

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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CpclCommandBuilderTest {

    @Test
    fun buildsValidCpclWaybillCommandsAndAutoCommitsPrint() {
        val bytes = CpclCommandBuilder(heightDots = 600, copies = 1)
            .text(x = 30, y = 30, font = 7, size = 1, data = "J&T EXPRESS - EXP-99210")
            .line(x0 = 30, y0 = 70, x1 = 540, y1 = 70, width = 3)
            .barcode(x = 30, y = 90, type = CpclBarcode.CODE128, height = 80, data = "JT99210398210")
            .box(x0 = 30, y0 = 200, x1 = 540, y1 = 450, width = 2)
            .qrCode(x = 380, y = 220, data = "https://track.example/JT99210398210", size = 5)
            .build()

        val text = bytes.decodeToString()
        assertTrue(text.startsWith("! 0 200 200 600 1\r\n"))
        assertTrue(text.contains("TEXT 7 1 30 30 J&T EXPRESS - EXP-99210\r\n"))
        assertTrue(text.contains("LINE 30 70 540 70 3\r\n"))
        assertTrue(text.contains("BARCODE 128 2 1 80 30 90 JT99210398210\r\n"))
        assertTrue(text.contains("BOX 30 200 540 450 2\r\n"))
        assertTrue(text.contains("BARCODE QR 380 220 M 2 U 5\r\nMA,https://track.example/JT99210398210\r\nENDQR\r\n"))
        assertTrue(text.endsWith("PRINT\r\n"))
    }

    @Test
    fun buildsExpandedGraphicsCommandForBitonalImage() {
        val bytes = CpclCommandBuilder(heightDots = 200)
            .image(rasterBytes = byteArrayOf(0xAA.toByte(), 0x55), width = 8, height = 2, x = 10, y = 20)
            .print()
            .build()

        val text = bytes.decodeToString()
        assertTrue(text.contains("EG 1 2 10 20 AA55\r\n"))
        // Should not duplicate PRINT when already called explicitly
        assertEquals(1, Regex("PRINT\r\n").findAll(text).count())
    }

    @Test
    fun kmpPrinterAndSessionPrintCpclExtensionsWork() = runTest {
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
        val config = PrinterConfig(name = "Zebra ZQ520", connection = PrinterConnection.VIRTUAL)

        val statuses = printer.printCpcl(config, heightDots = 400) {
            text(20, 20, "RESI-001")
        }.toList()
        assertEquals(PrintStatus.Success, statuses.last())
        assertTrue(sent.last().decodeToString().contains("RESI-001"))

        val session = printer.openSession(config)
        val sessionStatuses = session.printCpcl(heightDots = 300) {
            text(10, 10, "SESSION-CPCL")
        }.toList()
        assertEquals(PrintStatus.Success, sessionStatuses.last())
        assertTrue(sent.last().decodeToString().contains("SESSION-CPCL"))
    }

    @Test
    fun cpclCatalogContainsMobileLabelBrands() {
        val brands = CpclSupportedPrinters.brands()
        assertTrue(brands.contains("Zebra"))
        assertTrue(brands.contains("Bixolon"))
        assertTrue(brands.contains("HPRT"))
        assertTrue(CpclSupportedPrinters.supportedPrinters.all { it.protocol == PrinterProtocol.CPCL })
        assertTrue(CpclSupportedPrinters.findModel("ZQ520").isNotEmpty())
    }

    @Test
    fun grayscaleDitheringAndFormattingCommandsEmitValidCpcl() = runTest {
        val grayscale = intArrayOf(
            0, 255, 0, 255, 0, 255, 0, 255,
            255, 0, 255, 0, 255, 0, 255, 0
        )
        val payload = CpclCommandBuilder(heightDots = 300)
            .pageWidth(576)
            .alignCenter(576)
            .setMag(2, 2)
            .setBold(1)
            .text(x = 0, y = 10, data = "PARCEL")
            .image(grayscale = grayscale, width = 8, height = 2, x = 20, y = 60)
            .form()
            .build()

        val text = payload.decodeToString()
        assertTrue(text.contains("PAGE-WIDTH 576\r\n"))
        assertTrue(text.contains("CENTER 576\r\n"))
        assertTrue(text.contains("SETMAG 2 2\r\n"))
        assertTrue(text.contains("SETBOLD 1\r\n"))
        assertTrue(text.contains("EG 1 2 20 60 "))
        assertTrue(text.contains("FORM\r\n"))
        assertTrue(text.endsWith("PRINT\r\n"))

        // Dispatch using catalog-resolved PrinterConfig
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
        val zq520 = CpclSupportedPrinters.findModel("ZQ520").first()
        val statuses = printer.printCpcl(zq520.toPrinterConfig(address = "AA:BB:CC:DD:EE:FF")) {
            text(10, 10, "CATALOG-CPCL")
        }.toList()
        assertEquals(PrintStatus.Success, statuses.last())
        assertTrue(sent.last().decodeToString().contains("CATALOG-CPCL"))
    }
}
