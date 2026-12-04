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

/**
 * Returns `true` when the byte payload looks like an SVG document. Used to pick
 * the correct MIME type (`image/svg+xml`) for browser image decoding; SVG blobs
 * without an explicit type frequently fail to rasterize in `<img>`.
 */
internal fun isSvgPayload(data: ByteArray): Boolean {
    val limit = minOf(data.size, 512)
    if (limit <= 0) return false
    val head = StringBuilder(limit)
    for (i in 0 until limit) {
        val b = data[i].toInt() and 0xFF
        head.append(b.toChar())
    }
    return head.contains("<svg", ignoreCase = true)
}

internal expect val webPlatformName: String

internal expect suspend fun webUsbRequestAndOpen(): WebUsbSession?

internal expect suspend fun webSerialRequestAndOpen(baudRate: Int): WebSerialSession?

internal expect suspend fun webBleRequestAndConnect(): WebBleSession?

internal expect fun webRasterizeDomImageToGrayscale(image: Any, maxWidth: Int): WebGrayscaleRaster

internal expect suspend fun webDecodeImageBytesToGrayscale(data: ByteArray, maxWidth: Int): WebGrayscaleRaster?
