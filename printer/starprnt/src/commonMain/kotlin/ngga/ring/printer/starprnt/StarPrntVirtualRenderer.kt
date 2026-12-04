package ngga.ring.printer.starprnt

import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.preview.LineType
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.VirtualLine

/**
 * Virtual preview renderer for StarPRNT / Star Line Mode command byte streams.
 * Parses Star Line Mode commands (`ESC @`, `ESC GS a`, `ESC E/F`, `ESC -`, `ESC 4/5`,
 * `ESC i`, `ESC b`, `ESC GS y`, `ESC d`, `LF`) into [PreviewResult] for UI previewing.
 */
object StarPrntVirtualRenderer {

    fun preview(data: ByteArray, config: ESCPosConfig = ESCPosConfig()): PreviewResult {
        val virtualLines = render(data, config.charsPerLine)
        val blocks = virtualLines.map(::toPreviewBlock)
        val asciiArt = renderAscii(virtualLines, config.charsPerLine)
        return PreviewResult.buildResult(
            blocks = blocks,
            virtualLines = virtualLines,
            asciiArt = asciiArt,
            config = config,
            totalBytes = data.size
        )
    }

    fun render(data: ByteArray, charsPerLine: Int = 32): List<VirtualLine> {
        val lines = mutableListOf<VirtualLine>()
        val current = StringBuilder()

        var alignment = TextAlignment.LEFT
        var isBold = false
        var isUnderline = false
        var isInverted = false
        var widthMult = 1
        var heightMult = 1

        var i = 0
        while (i < data.size) {
            val b = data[i].toInt() and 0xFF
            when (b) {
                0x0A -> {
                    lines.add(
                        VirtualLine(
                            content = current.toString(),
                            type = if (current.isEmpty()) LineType.SPACE else LineType.TEXT,
                            alignment = alignment,
                            isBold = isBold,
                            isUnderline = isUnderline,
                            isInverted = isInverted,
                            widthMultiplier = widthMult,
                            heightMultiplier = heightMult
                        )
                    )
                    current.clear()
                }
                0x1B -> { // ESC
                    if (i + 1 >= data.size) break
                    when (data[++i].toInt() and 0xFF) {
                        0x40 -> { // ESC @ initialize
                            alignment = TextAlignment.LEFT
                            isBold = false
                            isUnderline = false
                            isInverted = false
                            widthMult = 1
                            heightMult = 1
                        }
                        0x45 -> isBold = true
                        0x46 -> isBold = false
                        0x2D -> if (i + 1 < data.size) isUnderline = (data[++i].toInt() and 0xFF) != 0
                        0x34 -> isInverted = true
                        0x35 -> isInverted = false
                        0x69 -> if (i + 2 < data.size) { // ESC i h w
                            heightMult = ((data[++i].toInt() and 0xFF) + 1).coerceIn(1, 8)
                            widthMult = ((data[++i].toInt() and 0xFF) + 1).coerceIn(1, 8)
                        }
                        0x64 -> if (i + 1 < data.size) { // ESC d n (cut)
                            val cutMode = data[++i].toInt() and 0xFF
                            val label = if (cutMode == 2 || cutMode == 0) "--- CUT (FULL) ---" else "--- CUT (PARTIAL) ---"
                            lines.add(VirtualLine(label, LineType.CUT, TextAlignment.CENTER))
                        }
                        0x62 -> { // ESC b n1 n2 n3 n4 data 0x1E (barcode)
                            val headerEnd = (i + 4).coerceAtMost(data.size - 1)
                            i = headerEnd + 1
                            val payload = StringBuilder()
                            while (i < data.size && (data[i].toInt() and 0xFF) != 0x1E) {
                                payload.append((data[i].toInt() and 0xFF).toChar())
                                i++
                            }
                            lines.add(VirtualLine(payload.toString(), LineType.BARCODE, alignment))
                        }
                        0x1D -> { // ESC GS ...
                            if (i + 1 < data.size) {
                                when (data[++i].toInt() and 0xFF) {
                                    0x61 -> if (i + 1 < data.size) { // ESC GS a n
                                        alignment = when (data[++i].toInt() and 0xFF) {
                                            1 -> TextAlignment.CENTER
                                            2 -> TextAlignment.RIGHT
                                            else -> TextAlignment.LEFT
                                        }
                                    }
                                    0x07 -> i = (i + 3).coerceAtMost(data.size - 1) // ESC GS BEL
                                    0x79 -> { // ESC GS y ... QR Code
                                        if (i + 2 < data.size) {
                                            val sub = data[i + 1].toInt() and 0xFF
                                            val cmd = data[i + 2].toInt() and 0xFF
                                            if (sub == 0x44 && cmd == 0x31 && i + 5 < data.size) {
                                                // Store data: ESC GS y D 1 0 nL nH data...
                                                val nL = data[i + 4].toInt() and 0xFF
                                                val nH = data[i + 5].toInt() and 0xFF
                                                val len = nL + (nH * 256)
                                                val start = i + 6
                                                val end = (start + len).coerceAtMost(data.size)
                                                val qrData = data.copyOfRange(start, end).decodeToString()
                                                lines.add(VirtualLine(qrData, LineType.QR_CODE, alignment))
                                                i = end - 1
                                            } else {
                                                i = (i + 3).coerceAtMost(data.size - 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                0x07, 0x1A -> Unit // Cash drawer pulses
                else -> if (b in 0x20..0x7E || b >= 0x80) current.append(b.toChar())
            }
            i++
        }

        if (current.isNotEmpty()) {
            lines.add(
                VirtualLine(
                    content = current.toString(),
                    type = LineType.TEXT,
                    alignment = alignment,
                    isBold = isBold,
                    isUnderline = isUnderline,
                    isInverted = isInverted,
                    widthMultiplier = widthMult,
                    heightMultiplier = heightMult
                )
            )
        }
        return lines
    }

    private fun toPreviewBlock(line: VirtualLine): PreviewBlock = when (line.type) {
        LineType.SPACE -> PreviewBlock.Space
        LineType.DIVIDER -> PreviewBlock.Divider('-')
        LineType.BARCODE -> PreviewBlock.Barcode(line.content, line.alignment)
        LineType.QR_CODE -> PreviewBlock.QRCode(line.content, line.alignment)
        LineType.IMAGE -> PreviewBlock.Image(0, 0, line.alignment)
        LineType.CUT,
        LineType.SYSTEM_COMMAND -> PreviewBlock.SystemCommand("STAR", line.content)
        LineType.TEXT -> PreviewBlock.Text(
            text = line.content,
            alignment = line.alignment,
            isBold = line.isBold,
            isUnderline = line.isUnderline,
            isInverted = line.isInverted,
            widthMultiplier = line.widthMultiplier,
            heightMultiplier = line.heightMultiplier
        )
    }

    private fun renderAscii(lines: List<VirtualLine>, width: Int): String = buildString {
        val safeW = width.coerceAtLeast(16)
        lines.forEach { line ->
            when (line.type) {
                LineType.SPACE -> appendLine()
                LineType.BARCODE -> appendLine("[BARCODE: ${line.content}]")
                LineType.QR_CODE -> appendLine("[QR: ${line.content}]")
                else -> {
                    val trimmed = line.content.take(safeW)
                    val pad = (safeW - trimmed.length).coerceAtLeast(0)
                    when (line.alignment) {
                        TextAlignment.CENTER -> appendLine(" ".repeat(pad / 2) + trimmed)
                        TextAlignment.RIGHT -> appendLine(" ".repeat(pad) + trimmed)
                        else -> appendLine(trimmed)
                    }
                }
            }
        }
    }
}
