package ngga.ring.printer.util.escpos

import ngga.ring.printer.util.platform.ESCPosImageHelper

/**
 * Web (JS & WasmJS) renderer.
 *
 * PDF rasterization is not built into the browser target; [renderPdfPage]
 * returns `null` and [pdfPageCount] returns `0`. SVG rendering **is**
 * supported via [renderSvg], which rasterizes the SVG through an offscreen
 * `<canvas>` using the shared browser image decoding pipeline. `renderSvg`
 * returns `null` when the SVG cannot be decoded.
 *
 * Encoded image files (PNG/JPEG/BMP/GIF/WebP) are supported via
 * [ngga.ring.printer.util.platform.ESCPosImageHelper.decodeImageBytes].
 */
class WebESCPosRenderer : ESCPosRenderer {
    override suspend fun renderPdfPage(data: ByteArray, pageIndex: Int, targetWidth: Int): BooleanArray? = null

    /**
     * Renders an SVG string into bitonal ESC/POS raster data in the browser.
     *
     * The SVG is turned into an `image/svg+xml` Blob, decoded to an image,
     * drawn onto a white offscreen canvas at [targetWidth], converted to
     * grayscale and dithered with Floyd–Steinberg. Returns `null` when the
     * string is blank or cannot be decoded as an image.
     */
    override suspend fun renderSvg(svgString: String, targetWidth: Int): BooleanArray? {
        if (svgString.isBlank()) return null
        val width = targetWidth.coerceAtLeast(1)
        val raster = ESCPosImageHelper.decodeImageBytes(svgString.encodeToByteArray(), width) ?: return null
        val (bytes, w, h) = raster
        val widthBytes = (w + 7) / 8
        val out = BooleanArray(w * h)
        for (y in 0 until h) {
            val rowStart = y * widthBytes
            for (x in 0 until w) {
                val packed = bytes[rowStart + (x shr 3)].toInt() and 0xFF
                out[y * w + x] = ((packed shr (7 - (x and 7))) and 1) == 1
            }
        }
        return out
    }

    override fun pdfPageCount(data: ByteArray): Int = 0
}

actual fun getPlatformRenderer(): ESCPosRenderer = WebESCPosRenderer()
