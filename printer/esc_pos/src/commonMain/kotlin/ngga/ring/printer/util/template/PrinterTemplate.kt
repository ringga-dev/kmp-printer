package ngga.ring.printer.util.template

import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.TextAlignment

/**
 * ESC/POS renderer and built-in POS template factory backed by the shared
 * [TemplateElement] AST and [TemplateParser] in `:printer:core`.
 */
data class ReceiptTemplate(
    val elements: List<TemplateElement>
) {
    /**
     * Renders the template into ESC/POS commands synchronously.
     * Supports raw raster [TemplateElement.Image] entries; for Base64-encoded PNG/JPEG/BMP/WebP
     * images from JSON, use [renderAsync].
     */
    fun render(builder: ESCPosCommandBuilder, variables: Map<String, String> = emptyMap()) {
        builder.initialize()
        elements.forEach { element ->
            if (element is TemplateElement.Image) {
                if (element.bytes.isNotEmpty() && element.width > 0 && element.height > 0) {
                    builder.image(element.bytes, element.width, element.height, element.alignment == TextAlignment.CENTER)
                }
            } else {
                renderNonImageElement(builder, element, variables)
            }
        }
        appendDefaultCutIfNeeded(builder)
    }

    /**
     * Renders the template into ESC/POS commands, including Base64-encoded image files
     * (PNG/JPEG/BMP/GIF/WebP) via [ESCPosCommandBuilder.printImageFile].
     */
    suspend fun renderAsync(builder: ESCPosCommandBuilder, variables: Map<String, String> = emptyMap()) {
        builder.initialize()
        for (element in elements) {
            if (element is TemplateElement.Image) {
                val center = element.alignment == TextAlignment.CENTER
                val encoded = element.encodedImageBytes
                when {
                    element.bytes.isNotEmpty() && element.width > 0 && element.height > 0 ->
                        builder.image(element.bytes, element.width, element.height, center)
                    encoded != null && encoded.isNotEmpty() ->
                        builder.printImageFile(encoded, center)
                }
            } else {
                renderNonImageElement(builder, element, variables)
            }
        }
        appendDefaultCutIfNeeded(builder)
    }

    private fun renderNonImageElement(
        builder: ESCPosCommandBuilder,
        element: TemplateElement,
        variables: Map<String, String>
    ) {
        when (element) {
            is TemplateElement.Text -> {
                val finalContent = TemplateParser.injectVariables(element.content, variables)
                builder.withAlignment(element.alignment) {
                    withTextSize(element.width, element.height) {
                        bold(element.isBold)
                        line(finalContent)
                    }
                }
            }
            is TemplateElement.KeyValue -> {
                val label = TemplateParser.injectVariables(element.label, variables)
                val value = TemplateParser.injectVariables(element.value, variables)
                builder.bold(element.isBold)
                builder.segmentedLine(label, value)
                builder.bold(false)
            }
            is TemplateElement.Divider -> builder.divider(element.char)
            is TemplateElement.Space -> builder.feed(element.lines)
            is TemplateElement.Barcode -> {
                val data = TemplateParser.injectVariables(element.data, variables)
                builder.barcode(data, type = element.type, center = element.alignment == TextAlignment.CENTER)
            }
            is TemplateElement.QRCode -> {
                val data = TemplateParser.injectVariables(element.data, variables)
                builder.qrCode(data, size = element.size, level = element.level, center = element.alignment == TextAlignment.CENTER)
            }
            is TemplateElement.Table -> {
                if (element.headers.isNotEmpty()) {
                    val headers = element.headers.map { TemplateParser.injectVariables(it, variables) }
                    builder.tableRow(headers, element.weights, element.alignments, element.autoWrap)
                }
                element.rows.forEach { row ->
                    val processedRow = row.map { TemplateParser.injectVariables(it, variables) }
                    builder.tableRow(processedRow, element.weights, element.alignments, element.autoWrap)
                }
            }
            is TemplateElement.Cut -> builder.cut(element.full)
            is TemplateElement.Feed -> builder.feed(element.lines)
            is TemplateElement.Image -> Unit
        }
    }

    private fun appendDefaultCutIfNeeded(builder: ESCPosCommandBuilder) {
        if (elements.none { it is TemplateElement.Cut }) {
            builder.feed(3)
            builder.cut()
        }
    }

    companion object {
        fun Retail(data: RetailReceiptData): ReceiptTemplate =
            PosReceiptTemplateBuilder.buildRetail(data)

        fun RestaurantOrder(data: RestaurantOrderData): ReceiptTemplate =
            PosReceiptTemplateBuilder.buildRestaurantOrder(data)

        fun QueueTicket(data: QueueTicketData): ReceiptTemplate =
            PosReceiptTemplateBuilder.buildQueueTicket(data)

        fun ParkingTicket(data: ParkingTicketData): ReceiptTemplate =
            PosReceiptTemplateBuilder.buildParkingTicket(data)

        fun fromMap(data: Map<String, Any?>): ReceiptTemplate =
            ReceiptTemplate(TemplateParser.fromMap(data))

        fun fromJson(json: String): ReceiptTemplate =
            ReceiptTemplate(TemplateParser.fromJson(json))
    }
}
