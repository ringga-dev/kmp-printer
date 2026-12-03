package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.manager.PrinterConnectorFactory
import ngga.ring.printer.manager.UnsupportedWasmConnector
import ngga.ring.printer.manager.VirtualPrinterConnector
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterConnectionType
import ngga.ring.printer.model.PrinterProfile
import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.getPlatformRenderer
import ngga.ring.printer.util.platform.ESCPosImageHelper
import ngga.ring.printer.util.preview.ESCPosVirtualRenderer
import ngga.ring.printer.util.preview.LineType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WasmPrinterFactoryTest {

    private val factory = PrinterConnectorFactory()

    private fun config(type: String) = PrinterConfig(
        name = "Wasm Printer",
        connectionType = type,
        address = "127.0.0.1",
        port = 9100
    )

    @Test
    fun virtualMapsToVirtualPrinterConnector() {
        assertTrue(factory.create(config(PrinterConnectionType.VIRTUAL)) is VirtualPrinterConnector)
    }

    @Test
    fun hardwareTransportsFailCleanlyWithoutThrowing() = runTest {
        for (type in listOf(
            PrinterConnectionType.USB,
            PrinterConnectionType.SERIAL,
            PrinterConnectionType.BLUETOOTH,
            PrinterConnectionType.BLUETOOTH_LE,
            PrinterConnectionType.NETWORK
        )) {
            val connector = factory.create(config(type))
            assertTrue(connector is UnsupportedWasmConnector, "Expected UnsupportedWasmConnector for $type")
            assertFalse(connector.isConnected())
            assertFalse(connector.connect(config(type)))
            assertFalse(connector.sendData(byteArrayOf(0x1B, 0x40)))
            assertNull(connector.readData(4, timeout = 50))
            connector.disconnect()
        }
    }

    @Test
    fun commonCommandBuilderAndVirtualPreviewWorkOnWasm() {
        val deviceConfig = PrinterConfig(
            name = "POS Receipt",
            connection = PrinterConnection.VIRTUAL,
            profile = PrinterProfile.MM80
        )
        val payload = ESCPosCommandBuilder.fromPrinterConfig(deviceConfig)
            .initialize()
            .alignCenter()
            .bold(true)
            .line("TOKO WASM")
            .bold(false)
            .cut()
            .build()

        val rendered = ESCPosVirtualRenderer.render(payload)
        assertTrue(rendered.any { it.type == LineType.TEXT && it.content.contains("TOKO WASM") })
        assertTrue(rendered.any { it.type == LineType.CUT })
    }

    @Test
    fun unsupportedDocumentAndImageDecodeReturnSafeFallbacks() = runTest {
        val renderer = getPlatformRenderer()
        assertEquals(0, renderer.pdfPageCount(byteArrayOf(1, 2, 3)))
        assertNull(renderer.renderPdfPage(byteArrayOf(1, 2, 3), 0, 384))
        assertNull(renderer.renderSvg("<svg/>", 384))
        assertNull(ESCPosImageHelper.decodeImageBytes(byteArrayOf(1, 2, 3), 384))
    }
}
