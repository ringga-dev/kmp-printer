package ngga.ring.printer.util.platform

import ngga.ring.printer.manager.webDecodeImageBytesToGrayscale
import ngga.ring.printer.manager.webRasterizeDomImageToGrayscale
import ngga.ring.printer.util.escpos.ESCPosImageHelper as CommonHelper

/**
 * Web (JS & WasmJS) implementation of [ESCPosImageHelper], backed by an offscreen `<canvas>`.
 *
 * Dithering and raster packing use the shared `commonMain` implementation so
 * browser output is byte-for-byte identical to Android, JVM, and iOS.
 */
actual object ESCPosImageHelper {

    actual fun processToRaster(image: Any, maxWidth: Int): Triple<ByteArray, Int, Int> {
        val width = maxWidth.coerceAtLeast(1)
        val raster = webRasterizeDomImageToGrayscale(image, width)
        val bitonal = CommonHelper.applyFloydSteinberg(raster.grayscale, raster.width, raster.height)
        val bytes = CommonHelper.packPixelsToRaster(bitonal, raster.width, raster.height)
        return Triple(bytes, raster.width, raster.height)
    }

    actual suspend fun decodeImageBytes(data: ByteArray, maxWidth: Int): Triple<ByteArray, Int, Int>? {
        val width = maxWidth.coerceAtLeast(1)
        val raster = webDecodeImageBytesToGrayscale(data, width) ?: return null
        val bitonal = CommonHelper.applyFloydSteinberg(raster.grayscale, raster.width, raster.height)
        val bytes = CommonHelper.packPixelsToRaster(bitonal, raster.width, raster.height)
        return Triple(bytes, raster.width, raster.height)
    }
}
