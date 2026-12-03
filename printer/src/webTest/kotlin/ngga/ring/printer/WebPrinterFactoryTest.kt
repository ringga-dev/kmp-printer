package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.manager.PrinterConnectorFactory
import ngga.ring.printer.manager.WebBluetoothConnector
import ngga.ring.printer.manager.WebSerialConnector
import ngga.ring.printer.manager.WebUsbConnector
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType
import ngga.ring.printer.util.escpos.getPlatformRenderer
import ngga.ring.printer.util.platform.ESCPosImageHelper
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Shared browser factory, connector, and DOM image decoding tests.
 * Runs on both `jsBrowserTest` and `wasmJsBrowserTest` in headless Chrome.
 */
class WebPrinterFactoryTest {

    private val factory = PrinterConnectorFactory()

    private fun config(type: String) = PrinterConfig(
        name = "Web Printer",
        connectionType = type,
        address = "127.0.0.1",
        port = 9100,
    )

    @Test
    fun bluetoothMapsToWebBluetoothConnector() {
        assertTrue(
            factory.create(config(PrinterConnectionType.BLUETOOTH)) is WebBluetoothConnector,
        )
        assertTrue(
            factory.create(config(PrinterConnectionType.BLUETOOTH_LE)) is WebBluetoothConnector,
            "BLE must share the Web Bluetooth transport",
        )
    }

    @Test
    fun usbMapsToWebUsbConnector() {
        assertTrue(factory.create(config(PrinterConnectionType.USB)) is WebUsbConnector)
    }

    @Test
    fun serialMapsToWebSerialConnector() {
        assertTrue(factory.create(config(PrinterConnectionType.SERIAL)) is WebSerialConnector)
    }

    @Test
    fun virtualTransportDoesNotMapToAWebConnector() {
        assertFalse(factory.create(config(PrinterConnectionType.VIRTUAL)) is WebUsbConnector)
    }

    @Test
    fun networkIsUnsupportedAndReportsFailureNotCrash() = runTest {
        val connector = factory.create(config(PrinterConnectionType.NETWORK))

        assertFalse(connector.isConnected())
        assertFalse(connector.sendData(byteArrayOf(0x1B)))
        assertNull(connector.readData(4, timeout = 50))
        connector.disconnect()
    }

    @Test
    fun serialConnectorFailsFastBeforeAPortIsChosen() = runTest {
        val connector = WebSerialConnector()

        assertFalse(connector.isConnected())
        assertFalse(connector.sendData(byteArrayOf(0x1B)))
        assertNull(connector.readData(4, timeout = 50))
    }

    @Test
    fun serialConnectorToleratesRepeatedDisconnect() = runTest {
        val connector = WebSerialConnector()
        connector.disconnect()
        connector.disconnect()
        assertFalse(connector.isConnected())
    }

    @Test
    fun webConnectorsStartDisconnected() {
        assertFalse(WebSerialConnector().isConnected())
        assertFalse(WebUsbConnector().isConnected())
        assertFalse(WebBluetoothConnector().isConnected())
    }

    @Test
    fun pdfRendererReportsUnsupportedCleanly() = runTest {
        val renderer = getPlatformRenderer()
        assertEquals(0, renderer.pdfPageCount(byteArrayOf(1, 2, 3)))
        assertNull(renderer.renderPdfPage(byteArrayOf(1, 2, 3), 0, 384))
        assertNull(renderer.renderSvg("<svg/>", 384))
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun decodeImageBytesDecodesRealPngViaBrowserCanvas() = runTest {
        // Valid 1x1 black pixel PNG
        val onePxPng = Base64.decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        )
        val decoded = ESCPosImageHelper.decodeImageBytes(onePxPng, maxWidth = 8)
        assertNotNull(decoded, "Browser should decode valid PNG bytes via Blob + Canvas")
        assertEquals(8, decoded.second)
        assertEquals(8, decoded.third)
        assertTrue(decoded.first.isNotEmpty())
        assertNull(ESCPosImageHelper.decodeImageBytes(byteArrayOf(0x01, 0x02, 0x03), maxWidth = 8))
    }
}
