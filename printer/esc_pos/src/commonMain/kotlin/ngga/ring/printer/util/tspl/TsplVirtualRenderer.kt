package ngga.ring.printer.util.tspl

import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.preview.LineType
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.VirtualLine

/**
 * Virtual preview renderer for TSPL (TSC Printer Language) label command streams.
 * Parses `SIZE`, `TEXT`, `BARCODE`, `QRCODE`, `BOX`, `BAR`, `BITMAP`, and `PRINT`
 * sorted vertically by Y dot coordinate into [PreviewResult].
 */
object TsplVirtualRenderer {

    private data class PositionedLine(val y: Int, val order: Int, val line: VirtualLine)

    fun preview(
        data: ByteArray,
        widthMm: Double = 40.0,
        charsPerLine: Int = 28
    ): PreviewResult {
        val virtualLines = render(data)
        val blocks = virtualLines.map(::toPreviewBlock)
        val ascii = renderAscii(virtualLines, charsPerLine)
        val dots = (widthMm * 8.0).toInt().coerceAtLeast(160)
        return PreviewResult.buildResult(
            blocks = blocks,
            virtualLines = virtualLines,
            asciiArt = ascii,
            config = ESCPosConfig(charsPerLine = charsPerLine, paperWidthDots = dots),
            totalBytes = data.size
        )
    }

    fun render(data: ByteArray): List<VirtualLine> {
        val rawLines = data.decodeToString().replace("\r\n", "\n").split('\n')
        val positioned = mutableListOf<PositionedLine>()
        var order = 0

        for (raw in rawLines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val upper = trimmed.uppercase()

            when {
                upper.startsWith("TEXT ") -> {
                    val args = splitCsvArgs(trimmed.drop(5))
                    if (args.size >= 7) {
                        val y = args[1].toIntOrNull() ?: 0
                        val xMult = args[4].toIntOrNull()?.coerceIn(1, 8) ?: 1
                        val yMult = args[5].toIntOrNull()?.coerceIn(1, 8) ?: 1
                        val content = unquote(args[6])
                        positioned.add(
                            PositionedLine(
                                y = y,
                                order = order++,
                                line = VirtualLine(
                                    content = content,
                                    type = LineType.TEXT,
                                    widthMultiplier = xMult,
                                    heightMultiplier = yMult
                                )
                            )
                        )
                    }
                }
                upper.startsWith("BARCODE ") -> {
                    val args = splitCsvArgs(trimmed.drop(8))
                    if (args.size >= 9) {
                        val y = args[1].toIntOrNull() ?: 0
                        val payload = unquote(args[8])
                        positioned.add(
                            PositionedLine(
                                y = y,
                                order = order++,
                                line = VirtualLine(payload, LineType.BARCODE, TextAlignment.LEFT)
                            )
                        )
                    }
                }
                upper.startsWith("QRCODE ") -> {
                    val args = splitCsvArgs(trimmed.drop(7))
                    if (args.size >= 7) {
                        val y = args[1].toIntOrNull() ?: 0
                        val payload = unquote(args[6])
                        positioned.add(
                            PositionedLine(
                                y = y,
                                order = order++,
                                line = VirtualLine(payload, LineType.QR_CODE, TextAlignment.LEFT)
                            )
                        )
                    }
                }
                upper.startsWith("BAR ") -> {
                    val args = splitCsvArgs(trimmed.drop(4))
                    val y = args.getOrNull(1)?.toIntOrNull() ?: 0
                    positioned.add(
                        PositionedLine(
                            y = y,
                            order = order++,
                            line = VirtualLine("-".repeat(24), LineType.DIVIDER)
                        )
                    )
                }
                upper.startsWith("BOX ") -> {
                    val args = splitCsvArgs(trimmed.drop(4))
                    val y = args.getOrNull(1)?.toIntOrNull() ?: 0
                    positioned.add(
                        PositionedLine(
                            y = y,
                            order = order++,
                            line = VirtualLine("[BOX ${args.take(4).joinToString(",")}]", LineType.SYSTEM_COMMAND)
                        )
                    )
                }
                upper.startsWith("BITMAP ") -> {
                    val args = splitCsvArgs(trimmed.drop(7))
                    val y = args.getOrNull(1)?.toIntOrNull() ?: 0
                    val wBytes = args.getOrNull(2)?.toIntOrNull() ?: 0
                    val h = args.getOrNull(3)?.toIntOrNull() ?: 0
                    positioned.add(
                        PositionedLine(
                            y = y,
                            order = order++,
                            line = VirtualLine("[IMAGE ${wBytes * 8}x$h]", LineType.IMAGE)
                        )
                    )
                }
            }
        }

        return positioned.sortedWith(compareBy({ it.y }, { it.order })).map { it.line }
    }

    private fun splitCsvArgs(argString: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var escaped = false

        for (ch in argString) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                }
                ch == '\\' && inQuotes -> {
                    escaped = true
                    current.append(ch)
                }
                ch == '"' -> {
                    inQuotes = !inQuotes
                    current.append(ch)
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            result.add(current.toString().trim())
        }
        return result
    }

    private fun unquote(token: String): String {
        val trimmed = token.trim()
        val inner = if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
        return inner.replace("\\\"", "\"").replace("\\\\", "\\")
    }

    private fun toPreviewBlock(line: VirtualLine): PreviewBlock = when (line.type) {
        LineType.SPACE -> PreviewBlock.Space
        LineType.DIVIDER -> PreviewBlock.Divider('-')
        LineType.BARCODE -> PreviewBlock.Barcode(line.content, line.alignment)
        LineType.QR_CODE -> PreviewBlock.QRCode(line.content, line.alignment)
        LineType.IMAGE -> PreviewBlock.Image(0, 0, line.alignment)
        LineType.CUT,
        LineType.SYSTEM_COMMAND -> PreviewBlock.SystemCommand("TSPL", line.content)
        LineType.TEXT -> PreviewBlock.Text(
            text = line.content,
            alignment = line.alignment,
            widthMultiplier = line.widthMultiplier,
            heightMultiplier = line.heightMultiplier
        )
    }

    private fun renderAscii(lines: List<VirtualLine>, width: Int): String = buildString {
        val safeW = width.coerceAtLeast(16)
        lines.forEach { line ->
            when (line.type) {
                LineType.DIVIDER -> appendLine("-".repeat(safeW))
                LineType.BARCODE -> appendLine("[BARCODE: ${line.content}]")
                LineType.QR_CODE -> appendLine("[QR: ${line.content}]")
                else -> appendLine(line.content.take(safeW))
            }
        }
    }
}
