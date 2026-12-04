package ngga.ring.printer.cpcl

import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.preview.LineType
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.VirtualLine

/**
 * Virtual preview renderer for CPCL mobile label/waybill command streams.
 * Parses line-oriented CPCL commands (`!`, `PAGE-WIDTH`, `TEXT`, `SETBOLD`,
 * `SETMAG`, `CENTER`, `LEFT`, `RIGHT`, `LINE`, `BOX`, `BARCODE`, `BARCODE QR`,
 * `EG`, `PRINT`) sorted vertically by Y coordinate into [PreviewResult].
 */
object CpclVirtualRenderer {

    private data class PositionedLine(val y: Int, val order: Int, val line: VirtualLine)

    fun preview(
        data: ByteArray,
        paperWidthDots: Int = 576,
        charsPerLine: Int = 36
    ): PreviewResult {
        val virtualLines = render(data)
        val blocks = virtualLines.map(::toPreviewBlock)
        val ascii = renderAscii(virtualLines, charsPerLine)
        return PreviewResult.buildResult(
            blocks = blocks,
            virtualLines = virtualLines,
            asciiArt = ascii,
            config = ESCPosConfig(charsPerLine = charsPerLine, paperWidthDots = paperWidthDots),
            totalBytes = data.size
        )
    }

    fun render(data: ByteArray): List<VirtualLine> {
        val rawLines = data.decodeToString().replace("\r\n", "\n").split('\n')
        val positioned = mutableListOf<PositionedLine>()

        var alignment = TextAlignment.LEFT
        var isBold = false
        var widthMult = 1
        var heightMult = 1
        var inQr = false
        var qrX = 0
        var qrY = 0
        var order = 0

        for (raw in rawLines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue

            if (inQr) {
                if (trimmed.equals("ENDQR", ignoreCase = true)) {
                    inQr = false
                } else if (trimmed.startsWith("MA,", ignoreCase = true)) {
                    positioned.add(
                        PositionedLine(
                            y = qrY,
                            order = order++,
                            line = VirtualLine(trimmed.drop(3), LineType.QR_CODE, alignment)
                        )
                    )
                }
                continue
            }

            val upper = trimmed.uppercase()
            when {
                upper.startsWith("!") -> Unit
                upper.startsWith("PAGE-WIDTH") -> Unit
                upper.startsWith("CENTER") -> alignment = TextAlignment.CENTER
                upper.startsWith("LEFT") -> alignment = TextAlignment.LEFT
                upper.startsWith("RIGHT") -> alignment = TextAlignment.RIGHT
                upper.startsWith("SETBOLD") -> {
                    val level = trimmed.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0
                    isBold = level > 0
                }
                upper.startsWith("SETMAG") -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    widthMult = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 8) ?: 1
                    heightMult = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 8) ?: 1
                }
                upper.startsWith("TEXT ") -> {
                    val parts = trimmed.split(Regex("\\s+"), limit = 6)
                    if (parts.size >= 6) {
                        val y = parts[4].toIntOrNull() ?: 0
                        val content = parts[5]
                        positioned.add(
                            PositionedLine(
                                y = y,
                                order = order++,
                                line = VirtualLine(
                                    content = content,
                                    type = LineType.TEXT,
                                    alignment = alignment,
                                    isBold = isBold,
                                    widthMultiplier = widthMult,
                                    heightMultiplier = heightMult
                                )
                            )
                        )
                    }
                }
                upper.startsWith("LINE ") -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    val y0 = parts.getOrNull(2)?.toIntOrNull() ?: 0
                    positioned.add(
                        PositionedLine(
                            y = y0,
                            order = order++,
                            line = VirtualLine("-".repeat(32), LineType.DIVIDER)
                        )
                    )
                }
                upper.startsWith("BOX ") -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    val y0 = parts.getOrNull(2)?.toIntOrNull() ?: 0
                    val y1 = parts.getOrNull(4)?.toIntOrNull() ?: y0
                    positioned.add(
                        PositionedLine(
                            y = y0,
                            order = order++,
                            line = VirtualLine("[BOX y=$y0..$y1]", LineType.SYSTEM_COMMAND, TextAlignment.CENTER)
                        )
                    )
                }
                upper.startsWith("BARCODE QR ") -> {
                    val parts = trimmed.split(Regex("\\s+"))
                    qrX = parts.getOrNull(2)?.toIntOrNull() ?: 0
                    qrY = parts.getOrNull(3)?.toIntOrNull() ?: 0
                    inQr = true
                }
                upper.startsWith("BARCODE ") -> {
                    val parts = trimmed.split(Regex("\\s+"), limit = 8)
                    if (parts.size >= 8) {
                        val y = parts[6].toIntOrNull() ?: 0
                        val payload = parts[7]
                        positioned.add(
                            PositionedLine(
                                y = y,
                                order = order++,
                                line = VirtualLine(payload, LineType.BARCODE, alignment)
                            )
                        )
                    }
                }
                upper.startsWith("EG ") -> {
                    val parts = trimmed.split(Regex("\\s+"), limit = 6)
                    val wBytes = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    val h = parts.getOrNull(2)?.toIntOrNull() ?: 0
                    val y = parts.getOrNull(4)?.toIntOrNull() ?: 0
                    positioned.add(
                        PositionedLine(
                            y = y,
                            order = order++,
                            line = VirtualLine("[IMAGE ${wBytes * 8}x$h]", LineType.IMAGE, alignment)
                        )
                    )
                }
                upper == "PRINT" || upper == "FORM" -> Unit
            }
        }

        return positioned.sortedWith(compareBy({ it.y }, { it.order })).map { it.line }
    }

    private fun toPreviewBlock(line: VirtualLine): PreviewBlock = when (line.type) {
        LineType.SPACE -> PreviewBlock.Space
        LineType.DIVIDER -> PreviewBlock.Divider('-')
        LineType.BARCODE -> PreviewBlock.Barcode(line.content, line.alignment)
        LineType.QR_CODE -> PreviewBlock.QRCode(line.content, line.alignment)
        LineType.IMAGE -> PreviewBlock.Image(0, 0, line.alignment)
        LineType.CUT,
        LineType.SYSTEM_COMMAND -> PreviewBlock.SystemCommand("CPCL", line.content)
        LineType.TEXT -> PreviewBlock.Text(
            text = line.content,
            alignment = line.alignment,
            isBold = line.isBold,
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
