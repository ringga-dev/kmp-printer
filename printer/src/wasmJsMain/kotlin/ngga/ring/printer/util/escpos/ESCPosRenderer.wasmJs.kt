package ngga.ring.printer.util.escpos

/**
 * WasmJS renderer.
 *
 * PDF and SVG rasterization are not built into the Wasm browser target.
 * Both [renderPdfPage] and [renderSvg] return `null` and [pdfPageCount] returns `0`
 * so callers can handle unsupported document rendering cleanly.
 */
class WasmESCPosRenderer : ESCPosRenderer {
    override suspend fun renderPdfPage(data: ByteArray, pageIndex: Int, targetWidth: Int): BooleanArray? = null
    override suspend fun renderSvg(svgString: String, targetWidth: Int): BooleanArray? = null
    override fun pdfPageCount(data: ByteArray): Int = 0
}

actual fun getPlatformRenderer(): ESCPosRenderer = WasmESCPosRenderer()
