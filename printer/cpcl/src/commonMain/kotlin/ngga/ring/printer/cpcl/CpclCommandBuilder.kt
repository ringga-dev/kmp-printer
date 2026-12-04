package ngga.ring.printer.cpcl

import ngga.ring.printer.util.escpos.ESCPosImageHelper
import ngga.ring.printer.util.platform.encodeString

/**
 * Pure Kotlin CPCL (Comtec / Zebra Mobile Printer Language) command builder
 * for shipping waybills, courier labels, and mobile thermal label printers.
 */
class CpclCommandBuilder(
    val heightDots: Int = 600,
    val copies: Int = 1,
    val offset: Int = 0,
    val dpiX: Int = 200,
    val dpiY: Int = 200,
    val charset: String = "UTF-8"
) {
    private val buffer = mutableListOf<Byte>()
    private var hasPrint = false

    init {
        appendLine("! $offset $dpiX $dpiY ${heightDots.coerceAtLeast(1)} ${copies.coerceAtLeast(1)}")
    }

    private fun appendLine(command: String) {
        buffer.addAll(encodeString("$command\r\n", charset).asList())
    }

    fun pageWidth(widthDots: Int): CpclCommandBuilder {
        appendLine("PAGE-WIDTH ${widthDots.coerceAtLeast(1)}")
        return this
    }

    fun text(
        x: Int,
        y: Int,
        data: String,
        font: Int = 7,
        size: Int = 0
    ): CpclCommandBuilder {
        appendLine("TEXT $font $size $x $y $data")
        return this
    }

    fun setMag(widthMag: Int = 1, heightMag: Int = 1): CpclCommandBuilder {
        appendLine("SETMAG ${widthMag.coerceIn(1, 16)} ${heightMag.coerceIn(1, 16)}")
        return this
    }

    fun setBold(level: Int = 1): CpclCommandBuilder {
        appendLine("SETBOLD ${level.coerceIn(0, 5)}")
        return this
    }

    fun alignCenter(widthDots: Int? = null): CpclCommandBuilder {
        appendLine(if (widthDots != null) "CENTER $widthDots" else "CENTER")
        return this
    }

    fun alignLeft(): CpclCommandBuilder {
        appendLine("LEFT")
        return this
    }

    fun alignRight(widthDots: Int? = null): CpclCommandBuilder {
        appendLine(if (widthDots != null) "RIGHT $widthDots" else "RIGHT")
        return this
    }

    fun line(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        width: Int = 2
    ): CpclCommandBuilder {
        appendLine("LINE $x0 $y0 $x1 $y1 ${width.coerceAtLeast(1)}")
        return this
    }

    fun box(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        width: Int = 2
    ): CpclCommandBuilder {
        appendLine("BOX $x0 $y0 $x1 $y1 ${width.coerceAtLeast(1)}")
        return this
    }

    fun barcode(
        x: Int,
        y: Int,
        type: CpclBarcode = CpclBarcode.CODE128,
        data: String,
        height: Int = 80,
        width: Int = 2,
        ratio: Int = 1
    ): CpclCommandBuilder {
        if (type == CpclBarcode.QR) {
            return qrCode(x = x, y = y, data = data)
        }
        appendLine("BARCODE ${type.cpclName} $width $ratio $height $x $y $data")
        return this
    }

    fun qrCode(
        x: Int,
        y: Int,
        data: String,
        size: Int = 6,
        model: Int = 2
    ): CpclCommandBuilder {
        appendLine("BARCODE QR $x $y M $model U ${size.coerceIn(1, 32)}")
        appendLine("MA,$data")
        appendLine("ENDQR")
        return this
    }

    /**
     * Emits an expanded graphics (`EG`) command from pre-packed 1-bit raster bytes.
     */
    fun image(
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        x: Int = 0,
        y: Int = 0
    ): CpclCommandBuilder {
        val widthBytes = (width + 7) / 8
        val hexPayload = buildString(rasterBytes.size * 2) {
            for (b in rasterBytes) {
                val v = b.toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
        appendLine("EG $widthBytes $height $x $y $hexPayload")
        return this
    }

    /**
     * Converts grayscale pixels (`0..255`) using Floyd-Steinberg dithering and emits `EG`.
     */
    fun image(
        grayscale: IntArray,
        width: Int,
        height: Int,
        x: Int = 0,
        y: Int = 0
    ): CpclCommandBuilder {
        val bitonal = ESCPosImageHelper.applyFloydSteinberg(grayscale, width, height)
        val packed = ESCPosImageHelper.packPixelsToRaster(bitonal, width, height)
        return image(packed, width, height, x, y)
    }

    fun form(): CpclCommandBuilder {
        appendLine("FORM")
        return this
    }

    fun print(): CpclCommandBuilder {
        if (!hasPrint) {
            appendLine("PRINT")
            hasPrint = true
        }
        return this
    }

    fun build(): ByteArray {
        if (!hasPrint) {
            print()
        }
        return buffer.toByteArray()
    }

    /**
     * Renders this CPCL command buffer into a [ngga.ring.printer.util.preview.PreviewResult]
     * for UI preview without physical paper.
     */
    fun preview(paperWidthDots: Int = 576, charsPerLine: Int = 36): ngga.ring.printer.util.preview.PreviewResult =
        CpclVirtualRenderer.preview(build(), paperWidthDots, charsPerLine)

    private companion object {
        const val HEX_CHARS = "0123456789ABCDEF"
    }
}
