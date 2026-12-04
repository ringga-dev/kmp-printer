package ngga.ring.printer.util.template

import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.model.QRCodeLevel
import ngga.ring.printer.util.escpos.TextAlignment
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Shared parser converting server-driven JSON or Map payloads into
 * [TemplateElement] AST lists for any protocol adapter.
 */
object TemplateParser {

    fun fromJson(json: String): List<TemplateElement> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()
        val parsed = SimpleJsonParser(trimmed).parse()
        return when (parsed) {
            is Map<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                fromMap(parsed as Map<String, Any?>)
            }
            is List<*> -> fromMap(mapOf("elements" to parsed))
            else -> throw IllegalArgumentException("Root JSON value must be an object or array, was: $parsed")
        }
    }

    fun fromMap(data: Map<String, Any?>): List<TemplateElement> {
        val rawElements = (data["elements"] as? List<*>)
            ?: (data["elements"] as? Array<*>)?.toList()
            ?: emptyList<Any?>()
        return rawElements.mapNotNull { item ->
            @Suppress("UNCHECKED_CAST")
            val elMap = item as? Map<String, Any?>
                ?: (item as? Map<*, *>)?.mapKeys { it.key.toString() }
                ?: return@mapNotNull null
            parseElement(elMap)
        }
    }

    fun injectVariables(text: String, variables: Map<String, String>): String {
        if (variables.isEmpty()) return text
        var result = text
        variables.forEach { (key, value) ->
            result = result.replace("{{$key}}", value)
        }
        return result
    }

    private fun parseElement(elMap: Map<String, Any?>): TemplateElement? {
        val type = (elMap["type"] ?: elMap["element"] ?: elMap["elementType"])
            ?.toString()?.lowercase()?.trim() ?: return null

        return when (type) {
            "text", "header" -> {
                val isHeader = type == "header"
                val content = (elMap["content"] ?: elMap["text"])?.toString() ?: ""
                val alignment = parseAlignment(
                    elMap["alignment"] ?: elMap["align"],
                    default = if (isHeader) TextAlignment.CENTER else TextAlignment.LEFT
                )
                val isBold = parseBoolean(elMap["isBold"] ?: elMap["bold"], default = isHeader)
                val sizeList = elMap["size"] as? List<*>
                val width = parseNumber(elMap["width"])?.toInt()
                    ?: parseNumber(sizeList?.getOrNull(0))?.toInt()
                    ?: if (isHeader) 2 else 1
                val height = parseNumber(elMap["height"])?.toInt()
                    ?: parseNumber(sizeList?.getOrNull(1))?.toInt()
                    ?: if (isHeader) 2 else 1
                TemplateElement.Text(
                    content = content,
                    alignment = alignment,
                    isBold = isBold,
                    height = height,
                    width = width
                )
            }
            "key_value", "keyvalue", "key-value" -> TemplateElement.KeyValue(
                label = (elMap["label"] ?: elMap["key"])?.toString() ?: "",
                value = elMap["value"]?.toString() ?: "",
                isBold = parseBoolean(elMap["isBold"] ?: elMap["bold"], default = false)
            )
            "divider" -> {
                val char = when (val c = elMap["char"]) {
                    is Char -> c
                    is String -> c.firstOrNull() ?: '-'
                    else -> '-'
                }
                TemplateElement.Divider(char = char)
            }
            "space" -> TemplateElement.Space(lines = parseNumber(elMap["lines"])?.toInt() ?: 1)
            "barcode" -> {
                val data = elMap["data"]?.toString() ?: ""
                val typeCandidate = (elMap["barcodeType"] ?: elMap["barcode_type"] ?: elMap["format"])?.toString()
                    ?: if (!elMap["type"]?.toString().equals("barcode", ignoreCase = true)) elMap["type"]?.toString() else null
                val barcodeType = BarcodeType.entries.find { it.name.equals(typeCandidate, ignoreCase = true) }
                    ?: BarcodeType.CODE128
                val alignment = parseAlignment(elMap["alignment"], default = TextAlignment.CENTER)
                TemplateElement.Barcode(data = data, type = barcodeType, alignment = alignment)
            }
            "qrcode", "qr_code", "qr-code" -> {
                val data = elMap["data"]?.toString() ?: ""
                val size = parseNumber(elMap["size"])?.toInt() ?: 8
                val levelStr = elMap["level"]?.toString()
                val level = QRCodeLevel.entries.find { it.name.equals(levelStr, ignoreCase = true) }
                    ?: QRCodeLevel.L
                val alignment = parseAlignment(elMap["alignment"], default = TextAlignment.CENTER)
                TemplateElement.QRCode(data = data, size = size, level = level, alignment = alignment)
            }
            "table" -> {
                val headers = (elMap["headers"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                val weights = (elMap["weights"] as? List<*>)?.mapNotNull { parseNumber(it)?.toInt() } ?: emptyList()
                val rawRows = elMap["rows"] as? List<*>
                val rows = rawRows?.mapNotNull { rowItem ->
                    (rowItem as? List<*>)?.map { it?.toString() ?: "" }
                } ?: emptyList()
                val rawAligns = elMap["alignments"] as? List<*>
                val alignments = rawAligns?.mapNotNull { alignItem ->
                    when (alignItem) {
                        is TextAlignment -> alignItem
                        is String -> when (alignItem.lowercase().trim()) {
                            "left" -> TextAlignment.LEFT
                            "center" -> TextAlignment.CENTER
                            "right" -> TextAlignment.RIGHT
                            else -> null
                        }
                        else -> null
                    }
                } ?: emptyList()
                val autoWrap = parseBoolean(elMap["autoWrap"] ?: elMap["autowrap"], default = false)
                TemplateElement.Table(
                    headers = headers,
                    weights = weights,
                    rows = rows,
                    alignments = alignments,
                    autoWrap = autoWrap
                )
            }
            "cut" -> TemplateElement.Cut(full = parseBoolean(elMap["full"], default = true))
            "feed" -> TemplateElement.Feed(lines = parseNumber(elMap["lines"])?.toInt() ?: 1)
            "image" -> parseImageElement(elMap)
            else -> null
        }
    }

    private fun parseImageElement(elMap: Map<String, Any?>): TemplateElement.Image {
        val rawBytes = when (val b = elMap["bytes"]) {
            is ByteArray -> b
            is List<*> -> b.mapNotNull { (it as? Number)?.toByte() }.toByteArray()
            else -> ByteArray(0)
        }
        val base64Input = (elMap["base64"] ?: elMap["data"] ?: elMap["image"])?.toString()
        val decodedBase64 = base64Input?.let { decodeBase64Payload(it) }
        val width = parseNumber(elMap["width"])?.toInt() ?: 0
        val height = parseNumber(elMap["height"])?.toInt() ?: 0
        val alignment = parseAlignment(elMap["alignment"] ?: elMap["align"], default = TextAlignment.CENTER)

        val expectedRasterSize = if (width > 0 && height > 0) ((width + 7) / 8) * height else -1
        val resolvedBytes = when {
            rawBytes.isNotEmpty() -> rawBytes
            decodedBase64 != null && expectedRasterSize > 0 && decodedBase64.size == expectedRasterSize -> decodedBase64
            else -> ByteArray(0)
        }
        val resolvedEncoded = if (resolvedBytes.isEmpty()) decodedBase64 else null

        return TemplateElement.Image(
            bytes = resolvedBytes,
            width = width,
            height = height,
            alignment = alignment,
            encodedImageBytes = resolvedEncoded
        )
    }

    private fun parseAlignment(value: Any?, default: TextAlignment): TextAlignment {
        if (value is TextAlignment) return value
        return when (value?.toString()?.lowercase()?.trim()) {
            "left" -> TextAlignment.LEFT
            "center" -> TextAlignment.CENTER
            "right" -> TextAlignment.RIGHT
            else -> default
        }
    }

    private fun parseBoolean(value: Any?, default: Boolean): Boolean {
        if (value == null) return default
        if (value is Boolean) return value
        return when (value.toString().lowercase().trim()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> default
        }
    }

    private fun parseNumber(value: Any?): Number? = when (value) {
        is Number -> value
        is String -> value.toIntOrNull() ?: value.toLongOrNull() ?: value.toDoubleOrNull()
        else -> null
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun decodeBase64Payload(raw: String): ByteArray? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val payload = if (trimmed.startsWith("data:", ignoreCase = true)) {
            val commaIndex = trimmed.indexOf(',')
            if (commaIndex >= 0) trimmed.substring(commaIndex + 1) else trimmed
        } else {
            trimmed
        }
        val cleaned = payload.filterNot { it.isWhitespace() }
        if (cleaned.isEmpty()) return null
        return runCatching { Base64.decode(cleaned) }.getOrNull()
    }
}
