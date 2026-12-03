package ngga.ring.printer.util.escpos

/**
 * Web (JS & WasmJS) renderer.
 *
 * PDF and SVG rasterization are not built into the browser target; both
 * [renderPdfPage] and [renderSvg] return `null` and [pdfPageCount] returns `0`
 * so callers can surface unsupported document rendering cleanly.
 *
 * Encoded image files (PNG/JPEG/BMP/GIF/WebP) are supported via
 * [ngga.ring.printer.util.platform.ESCPosImageHelper.decodeImageBytes].
 */
class WebESCPosRenderer : ESCPosRenderer {
    override suspend fun renderPdfPage(data: ByteArray, pageIndex: Int, targetWidth: Int): BooleanArray? = null
    override suspend fun renderSvg(svgString: String, targetWidth: Int): BooleanArray? = null
    override fun pdfPageCount(data: ByteArray): Int = 0
}

actual fun getPlatformRenderer(): ESCPosRenderer = WebESCPosRenderer()
