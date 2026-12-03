package ngga.ring.printer.manager

import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.util.PrinterLogger

/**
 * Browser Web Bluetooth GATT connector shared across JS and WasmJS targets.
 */
class WebBluetoothConnector : BasePrinterConnector() {
    private var session: WebBleSession? = null

    override suspend fun connect(config: PrinterConfig): Boolean {
        configureFlowControl(config)
        disconnect()
        session = webBleRequestAndConnect()
        return session != null
    }

    override suspend fun sendRawData(data: ByteArray): Boolean {
        val current = session ?: return false
        return current.writeValue(data)
    }

    override suspend fun readData(count: Int, timeout: Long): ByteArray? = null

    override suspend fun disconnect() {
        val current = session
        session = null
        current?.disconnect()
    }

    override fun isConnected(): Boolean = session?.isConnected == true
}

/**
 * Browser WebUSB connector shared across JS and WasmJS targets.
 */
class WebUsbConnector : BasePrinterConnector() {
    private var session: WebUsbSession? = null

    override suspend fun connect(config: PrinterConfig): Boolean {
        configureFlowControl(config)
        disconnect()
        session = webUsbRequestAndOpen()
        return session != null
    }

    override suspend fun sendRawData(data: ByteArray): Boolean {
        val current = session ?: return false
        return current.transferOut(1, data)
    }

    override suspend fun readData(count: Int, timeout: Long): ByteArray? = null

    override suspend fun disconnect() {
        val current = session
        session = null
        current?.close()
    }

    override fun isConnected(): Boolean = session?.isOpen == true
}

/**
 * Browser Web Serial API connector shared across JS and WasmJS targets.
 *
 * Many USB thermal printers expose a CH340/FTDI bridge and enumerate as a serial
 * port rather than a USB printer class, complementing [WebUsbConnector].
 */
class WebSerialConnector : BasePrinterConnector() {
    private var session: WebSerialSession? = null

    override suspend fun connect(config: PrinterConfig): Boolean {
        configureFlowControl(config)
        disconnect()
        val opened = try {
            webSerialRequestAndOpen(config.baudRate)
        } catch (e: Throwable) {
            PrinterLogger.warn("WebSerialConnector", "Serial connection failed", e)
            null
        }
        session = opened
        return opened != null
    }

    override suspend fun sendRawData(data: ByteArray): Boolean {
        val current = session ?: return false
        val ok = current.write(data)
        if (!ok) {
            session = null
        }
        return ok
    }

    override suspend fun readData(count: Int, timeout: Long): ByteArray? = null

    override suspend fun disconnect() {
        val current = session
        session = null
        current?.close()
    }

    override fun isConnected(): Boolean = session?.isOpen == true
}
