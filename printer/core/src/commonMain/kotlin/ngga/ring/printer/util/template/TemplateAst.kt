package ngga.ring.printer.util.template

import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.model.QRCodeLevel
import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Protocol-agnostic declarative representation of a receipt or label element.
 * Shared across ESC/POS, StarPRNT, and CPCL template adapters.
 */
sealed class TemplateElement {
    data class Text(
        val content: String,
        val alignment: TextAlignment = TextAlignment.LEFT,
        val isBold: Boolean = false,
        val height: Int = 1,
        val width: Int = 1
    ) : TemplateElement()

    data class KeyValue(
        val label: String,
        val value: String,
        val isBold: Boolean = false
    ) : TemplateElement()

    data class Divider(val char: Char = '-') : TemplateElement()

    data class Space(val lines: Int = 1) : TemplateElement()

    data class Image(
        val bytes: ByteArray = ByteArray(0),
        val width: Int = 0,
        val height: Int = 0,
        val alignment: TextAlignment = TextAlignment.CENTER,
        val encodedImageBytes: ByteArray? = null
    ) : TemplateElement() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Image) return false
            if (!bytes.contentEquals(other.bytes)) return false
            if (width != other.width) return false
            if (height != other.height) return false
            if (alignment != other.alignment) return false
            if (encodedImageBytes == null && other.encodedImageBytes != null) return false
            if (encodedImageBytes != null && other.encodedImageBytes == null) return false
            if (encodedImageBytes != null && other.encodedImageBytes != null &&
                !encodedImageBytes.contentEquals(other.encodedImageBytes)
            ) return false
            return true
        }

        override fun hashCode(): Int {
            var result = bytes.contentHashCode()
            result = 31 * result + width
            result = 31 * result + height
            result = 31 * result + alignment.hashCode()
            result = 31 * result + (encodedImageBytes?.contentHashCode() ?: 0)
            return result
        }
    }

    data class Barcode(
        val data: String,
        val type: BarcodeType = BarcodeType.CODE128,
        val alignment: TextAlignment = TextAlignment.CENTER
    ) : TemplateElement()

    data class QRCode(
        val data: String,
        val size: Int = 8,
        val level: QRCodeLevel = QRCodeLevel.L,
        val alignment: TextAlignment = TextAlignment.CENTER
    ) : TemplateElement()

    data class Table(
        val headers: List<String> = emptyList(),
        val weights: List<Int> = emptyList(),
        val rows: List<List<String>> = emptyList(),
        val alignments: List<TextAlignment> = emptyList(),
        val autoWrap: Boolean = false
    ) : TemplateElement()

    data class Cut(val full: Boolean = true) : TemplateElement()

    data class Feed(val lines: Int = 1) : TemplateElement()
}
