package ngga.ring.printer.manager

internal interface WebUsbSession {
    val isOpen: Boolean
    suspend fun transferOut(endpoint: Int, data: ByteArray): Boolean
    suspend fun close()
}

internal interface WebSerialSession {
    val isOpen: Boolean
    suspend fun write(data: ByteArray): Boolean
    suspend fun close()
}

internal interface WebBleSession {
    val isConnected: Boolean
    suspend fun writeValue(data: ByteArray): Boolean
    suspend fun disconnect()
}

internal data class WebGrayscaleRaster(
    val grayscale: IntArray,
    val width: Int,
    val height: Int
)

internal expect val webPlatformName: String

internal expect suspend fun webUsbRequestAndOpen(): WebUsbSession?

internal expect suspend fun webSerialRequestAndOpen(baudRate: Int): WebSerialSession?

internal expect suspend fun webBleRequestAndConnect(): WebBleSession?

internal expect fun webRasterizeDomImageToGrayscale(image: Any, maxWidth: Int): WebGrayscaleRaster

internal expect suspend fun webDecodeImageBytesToGrayscale(data: ByteArray, maxWidth: Int): WebGrayscaleRaster?
