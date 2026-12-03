package ngga.ring.printer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.cpcl.printCpcl
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.starprnt.printStarPrnt
import ngga.ring.printer.ui.state.PrinterDiscoveryState
import ngga.ring.printer.ui.theme.ReceiptPaperTheme
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.from
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class UmbrellaEndToEndIntegrationTest {

    @Test
    fun umbrellaWiresCoreEscPosTsplCpclStarPrntAndUiTogether() = runTest {
        val sentPayloads = mutableListOf<Pair<PrinterConfig, ByteArray>>()
        val provider = object : PrinterConnectorProvider {
            override fun create(config: PrinterConfig): PrinterConnector = object : PrinterConnector {
                private var connected = false
                override suspend fun connect(config: PrinterConfig): Boolean {
                    connected = true
                    return true
                }
                override suspend fun sendData(data: ByteArray): Boolean {
                    sentPayloads.add(config to data)
                    return true
                }
                override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
                override suspend fun disconnect() {
                    connected = false
                }
                override fun isConnected(): Boolean = connected
            }

            override fun discovery(
                type: String,
                config: DiscoveryConfig,
                onLog: (String) -> Unit
            ): Flow<List<DiscoveredPrinter>> = flowOf(
                listOf(DiscoveredPrinter(name = "Demo Thermal", address = "192.168.1.50", connectionType = type))
            )
        }

        val printer = KmpPrinter(provider, DefaultPrinterRepository(provider))

        // 1. UI discovery state + theme (:printer:ui + :printer:core)
        val discoveryState = PrinterDiscoveryState(printer, this, PrinterConnection.NETWORK)
        advanceUntilIdle()
        assertEquals(1, discoveryState.devices.size)
        val theme = ReceiptPaperTheme.FreshWhite
        assertTrue(theme.paperColor.alpha > 0f)

        // 2. ESC/POS receipt + preview (:printer:esc_pos + :printer:core)
        val epsonSpec = KmpPrinterCatalog.byProtocol(PrinterProtocol.ESC_POS).first()
        val epsonConfig = epsonSpec.toPrinterConfig(address = "192.168.1.50", connection = PrinterConnection.NETWORK)
        val escStatus = printer.print(epsonConfig) {
            line("UMBRELLA-ESCPOS")
            cut()
        }.toList()
        assertEquals(PrintStatus.Success, escStatus.last())
        val previewBlocks = printer.receiptService.generateTestPreview(epsonConfig)
        val previewResult = PreviewResult.from(
            previewBlocks,
            ESCPosConfig(
                charsPerLine = epsonConfig.characterPerLine,
                paperWidthDots = epsonConfig.paperWidthDots,
                charset = epsonConfig.charsetName
            )
        )
        assertTrue(previewResult.asciiArt.isNotBlank())

        // 3. TSPL label (:printer:esc_pos)
        val tscSpec = KmpPrinterCatalog.byProtocol(PrinterProtocol.TSPL).first()
        val tscConfig = tscSpec.toPrinterConfig(address = "USB0", connection = PrinterConnection.USB)
        val tsplStatus = printer.printLabel(tscConfig, widthMm = 40.0, heightMm = 30.0) {
            text(10, 10, "UMBRELLA-TSPL")
        }.toList()
        assertEquals(PrintStatus.Success, tsplStatus.last())

        // 4. CPCL mobile label (:printer:cpcl)
        val cpclSpec = KmpPrinterCatalog.byProtocol(PrinterProtocol.CPCL).first()
        val cpclConfig = cpclSpec.toPrinterConfig(address = "AA:BB:CC:DD:EE:01", connection = PrinterConnection.BLUETOOTH)
        val cpclStatus = printer.printCpcl(cpclConfig) {
            text(10, 10, "UMBRELLA-CPCL")
        }.toList()
        assertEquals(PrintStatus.Success, cpclStatus.last())

        // 5. StarPRNT receipt (:printer:starprnt)
        val starSpec = KmpPrinterCatalog.byProtocol(PrinterProtocol.STAR_PRNT).first()
        val starConfig = starSpec.toPrinterConfig(address = "192.168.1.60", connection = PrinterConnection.NETWORK)
        val starStatus = printer.printStarPrnt(starConfig) {
            line("UMBRELLA-STAR")
            cut()
        }.toList()
        assertEquals(PrintStatus.Success, starStatus.last())

        assertEquals(4, sentPayloads.size)
        assertTrue(sentPayloads[0].second.decodeToString().contains("UMBRELLA-ESCPOS"))
        assertTrue(sentPayloads[1].second.decodeToString().contains("UMBRELLA-TSPL"))
        assertTrue(sentPayloads[2].second.decodeToString().contains("UMBRELLA-CPCL"))
        assertTrue(sentPayloads[3].second.decodeToString().contains("UMBRELLA-STAR"))
    }
}
