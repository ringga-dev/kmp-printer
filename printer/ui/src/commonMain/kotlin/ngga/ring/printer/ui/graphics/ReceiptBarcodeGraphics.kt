package ngga.ring.printer.ui.graphics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ngga.ring.printer.ui.theme.ReceiptPaperTheme

/**
 * Pure-Kotlin visual preview encoders and Compose Canvas renderers for
 * thermal receipt 1D barcodes and 2D QR codes.
 */
object ReceiptBarcodeVisuals {

    /**
     * Converts [data] into a deterministic sequence of module widths
     * (alternating bar/space starting with a bar) framed by start/stop guard bars
     * for visual 1D barcode preview rendering.
     */
    fun encodeBarcodeModules(data: String): List<Int> {
        val payload = data.ifEmpty { "000000" }
        val modules = mutableListOf(2, 1, 1, 2, 1, 2) // Start guard
        payload.forEach { ch ->
            val code = ch.code and 0x7F
            modules.add(((code ushr 5) and 0x03) + 1)
            modules.add(((code ushr 3) and 0x03) + 1)
            modules.add(((code ushr 1) and 0x03) + 1)
            modules.add((code and 0x01) + 1)
        }
        modules.addAll(listOf(2, 1, 1, 1, 2, 1, 2)) // Stop guard
        return modules
    }

    /**
     * Builds a deterministic 21x21 QR-style visual preview matrix featuring
     * the three standard 7x7 finder patterns, timing strips, and payload-derived
     * data modules.
     */
    fun buildQrPreviewMatrix(data: String, size: Int = 21): Array<BooleanArray> {
        val dim = size.coerceAtLeast(21)
        val matrix = Array(dim) { BooleanArray(dim) }
        val reserved = Array(dim) { BooleanArray(dim) }

        fun placeFinder(top: Int, left: Int) {
            for (r in -1..7) {
                for (c in -1..7) {
                    val rr = top + r
                    val cc = left + c
                    if (rr !in 0 until dim || cc !in 0 until dim) continue
                    reserved[rr][cc] = true
                    val isOuter = r == 0 || r == 6 || c == 0 || c == 6
                    val isInner = r in 2..4 && c in 2..4
                    val isBorder = r == -1 || r == 7 || c == -1 || c == 7
                    matrix[rr][cc] = !isBorder && (isOuter || isInner)
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, dim - 7)
        placeFinder(dim - 7, 0)

        // Timing strips
        for (i in 8 until dim - 8) {
            reserved[6][i] = true
            reserved[i][6] = true
            val bit = (i % 2) == 0
            matrix[6][i] = bit
            matrix[i][6] = bit
        }

        // Fill non-reserved cells deterministically from payload hash/bytes
        val bytes = data.ifEmpty { "kmp-printer" }.encodeToByteArray()
        var seed = 0x9E3779B9.toInt()
        for (b in bytes) {
            seed = seed * 31 + (b.toInt() and 0xFF)
        }

        var bitCursor = 0
        for (r in 0 until dim) {
            for (c in 0 until dim) {
                if (reserved[r][c]) continue
                val byteVal = bytes[bitCursor % bytes.size].toInt() and 0xFF
                val mixed = seed xor (byteVal shl (bitCursor % 8)) xor (r * 17 + c * 31)
                matrix[r][c] = (mixed and 1) == 1
                bitCursor++
            }
        }

        return matrix
    }
}

/**
 * Renders a crisp 1D barcode visual preview with human-readable caption below.
 */
@Composable
fun ReceiptBarcodeCanvas(
    data: String,
    theme: ReceiptPaperTheme,
    modifier: Modifier = Modifier,
    barHeight: Dp = 44.dp
) {
    val modules = remember(data) { ReceiptBarcodeVisuals.encodeBarcodeModules(data) }
    val totalUnits = remember(modules) { modules.sum().coerceAtLeast(1) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(barHeight)
        ) {
            val unitWidth = size.width / totalUnits
            var cursorX = 0f
            modules.forEachIndexed { index, widthUnits ->
                val w = widthUnits * unitWidth
                if (index % 2 == 0) {
                    drawRect(
                        color = theme.textColor,
                        topLeft = Offset(cursorX, 0f),
                        size = Size(w.coerceAtLeast(1f), size.height)
                    )
                }
                cursorX += w
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = data,
            fontFamily = theme.fontFamily,
            color = theme.textColor.copy(alpha = 0.85f),
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Renders a crisp 2D QR code visual preview on a Compose [Canvas].
 */
@Composable
fun ReceiptQrCodeCanvas(
    data: String,
    theme: ReceiptPaperTheme,
    modifier: Modifier = Modifier,
    qrSize: Dp = 108.dp
) {
    val matrix = remember(data) { ReceiptBarcodeVisuals.buildQrPreviewMatrix(data) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(qrSize)) {
            drawRect(color = Color.White, size = size)
            val dim = matrix.size
            val padding = size.width * 0.06f
            val cellSize = (size.width - padding * 2f) / dim
            for (r in 0 until dim) {
                for (c in 0 until dim) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = theme.textColor,
                            topLeft = Offset(padding + c * cellSize, padding + r * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = data,
            fontFamily = theme.fontFamily,
            color = theme.textColor.copy(alpha = 0.78f),
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}
