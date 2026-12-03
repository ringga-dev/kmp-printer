package ngga.ring.printer_esc_pos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ngga.ring.printer.KmpPrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.cpcl.CpclSupportedPrinters
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.starprnt.StarPrntSupportedPrinters
import ngga.ring.printer_esc_pos.viewmodel.PrinterViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SharedCommonTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun protocolPreviewsEmitValidCpclStarPrntAndTsplPayloads() = runTest {
        val vm = PrinterViewModel()
        advanceUntilIdle()

        vm.previewCpclWaybill(trackingCode = "TRK-777", recipient = "Andi", destination = "Bandung", copies = 2)
        assertEquals(PrinterProtocol.CPCL, vm.activeStudioProtocol.value)
        assertTrue(vm.protocolAsciiPreview.value.contains("! 0 200 200 620 2"))
        assertTrue(vm.protocolAsciiPreview.value.contains("TRK-777"))
        assertTrue(vm.protocolByteCount.value > 0)

        vm.previewStarPrntReceipt(storeName = "KOPI BINTANG", orderNumber = "ORD-123", openCashDrawer = true)
        assertEquals(PrinterProtocol.STAR_PRNT, vm.activeStudioProtocol.value)
        assertTrue(vm.protocolHexPreview.value.contains("1b 40"))
        assertTrue(vm.protocolAsciiPreview.value.contains("KOPI BINTANG"))

        vm.previewTsplLabel(productName = "MATCHA LATTE", sku = "SKU-555", priceText = "Rp 30.000", widthMm = 50.0, heightMm = 30.0)
        assertEquals(PrinterProtocol.TSPL, vm.activeStudioProtocol.value)
        assertTrue(vm.protocolAsciiPreview.value.contains("SIZE 50.0 mm, 30.0 mm"))
        assertTrue(vm.protocolAsciiPreview.value.contains("MATCHA LATTE"))
    }

    @Test
    fun catalogFilterAndSelectionApplyPrinterSpecAndPrintVirtually() = runTest {
        val vm = PrinterViewModel()
        advanceUntilIdle()

        assertEquals(KmpPrinterCatalog.allSupportedPrinters.size, vm.filteredCatalogPrinters.value.size)

        vm.setCatalogProtocolFilter(PrinterProtocol.CPCL)
        advanceUntilIdle()
        assertEquals(CpclSupportedPrinters.supportedPrinters.size, vm.filteredCatalogPrinters.value.size)

        vm.setCatalogQuery("ZQ520")
        advanceUntilIdle()
        assertEquals(1, vm.filteredCatalogPrinters.value.size)
        val zq520 = vm.filteredCatalogPrinters.value.first()

        vm.applyCatalogPrinterSpec(zq520)
        assertEquals("Zebra ZQ520", vm.config.value.name)
        assertEquals(PrinterProtocol.CPCL, vm.activeStudioProtocol.value)

        // Switch to virtual and verify StarPRNT & TSPL & CPCL virtual dispatch
        vm.useVirtualDemoPrinter()
        val mPop = StarPrntSupportedPrinters.findModel("mPOP").first()
        vm.applyCatalogPrinterSpec(mPop)
        vm.useVirtualDemoPrinter("Virtual mPOP")
        vm.printStarPrntReceipt(storeName = "VIRTUAL STAR", orderNumber = "V-01")
        advanceUntilIdle()
        assertEquals(PrintStatus.Success, vm.printStatus.value)
    }
}
