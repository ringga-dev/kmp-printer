package ngga.ring.printer

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterDevices
import ngga.ring.printer.model.PrinterProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoreSessionAndCatalogTest {

    @Test
    fun openVirtualSessionAndSendRaw() = runTest {
        val printer = KmpPrinter()
        val session = printer.openSession(PrinterDevices.virtual("Core-1"))
        val statuses = session.printRaw(byteArrayOf(0x1B, 0x40)).toList()
        assertTrue(statuses.any { it is PrintStatus.Success })
        session.disconnect()
    }

    @Test
    fun supportedPrinterSpecBuildsConfiguredPrinterConfig() {
        val spec = SupportedPrinterSpec(
            brand = "Epson",
            model = "TM-T82",
            protocol = PrinterProtocol.ESC_POS,
            supportedConnections = setOf(PrinterConnection.NETWORK, PrinterConnection.USB),
            paperWidthMm = 80
        )
        assertEquals(PrinterProfile.MM80, spec.defaultProfile)
        val cfg = spec.toPrinterConfig(address = "192.168.1.50", connection = PrinterConnection.NETWORK)
        assertEquals("Epson TM-T82", cfg.name)
        assertEquals(PrinterConnection.NETWORK.value, cfg.connectionType)
        assertEquals("192.168.1.50", cfg.address)
        assertEquals(80, cfg.paperWidth)
    }
}
