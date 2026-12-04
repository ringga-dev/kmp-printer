package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.util.escpos.getPlatformRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * JVM-specific verification that JSVG actually rasterizes an SVG string.
 */
class JvmSvgRendererTest {

    private val renderer = getPlatformRenderer()

    @Test
    fun rendersSimpleSvgToBitonalRaster() = runTest {
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" width="100" height="100" viewBox="0 0 100 100">
                <rect x="0" y="0" width="100" height="100" fill="white"/>
                <rect x="25" y="25" width="50" height="50" fill="black"/>
            </svg>
        """.trimIndent()

        val result = renderer.renderSvg(svg, targetWidth = 64)

        assertNotNull(result, "JSVG should render a valid SVG string")
        // Aspect ratio 1:1 → 64x64 output.
        assertEquals(64 * 64, result.size, "Output should be targetWidth squared for a 1:1 SVG")
        // A black center square on white means some pixels are black and some are white.
        assertTrue(result.any { it }, "Center black rect must produce black pixels")
        assertTrue(result.any { !it }, "Surrounding white must produce white pixels")
        // Top-left corner should remain white.
        assertTrue(!result.first(), "Top-left corner must be white")
    }

    @Test
    fun returnsNullForInvalidSvg() = runTest {
        assertNull(renderer.renderSvg("this is not svg", targetWidth = 64))
    }

    @Test
    fun returnsNullForBlankInput() = runTest {
        assertNull(renderer.renderSvg("   ", targetWidth = 64))
    }
}
