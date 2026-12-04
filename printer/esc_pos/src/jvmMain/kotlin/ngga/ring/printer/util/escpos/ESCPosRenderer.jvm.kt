package ngga.ring.printer.util.escpos

import com.github.weisj.jsvg.SVGDocument
import com.github.weisj.jsvg.parser.LoaderContext
import com.github.weisj.jsvg.parser.SVGLoader
import com.github.weisj.jsvg.view.ViewBox
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.rendering.ImageType
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Desktop/JVM Implementation using Apache PDFBox.
 */
class JvmESCPosRenderer : ESCPosRenderer {
    override suspend fun renderPdfPage(data: ByteArray, pageIndex: Int, targetWidth: Int): BooleanArray? = withContext(Dispatchers.IO) {
        try {
            val document = Loader.loadPDF(data)
            val renderer = PDFRenderer(document)
            
            // Render at a DPI that matches our target width
            // Heuristic: 72 DPI is standard. targetWidth / 72 * ...
            val bim = renderer.renderImage(pageIndex, 2.0f, ImageType.GRAY) // 2x scale for better detail
            document.close()

            // Resize to target width if needed
            val scaled = if (bim.width != targetWidth) {
                val height = (targetWidth.toDouble() / bim.width * bim.height).toInt()
                val res = BufferedImage(targetWidth, height, BufferedImage.TYPE_BYTE_GRAY)
                val g = res.createGraphics()
                g.drawImage(bim, 0, 0, targetWidth, height, null)
                g.dispose()
                res
            } else {
                bim
            }

            // Convert to bitonal
            val result = BooleanArray(scaled.width * scaled.height)
            val raster = scaled.raster
            val pixelBuffer = IntArray(1)
            for (y in 0 until scaled.height) {
                for (x in 0 until scaled.width) {
                    raster.getPixel(x, y, pixelBuffer)
                    result[y * scaled.width + x] = pixelBuffer[0] < 128
                }
            }
            
            result
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Renders an SVG string into bitonal ESC/POS raster data using JSVG (AWT).
     *
     * The SVG is scaled to [targetWidth] dots, rendered on a white background,
     * converted to grayscale and dithered with Floyd–Steinberg. Returns `null`
     * when the SVG cannot be parsed or rendered.
     */
    override suspend fun renderSvg(svgString: String, targetWidth: Int): BooleanArray? = withContext(Dispatchers.IO) {
        try {
            if (svgString.isBlank()) return@withContext null
            val width = targetWidth.coerceAtLeast(1)

            val loader = SVGLoader()
            val document: SVGDocument =
                loader.load(
                    ByteArrayInputStream(svgString.toByteArray(Charsets.UTF_8)),
                    null,
                    LoaderContext.createDefault()
                ) ?: return@withContext null

            val sourceSize = document.size()
            val srcWidth = sourceSize.width
            val srcHeight = sourceSize.height
            val height = if (srcWidth > 0f && srcHeight > 0f) {
                (width * (srcHeight / srcWidth)).toInt().coerceAtLeast(1)
            } else {
                width
            }

            val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
            val g = image.createGraphics()
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
                g.color = Color.WHITE
                g.fillRect(0, 0, width, height)
                document.render(null, g, ViewBox(0f, 0f, width.toFloat(), height.toFloat()))
            } finally {
                g.dispose()
            }

            val total = width * height
            val gray = IntArray(total)
            var index = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val argb = image.getRGB(x, y)
                    val r = (argb shr 16) and 0xFF
                    val green = (argb shr 8) and 0xFF
                    val b = argb and 0xFF
                    // Un-premultiply against a white background for transparent pixels.
                    val a = (argb shr 24) and 0xFF
                    if (a == 0) {
                        gray[index++] = 255
                    } else {
                        gray[index++] = (0.299 * r + 0.587 * green + 0.114 * b).toInt()
                    }
                }
            }

            ESCPosImageHelper.applyFloydSteinberg(gray, width, height)
        } catch (_: Exception) {
            null
        }
    }

    override fun pdfPageCount(data: ByteArray): Int {
        return try {
            Loader.loadPDF(data).use { document -> document.numberOfPages }
        } catch (_: Exception) {
            0
        }
    }
}

actual fun getPlatformRenderer(): ESCPosRenderer = JvmESCPosRenderer()
