package ngga.ring.printer.starprnt

import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.template.TemplateElement
import ngga.ring.printer.util.template.TemplateParser

/**
 * Renders shared server-driven [TemplateElement] ASTs or JSON payloads
 * into a [StarPrntCommandBuilder].
 */
fun StarPrntCommandBuilder.applyTemplate(
    elements: List<TemplateElement>,
    variables: Map<String, String> = emptyMap()
): StarPrntCommandBuilder {
    elements.forEach { element ->
        when (element) {
            is TemplateElement.Text -> {
                val content = TemplateParser.injectVariables(element.content, variables)
                align(element.alignment)
                textSize(element.width, element.height)
                bold(element.isBold)
                line(content)
                bold(false)
                textSize(1, 1)
                alignLeft()
            }
            is TemplateElement.KeyValue -> {
                val label = TemplateParser.injectVariables(element.label, variables)
                val value = TemplateParser.injectVariables(element.value, variables)
                bold(element.isBold)
                segmentedLine(label, value)
                bold(false)
            }
            is TemplateElement.Divider -> divider(element.char)
            is TemplateElement.Space -> feed(element.lines)
            is TemplateElement.Feed -> feed(element.lines)
            is TemplateElement.Cut -> cut(element.full)
            is TemplateElement.Barcode -> {
                val data = TemplateParser.injectVariables(element.data, variables)
                barcode(
                    data = data,
                    type = element.type.toStarBarcode(),
                    center = element.alignment == TextAlignment.CENTER
                )
            }
            is TemplateElement.QRCode -> {
                val data = TemplateParser.injectVariables(element.data, variables)
                qrCode(
                    data = data,
                    cellSize = element.size.coerceIn(1, 8),
                    center = element.alignment == TextAlignment.CENTER
                )
            }
            is TemplateElement.Table -> {
                if (element.headers.isNotEmpty()) {
                    bold(true)
                    line(formatRow(element.headers.map { TemplateParser.injectVariables(it, variables) }, config.charsPerLine))
                    bold(false)
                }
                element.rows.forEach { row ->
                    line(formatRow(row.map { TemplateParser.injectVariables(it, variables) }, config.charsPerLine))
                }
            }
            is TemplateElement.Image -> {
                if (element.bytes.isNotEmpty() && element.width > 0 && element.height > 0) {
                    // Raw bitonal bytes already packed; render only when width/height valid.
                    val expected = ((element.width + 7) / 8) * element.height
                    if (element.bytes.size == expected) {
                        val gray = IntArray(element.width * element.height) { idx ->
                            val byteIdx = (idx / 8)
                            val bit = 7 - (idx % 8)
                            if (((element.bytes[byteIdx].toInt() ushr bit) and 1) == 1) 0 else 255
                        }
                        image(gray, element.width, element.height, element.alignment == TextAlignment.CENTER)
                    }
                }
            }
        }
    }
    return this
}

/**
 * Parses a server-driven template JSON payload and renders it into this [StarPrntCommandBuilder].
 */
fun StarPrntCommandBuilder.applyTemplateJson(
    json: String,
    variables: Map<String, String> = emptyMap()
): StarPrntCommandBuilder = applyTemplate(TemplateParser.fromJson(json), variables)

private fun BarcodeType.toStarBarcode(): StarPrntBarcode = when (this) {
    BarcodeType.UPCA -> StarPrntBarcode.UPC_A
    BarcodeType.UPCE -> StarPrntBarcode.UPC_E
    BarcodeType.EAN13 -> StarPrntBarcode.EAN13
    BarcodeType.EAN8 -> StarPrntBarcode.EAN8
    BarcodeType.CODE39 -> StarPrntBarcode.CODE39
    BarcodeType.ITF -> StarPrntBarcode.ITF
    BarcodeType.NW7 -> StarPrntBarcode.NW7
    BarcodeType.CODE93 -> StarPrntBarcode.CODE93
    BarcodeType.CODE128 -> StarPrntBarcode.CODE128
}

private fun formatRow(columns: List<String>, maxChars: Int): String {
    if (columns.isEmpty()) return ""
    if (columns.size == 1) return columns[0].take(maxChars)
    val colWidth = (maxChars / columns.size).coerceAtLeast(1)
    return columns.joinToString("") { col ->
        col.take(colWidth).padEnd(colWidth)
    }.trimEnd()
}
