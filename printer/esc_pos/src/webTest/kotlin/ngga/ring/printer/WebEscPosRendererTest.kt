package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.util.escpos.getPlatformRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WebEscPosRendererTest {

    @Test
    fun pdfRendererReportsUnsupportedCleanly() = runTest {
        val renderer = getPlatformRenderer()
        assertEquals(0, renderer.pdfPageCount(byteArrayOf(1, 2, 3)))
        assertNull(renderer.renderPdfPage(byteArrayOf(1, 2, 3), 0, 384))
        assertNull(renderer.renderSvg("<svg/>", 384))
    }
}
