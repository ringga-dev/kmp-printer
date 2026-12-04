package ngga.ring.printer.cpcl

import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.template.TemplateElement
import ngga.ring.printer.util.template.TemplateParser

/**
 * Renders shared server-driven [TemplateElement] ASTs or JSON payloads
 * into a [CpclCommandBuilder], automatically advancing vertical `y` coordinates.
 */
fun CpclCommandBuilder.applyTemplate(
    elements: List<TemplateElement>,
    variables: Map<String, String> = emptyMap(),
    startX: Int = 24,
    startY: Int = 24,
    lineStep: Int = 34,
    pageWidthDots: Int = 576
): CpclCommandBuilder {
    pageWidth(pageWidthDots)
    var cursorY = startY

    elements.forEach { element ->
        when (element) {
            is TemplateElement.Text -> {
                val content = TemplateParser.injectVariables(element.content, variables)
                when (element.alignment) {
                    TextAlignment.CENTER -> alignCenter(pageWidthDots)
                    TextAlignment.RIGHT -> alignRight(pageWidthDots)
                    TextAlignment.LEFT -> alignLeft()
                }
                if (element.isBold) setBold(1) else setBold(0)
                if (element.width > 1 || element.height > 1) {
                    setMag(element.width, element.height)
                } else {
                    setMag(1, 1)
                }
                text(x = startX, y = cursorY, data = content)
                setBold(0)
                setMag(1, 1)
                alignLeft()
                cursorY += lineStep * element.height.coerceIn(1, 4)
            }
            is TemplateElement.KeyValue -> {
                val label = TemplateParser.injectVariables(element.label, variables)
                val value = TemplateParser.injectVariables(element.value, variables)
                if (element.isBold) setBold(1) else setBold(0)
                text(x = startX, y = cursorY, data = "$label: $value")
                setBold(0)
                cursorY += lineStep
            }
            is TemplateElement.Divider -> {
                line(x0 = startX, y0 = cursorY, x1 = (pageWidthDots - startX).coerceAtLeast(startX + 10), y1 = cursorY, width = 2)
                cursorY += (lineStep / 2).coerceAtLeast(14)
            }
            is TemplateElement.Space -> cursorY += lineStep * element.lines.coerceAtLeast(1)
            is TemplateElement.Feed -> cursorY += lineStep * element.lines.coerceAtLeast(1)
            is TemplateElement.Barcode -> {
                val data = TemplateParser.injectVariables(element.data, variables)
                barcode(
                    x = startX,
                    y = cursorY,
                    type = element.type.toCpclBarcode(),
                    data = data,
                    height = 70
                )
                cursorY += 100
            }
            is TemplateElement.QRCode -> {
                val data = TemplateParser.injectVariables(element.data, variables)
                qrCode(x = startX, y = cursorY, data = data, size = element.size.coerceIn(2, 10))
                cursorY += 140
            }
            is TemplateElement.Table -> {
                if (element.headers.isNotEmpty()) {
                    setBold(1)
                    text(
                        x = startX,
                        y = cursorY,
                        data = element.headers.joinToString(" | ") { TemplateParser.injectVariables(it, variables) }
                    )
                    setBold(0)
                    cursorY += lineStep
                }
                element.rows.forEach { row ->
                    text(
                        x = startX,
                        y = cursorY,
                        data = row.joinToString(" | ") { TemplateParser.injectVariables(it, variables) }
                    )
                    cursorY += lineStep
                }
            }
            is TemplateElement.Image -> {
                if (element.bytes.isNotEmpty() && element.width > 0 && element.height > 0) {
                    image(element.bytes, element.width, element.height, x = startX, y = cursorY)
                    cursorY += element.height + 16
                }
            }
            is TemplateElement.Cut -> form()
        }
    }
    return this
}

/**
 * Parses a server-driven template JSON payload and renders it into this [CpclCommandBuilder].
 */
fun CpclCommandBuilder.applyTemplateJson(
    json: String,
    variables: Map<String, String> = emptyMap(),
    startX: Int = 24,
    startY: Int = 24,
    lineStep: Int = 34,
    pageWidthDots: Int = 576
): CpclCommandBuilder = applyTemplate(
    elements = TemplateParser.fromJson(json),
    variables = variables,
    startX = startX,
    startY = startY,
    lineStep = lineStep,
    pageWidthDots = pageWidthDots
)

private fun BarcodeType.toCpclBarcode(): CpclBarcode = when (this) {
    BarcodeType.UPCA -> CpclBarcode.UPCA
    BarcodeType.EAN13 -> CpclBarcode.EAN13
    BarcodeType.CODE39 -> CpclBarcode.CODE39
    BarcodeType.ITF -> CpclBarcode.I2OF5
    BarcodeType.NW7 -> CpclBarcode.CODABAR
    BarcodeType.UPCE,
    BarcodeType.EAN8,
    BarcodeType.CODE93,
    BarcodeType.CODE128 -> CpclBarcode.CODE128
}
