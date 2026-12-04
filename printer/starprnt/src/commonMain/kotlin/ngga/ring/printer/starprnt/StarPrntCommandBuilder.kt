package ngga.ring.printer.starprnt

import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.ESCPosImageHelper
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.platform.encodeString

/**
 * 1D barcode symbology identifiers in StarPRNT / Star Line Mode (`ESC b n1 ...`).
 */
enum class StarPrntBarcode(val code: Int) {
    UPC_E(0),
    UPC_A(1),
    EAN8(2),
    EAN13(3),
    CODE39(4),
    ITF(5),
    CODE128(6),
    CODE93(7),
    NW7(8)
}

/**
 * Pure Kotlin StarPRNT / Star Line Mode command builder for Star Micronics POS printers
 * (TSP100, TSP650II, mPOP, mC-Print, SM-S/L series).
 */
class StarPrntCommandBuilder(
    val config: ESCPosConfig = ESCPosConfig()
) {
    private val buffer = mutableListOf<Byte>()

    private fun writeRaw(vararg bytes: Int): StarPrntCommandBuilder {
        bytes.forEach { buffer.add(it.toByte()) }
        return this
    }

    private fun writeBytes(bytes: ByteArray): StarPrntCommandBuilder {
        buffer.addAll(bytes.asList())
        return this
    }

    fun initialize(): StarPrntCommandBuilder {
        writeRaw(0x1B, 0x40) // ESC @
        return this
    }

    fun align(alignment: TextAlignment): StarPrntCommandBuilder {
        val code = when (alignment) {
            TextAlignment.LEFT -> 0
            TextAlignment.CENTER -> 1
            TextAlignment.RIGHT -> 2
        }
        return writeRaw(0x1B, 0x1D, 0x61, code) // ESC GS a n
    }

    fun alignLeft(): StarPrntCommandBuilder = align(TextAlignment.LEFT)
    fun alignCenter(): StarPrntCommandBuilder = align(TextAlignment.CENTER)
    fun alignRight(): StarPrntCommandBuilder = align(TextAlignment.RIGHT)

    fun bold(enabled: Boolean = true): StarPrntCommandBuilder =
        if (enabled) writeRaw(0x1B, 0x45) else writeRaw(0x1B, 0x46) // ESC E / ESC F

    fun underline(enabled: Boolean = true): StarPrntCommandBuilder =
        writeRaw(0x1B, 0x2D, if (enabled) 1 else 0) // ESC - n

    fun invert(enabled: Boolean = true): StarPrntCommandBuilder =
        if (enabled) writeRaw(0x1B, 0x34) else writeRaw(0x1B, 0x35) // ESC 4 / ESC 5

    fun textSize(width: Int = 1, height: Int = 1): StarPrntCommandBuilder {
        val h = (height.coerceIn(1, 8) - 1)
        val w = (width.coerceIn(1, 8) - 1)
        return writeRaw(0x1B, 0x69, h, w) // ESC i n1 n2
    }

    fun text(content: String): StarPrntCommandBuilder {
        if (content.isNotEmpty()) {
            writeBytes(encodeString(content, config.charset))
        }
        return this
    }

    fun line(content: String = ""): StarPrntCommandBuilder {
        text(content)
        buffer.add(0x0A)
        return this
    }

    fun segmentedLine(left: String, right: String): StarPrntCommandBuilder {
        val space = (config.charsPerLine - left.length - right.length).coerceAtLeast(1)
        return line(left + " ".repeat(space) + right)
    }

    fun divider(char: Char = '-'): StarPrntCommandBuilder =
        line(char.toString().repeat(config.charsPerLine.coerceAtLeast(1)))

    fun feed(lines: Int = 1): StarPrntCommandBuilder {
        repeat(lines.coerceAtLeast(1)) { buffer.add(0x0A) }
        return this
    }

    /**
     * Cuts paper using Star Line Mode `ESC d n` (`2` = feed & full cut, `3` = feed & partial cut).
     */
    fun cut(full: Boolean = true): StarPrntCommandBuilder =
        writeRaw(0x1B, 0x64, if (full) 2 else 3)

    /**
     * Pulses the cash drawer (`0x07` for drawer 1 / pin 2, `0x1A` for drawer 2 / pin 5).
     */
    fun openCashDrawer(pin: Int = 0): StarPrntCommandBuilder =
        writeRaw(if (pin == 0) 0x07 else 0x1A)

    /**
     * Triggers the Star buzzer (`ESC GS BEL n1 n2 n3`).
     */
    fun beep(count: Int = 1, duration: Int = 2): StarPrntCommandBuilder =
        writeRaw(0x1B, 0x1D, 0x07, 0x01, duration.coerceIn(1, 20), count.coerceIn(1, 20))

    /**
     * Prints a 1D barcode (`ESC b n1 n2 n3 n4 data RS`).
     */
    fun barcode(
        data: String,
        type: StarPrntBarcode = StarPrntBarcode.CODE128,
        heightDots: Int = 80,
        moduleWidth: Int = 2,
        printHumanReadable: Boolean = true,
        center: Boolean = true
    ): StarPrntCommandBuilder {
        if (center) alignCenter()
        val hri = if (printHumanReadable) 2 else 1
        writeRaw(
            0x1B, 0x62,
            type.code,
            hri,
            moduleWidth.coerceIn(1, 9),
            heightDots.coerceIn(1, 255)
        )
        writeBytes(encodeString(data, config.charset))
        writeRaw(0x1E) // RS terminator
        if (center) alignLeft()
        return this
    }

    /**
     * Prints a QR Code using Star Line Mode (`ESC GS y ...`).
     */
    fun qrCode(
        data: String,
        cellSize: Int = 5,
        eccLevel: Int = 1,
        center: Boolean = true
    ): StarPrntCommandBuilder {
        if (center) alignCenter()
        val bytes = encodeString(data, config.charset)
        val nL = bytes.size % 256
        val nH = bytes.size / 256

        // Model 2, ECC level (0=L,1=M,2=Q,3=H), cell size (1..8)
        writeRaw(0x1B, 0x1D, 0x79, 0x53, 0x30, 0x02)
        writeRaw(0x1B, 0x1D, 0x79, 0x53, 0x31, eccLevel.coerceIn(0, 3))
        writeRaw(0x1B, 0x1D, 0x79, 0x53, 0x32, cellSize.coerceIn(1, 8))
        // Store data
        writeRaw(0x1B, 0x1D, 0x79, 0x44, 0x31, 0x00, nL, nH)
        writeBytes(bytes)
        // Print
        writeRaw(0x1B, 0x1D, 0x79, 0x50)

        if (center) alignLeft()
        return this
    }

    /**
     * Prints a pre-packed 1-bit raster bitmap using Star Raster Mode (`ESC * r A ... b nL nH ... ESC * r B`).
     */
    fun image(
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        center: Boolean = true
    ): StarPrntCommandBuilder {
        if (center) alignCenter()
        val widthBytes = (width + 7) / 8
        val nL = widthBytes % 256
        val nH = widthBytes / 256

        // Enter raster mode: ESC * r A
        writeRaw(0x1B, 0x2A, 0x72, 0x41)
        for (y in 0 until height) {
            val rowStart = y * widthBytes
            val rowEnd = (rowStart + widthBytes).coerceAtMost(rasterBytes.size)
            writeRaw(0x62, nL, nH) // b nL nH
            for (idx in rowStart until rowEnd) {
                buffer.add(rasterBytes[idx])
            }
            val missing = widthBytes - (rowEnd - rowStart)
            repeat(missing) { buffer.add(0x00) }
        }
        // Exit raster mode: ESC * r B
        writeRaw(0x1B, 0x2A, 0x72, 0x42)

        if (center) alignLeft()
        return this
    }

    /**
     * Converts grayscale pixels (`0..255`) using Floyd-Steinberg dithering and prints in Star Raster Mode.
     */
    fun image(
        grayscale: IntArray,
        width: Int,
        height: Int,
        center: Boolean = true
    ): StarPrntCommandBuilder {
        val bitonal = ESCPosImageHelper.applyFloydSteinberg(grayscale, width, height)
        val packed = ESCPosImageHelper.packPixelsToRaster(bitonal, width, height)
        return image(packed, width, height, center)
    }

    fun build(): ByteArray = buffer.toByteArray()

    /**
     * Renders this StarPRNT command buffer into a [ngga.ring.printer.util.preview.PreviewResult]
     * for UI preview without physical paper.
     */
    fun preview(): ngga.ring.printer.util.preview.PreviewResult =
        StarPrntVirtualRenderer.preview(build(), config)
}
