package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.util.escpos.getPlatformRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebEscPosRendererTest {

    @Test
    fun pdfRendererReportsUnsupportedCleanly() = runTest {
        val renderer = getPlatformRenderer()
        assertEquals(0, renderer.pdfPageCount(byteArrayOf(1, 2, 3)))
        assertNull(renderer.renderPdfPage(byteArrayOf(1, 2, 3), 0, 384))
    }

    @Test
    fun renderSvgReturnsNullForInvalidSvg() = runTest {
        val renderer = getPlatformRenderer()
        assertNull(renderer.renderSvg("not svg", 384))
        assertNull(renderer.renderSvg("   ", 384))
    }

    @Test
    fun renderSvgRasterizesValidSvg() = runTest {
        val renderer = getPlatformRenderer()
        val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\" viewBox=\"0 0 100 100\">" +
            "<rect x=\"0\" y=\"0\" width=\"100\" height=\"100\" fill=\"white\"/>" +
            "<rect x=\"25\" y=\"25\" width=\"50\" height=\"50\" fill=\"black\"/></svg>"
        val result = renderer.renderSvg(svg, 64)
        assertTrue(result != null, "A valid SVG should rasterize to a bitonal array on web")
    }
}
