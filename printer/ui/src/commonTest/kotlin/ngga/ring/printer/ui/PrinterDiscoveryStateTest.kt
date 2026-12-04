package ngga.ring.printer.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.ui.state.PrinterDiscoveryState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PrinterDiscoveryStateTest {

    private fun fakeConnector(): PrinterConnector = object : PrinterConnector {
        override suspend fun connect(config: PrinterConfig): Boolean = true
        override suspend fun sendData(data: ByteArray): Boolean = true
        override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
        override suspend fun disconnect() {}
        override fun isConnected(): Boolean = false
    }

    @Test
    fun reactiveDiscoveryUpdatesDevicesAndHandlesErrors() = runTest {
        val provider = object : PrinterConnectorProvider {
            override fun create(config: PrinterConfig): PrinterConnector = fakeConnector()

            override fun discovery(
                type: String,
                config: DiscoveryConfig,
                onLog: (String) -> Unit
            ): Flow<List<DiscoveredPrinter>> = when (type) {
                "BLUETOOTH" -> flowOf(
                    listOf(DiscoveredPrinter(name = "RPP02N", address = "00:11:22:33:44:55", connectionType = "BLUETOOTH"))
                )
                "NETWORK" -> flow {
                    throw IllegalStateException("Network permission denied")
                }
                else -> flowOf(emptyList())
            }
        }

        val printer = KmpPrinter(provider, DefaultPrinterRepository(provider))
        val state = PrinterDiscoveryState(
            printer = printer,
            scope = this,
            initialTransport = PrinterConnection.BLUETOOTH
        )

        advanceUntilIdle()
        assertFalse(state.isScanning)
        assertNull(state.errorMessage)
        assertEquals(1, state.devices.size)
        assertEquals("RPP02N", state.devices.first().name)

        // Switching to NETWORK triggers discovery and surfaces Flow error cleanly
        state.selectTransport(PrinterConnection.NETWORK)
        advanceUntilIdle()
        assertEquals(PrinterConnection.NETWORK, state.selectedTransport)
        assertFalse(state.isScanning)
        assertTrue(state.devices.isEmpty())
        assertEquals("Network permission denied", state.errorMessage)

        state.stopScan()
        assertFalse(state.isScanning)
    }
}
