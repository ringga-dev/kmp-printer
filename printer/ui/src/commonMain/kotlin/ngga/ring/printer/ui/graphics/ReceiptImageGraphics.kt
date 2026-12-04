package ngga.ring.printer.ui.graphics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import ngga.ring.printer.ui.theme.ReceiptPaperTheme
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.preview.PreviewRaster

/**
 * Renders a 1-bit MSB-first packed [PreviewRaster] onto a Compose [Canvas],
 * batching horizontal runs of dark pixels per row for smooth preview performance.
 */
@Composable
fun ReceiptImageCanvas(
    raster: PreviewRaster,
    alignment: TextAlignment,
    theme: ReceiptPaperTheme,
    modifier: Modifier = Modifier
) {
    if (raster.width <= 0 || raster.height <= 0 || raster.bitonalPacked.isEmpty()) return

    val aspectRatio = (raster.width.toFloat() / raster.height.toFloat()).coerceIn(0.2f, 12f)
    val boxAlignment = when (alignment) {
        TextAlignment.CENTER -> Alignment.Center
        TextAlignment.RIGHT -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = boxAlignment
    ) {
        Canvas(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth(0.85f)
                .aspectRatio(aspectRatio)
        ) {
            val widthBytes = (raster.width + 7) / 8
            val pxW = size.width / raster.width
            val pxH = size.height / raster.height

            for (y in 0 until raster.height) {
                val rowOffset = y * widthBytes
                if (rowOffset >= raster.bitonalPacked.size) break
                var runStart = -1

                for (x in 0 until raster.width) {
                    val byteIdx = rowOffset + (x ushr 3)
                    val isSet = if (byteIdx < raster.bitonalPacked.size) {
                        val bit = 7 - (x and 7)
                        ((raster.bitonalPacked[byteIdx].toInt() ushr bit) and 1) == 1
                    } else {
                        false
                    }

                    if (isSet) {
                        if (runStart == -1) runStart = x
                    } else if (runStart != -1) {
                        drawRect(
                            color = theme.textColor,
                            topLeft = Offset(runStart * pxW, y * pxH),
                            size = Size(((x - runStart) * pxW).coerceAtLeast(1f), pxH.coerceAtLeast(1f))
                        )
                        runStart = -1
                    }
                }

                if (runStart != -1) {
                    drawRect(
                        color = theme.textColor,
                        topLeft = Offset(runStart * pxW, y * pxH),
                        size = Size(((raster.width - runStart) * pxW).coerceAtLeast(1f), pxH.coerceAtLeast(1f))
                    )
                }
            }
        }
    }
}
