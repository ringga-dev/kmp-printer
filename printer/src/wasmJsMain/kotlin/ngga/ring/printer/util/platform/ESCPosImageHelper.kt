package ngga.ring.printer.util.platform

/**
 * WasmJS implementation of [ESCPosImageHelper].
 *
 * Direct DOM/canvas image decoding is not wired in WasmJS yet; [processToRaster]
 * fails explicitly and [decodeImageBytes] returns `null` safely.
 */
actual object ESCPosImageHelper {
    actual fun processToRaster(image: Any, maxWidth: Int): Triple<ByteArray, Int, Int> {
        throw UnsupportedOperationException(
            "Direct platform image object rasterization is not supported on WasmJS yet."
        )
    }

    actual suspend fun decodeImageBytes(data: ByteArray, maxWidth: Int): Triple<ByteArray, Int, Int>? = null
}
