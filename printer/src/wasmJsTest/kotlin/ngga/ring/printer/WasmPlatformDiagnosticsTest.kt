package ngga.ring.printer

import ngga.ring.printer.manager.PrinterPlatformDiagnostics
import ngga.ring.printer.model.PrinterBleFailureReason
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType
import ngga.ring.printer.model.PrinterSerialFailureReason
import ngga.ring.printer.model.PrinterUsbFailureReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WasmPlatformDiagnosticsTest {

    private val diagnostics = PrinterPlatformDiagnostics()
    private val config = PrinterConfig(name = "Wasm", connectionType = PrinterConnectionType.USB)

    @Test
    fun reportIdentifiesWasmBrowserBackend() {
        val report = diagnostics.getReport()

        assertTrue(report.platformName.contains("Wasm", ignoreCase = true))
        assertTrue(report.notes.isNotEmpty())
    }

    @Test
    fun virtualIsSupportedAndHardwareTransportsAreReportedUnsupported() {
        val report = diagnostics.getReport()

        val virtualCap = assertNotNull(report.capabilityFor(PrinterConnectionType.VIRTUAL))
        assertTrue(virtualCap.isSupported)

        for (type in listOf(
            PrinterConnectionType.USB,
            PrinterConnectionType.SERIAL,
            PrinterConnectionType.BLUETOOTH_LE,
            PrinterConnectionType.NETWORK
        )) {
            val cap = assertNotNull(report.capabilityFor(type), "missing $type")
            assertFalse(cap.isSupported, "$type should currently be unsupported on WasmJS")
            assertFalse(cap.supportsDiscovery)
        }
    }

    @Test
    fun everyTransportHasTroubleshootingHintAndUnsupportedDiagnostics() {
        for (type in listOf(
            PrinterConnectionType.USB,
            PrinterConnectionType.SERIAL,
            PrinterConnectionType.BLUETOOTH_LE,
            PrinterConnectionType.NETWORK,
            PrinterConnectionType.VIRTUAL
        )) {
            val hint = diagnostics.troubleshootingHint(type)
            assertTrue(hint.isNotBlank(), "empty hint for $type")
        }

        assertEquals(PrinterUsbFailureReason.UNSUPPORTED_PLATFORM, diagnostics.diagnoseUsb(config).failureReason)
        assertEquals(PrinterBleFailureReason.UNSUPPORTED_PLATFORM, diagnostics.diagnoseBle(config).failureReason)
        assertEquals(PrinterSerialFailureReason.UNSUPPORTED_PLATFORM, diagnostics.diagnoseSerial(config).failureReason)
    }
}
