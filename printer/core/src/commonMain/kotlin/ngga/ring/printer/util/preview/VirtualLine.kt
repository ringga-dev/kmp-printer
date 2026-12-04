package ngga.ring.printer.util.preview

import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Bitonal 1-bit-per-pixel (MSB-first) packed raster image payload carried on
 * [VirtualLine] for real image preview rendering in UI components.
 */
data class PreviewRaster(
    val width: Int,
    val height: Int,
    val bitonalPacked: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PreviewRaster) return false
        return width == other.width &&
            height == other.height &&
            bitonalPacked.contentEquals(other.bitonalPacked)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + bitonalPacked.contentHashCode()
        return result
    }
}

/**
 * Represents a single rendered line in the virtual printer output.
 * Used by virtual renderers to build a visual representation of a receipt or label.
 */
data class VirtualLine(
    val content: String,
    val type: LineType = LineType.TEXT,
    val alignment: TextAlignment = TextAlignment.LEFT,
    val isBold: Boolean = false,
    val isUnderline: Boolean = false,
    val isInverted: Boolean = false,
    val widthMultiplier: Int = 1,
    val heightMultiplier: Int = 1,
    val imageRaster: PreviewRaster? = null
)

/**
 * Type of content in a virtual line.
 */
enum class LineType {
    TEXT,
    DIVIDER,
    BARCODE,
    QR_CODE,
    IMAGE,
    SPACE,
    CUT,
    SYSTEM_COMMAND
}
