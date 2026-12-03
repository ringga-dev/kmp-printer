package ngga.ring.printer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import ngga.ring.printer.manager.PrinterConnector
import ngga.ring.printer.manager.PrinterConnectorFactory
import ngga.ring.printer.manager.PrinterConnectorProvider
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.DiscoveryConfig
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.repository.DefaultPrinterRepository
import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.preview.ESCPosVirtualRenderer
import ngga.ring.printer.util.preview.LineType
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.util.template.KitchenOrderItem
import ngga.ring.printer.util.template.ParkingTicketData
import ngga.ring.printer.util.template.QueueTicketData
import ngga.ring.printer.util.template.ReceiptItem
import ngga.ring.printer.util.template.ReceiptTemplate
import ngga.ring.printer.util.template.RestaurantOrderData
import ngga.ring.printer.util.template.RetailReceiptData
import ngga.ring.printer.util.template.TemplateElement
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PosReceiptTemplatesTest {

    @Test
    fun retailTemplateCalculatesTotalsAndRendersReceipt() {
        val retailData = RetailReceiptData(
            storeName = "MINIMARKET JAYA",
            storeAddress = "Jl. Merdeka No. 10",
            invoiceNo = "INV-20261117-001",
            cashierName = "Budi",
            items = listOf(
                ReceiptItem("Beras 5kg", qty = 1, price = 75000),
                ReceiptItem("Minyak Goreng 2L", qty = 2, price = 34000)
            ),
            discount = 3000,
            tax = 14000,
            paymentMethod = "QRIS",
            totalPaid = 160000,
            qrData = "00020101021126580014ID.LINKAJA.WWW"
        )

        val builder = ESCPosCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .applyTemplate(ReceiptTemplate.Retail(retailData))

        val lines = ESCPosVirtualRenderer.render(builder.build(), charsPerLine = 32)
        assertTrue(lines.any { it.content.contains("MINIMARKET JAYA") })
        assertTrue(lines.any { it.content.contains("INV-20261117-001") })
        assertTrue(lines.any { it.content.contains("Beras 5kg") })
        assertTrue(lines.any { it.content.contains("143.000") }) // subtotal 75000 + 68000
        assertTrue(lines.any { it.content.contains("154.000") }) // total 143000 - 3000 + 14000
        assertTrue(lines.any { it.content.contains("6.000") }) // change 160000 - 154000
        assertTrue(lines.any { it.type == LineType.QR_CODE })
        assertTrue(lines.any { it.type == LineType.CUT })
    }

    @Test
    fun restaurantOrderTemplateRendersTableItemsAndNotes() {
        val order = RestaurantOrderData(
            orderNo = "ORD-405",
            tableNumber = "12",
            orderType = "DINE IN",
            serverName = "Sari",
            items = listOf(
                KitchenOrderItem("Nasi Goreng Spesial", qty = 2, notes = "Pedas level 3", modifiers = listOf("Extra Telur")),
                KitchenOrderItem("Es Teh Manis", qty = 1)
            ),
            notes = "Alergi kacang"
        )

        val builder = ESCPosCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .applyTemplate(ReceiptTemplate.RestaurantOrder(order))

        val lines = ESCPosVirtualRenderer.render(builder.build(), charsPerLine = 32)
        assertTrue(lines.any { it.content.contains("MEJA 12") })
        assertTrue(lines.any { it.content.contains("DINE IN") })
        assertTrue(lines.any { it.content.contains("2x Nasi Goreng Spesial") })
        assertTrue(lines.any { it.content.contains("Extra Telur") })
        assertTrue(lines.any { it.content.contains("Pedas level 3") })
        assertTrue(lines.any { it.content.contains("Alergi kacang") })
        assertTrue(lines.any { it.type == LineType.CUT })
    }

    @Test
    fun queueTicketTemplateRendersNumberCounterAndQr() {
        val queue = QueueTicketData(
            organizationName = "RS HARAPAN",
            serviceName = "Poli Umum",
            queueNumber = "A-042",
            counterName = "LOKET 1 - PENDAFTARAN",
            estimatedWait = "15 Menit",
            dateTime = "03/12/2026 10:15",
            qrData = "https://queue.example/A-042"
        )

        val builder = ESCPosCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .applyTemplate(ReceiptTemplate.QueueTicket(queue))

        val lines = ESCPosVirtualRenderer.render(builder.build(), charsPerLine = 32)
        assertTrue(lines.any { it.content.contains("RS HARAPAN") })
        assertTrue(lines.any { it.content.contains("A-042") })
        assertTrue(lines.any { it.content.contains("LOKET 1 - PENDAFTARAN") })
        assertTrue(lines.any { it.content.contains("15 Menit") })
        assertTrue(lines.any { it.type == LineType.QR_CODE })
        assertTrue(lines.any { it.type == LineType.CUT })
    }

    @Test
    fun parkingTicketTemplateRendersPlateGateAndBarcode() {
        val parking = ParkingTicketData(
            facilityName = "MALL CENTRAL PARK",
            ticketId = "PK-998811",
            plateNumber = "B 1234 XYZ",
            gateName = "GATE UTARA 2",
            vehicleType = "MOBIL",
            entryTime = "03/12/2026 09:00",
            hourlyRate = "Rp 5.000/jam"
        )

        val builder = ESCPosCommandBuilder(ESCPosConfig(charsPerLine = 32))
            .applyTemplate(ReceiptTemplate.ParkingTicket(parking))

        val lines = ESCPosVirtualRenderer.render(builder.build(), charsPerLine = 32)
        assertTrue(lines.any { it.content.contains("MALL CENTRAL PARK") })
        assertTrue(lines.any { it.content.contains("B 1234 XYZ") })
        assertTrue(lines.any { it.content.contains("PK-998811") })
        assertTrue(lines.any { it.content.contains("GATE UTARA 2") })
        assertTrue(lines.any { it.type == LineType.BARCODE })
        assertTrue(lines.any { it.type == LineType.CUT })
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun fromJsonSupportsBase64RawRasterAndEncodedImageAndHeaderAlias() {
        val rawRaster = byteArrayOf(0xAA.toByte(), 0x55)
        val rawBase64 = Base64.encode(rawRaster)
        val pngStubBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val dataUriBase64 = "data:image/png;base64,${Base64.encode(pngStubBytes)}"

        val json = """
        {
          "elements": [
            { "type": "header", "text": "TOKO TEST", "align": "center", "size": [2, 2] },
            { "type": "image", "base64": "$rawBase64", "width": 8, "height": 2, "alignment": "center" },
            { "type": "image", "base64": "$dataUriBase64", "alignment": "center" },
            { "type": "cut" }
          ]
        }
        """.trimIndent()

        val template = ReceiptTemplate.fromJson(json)
        assertEquals(4, template.elements.size)

        val header = template.elements[0] as TemplateElement.Text
        assertEquals("TOKO TEST", header.content)
        assertEquals(TextAlignment.CENTER, header.alignment)
        assertTrue(header.isBold)
        assertEquals(2, header.width)
        assertEquals(2, header.height)

        val rawImage = template.elements[1] as TemplateElement.Image
        assertContentEquals(rawRaster, rawImage.bytes)
        assertEquals(8, rawImage.width)
        assertEquals(2, rawImage.height)

        val encodedImage = template.elements[2] as TemplateElement.Image
        assertTrue(encodedImage.bytes.isEmpty())
        assertNotNull(encodedImage.encodedImageBytes)
        assertContentEquals(pngStubBytes, encodedImage.encodedImageBytes)

        val builder = ESCPosCommandBuilder()
        template.render(builder)
        val imageBlocks = builder.buildPreview().filterIsInstance<PreviewBlock.Image>()
        assertEquals(1, imageBlocks.size)
    }

    @Test
    fun kmpPrinterPrintTemplateSendsRetailReceiptBytes() = runTest {
        val sent = mutableListOf<ByteArray>()
        val connector = object : PrinterConnector {
            private var connected = false
            override suspend fun connect(config: PrinterConfig): Boolean {
                connected = true
                return true
            }
            override suspend fun sendData(data: ByteArray): Boolean {
                sent.add(data)
                return true
            }
            override suspend fun readData(count: Int, timeout: Long): ByteArray? = null
            override suspend fun disconnect() { connected = false }
            override fun isConnected(): Boolean = connected
        }
        val provider = object : PrinterConnectorProvider {
            override fun create(config: PrinterConfig): PrinterConnector = connector
            override fun discovery(type: String, config: DiscoveryConfig, onLog: (String) -> Unit): Flow<List<DiscoveredPrinter>> =
                flowOf(emptyList())
        }
        val printer = KmpPrinter(PrinterConnectorFactory(), DefaultPrinterRepository(provider))
        val config = PrinterConfig(name = "POS", connection = PrinterConnection.VIRTUAL)

        val statuses = printer.printTemplate(
            config = config,
            template = ReceiptTemplate.Retail(
                RetailReceiptData(
                    storeName = "CAFE POS",
                    invoiceNo = "INV-1",
                    items = listOf(ReceiptItem("Kopi", qty = 1, price = 15000)),
                    totalPaid = 20000
                )
            )
        ).toList()

        assertEquals(PrintStatus.Success, statuses.last())
        assertEquals(1, sent.size)
        val rendered = ESCPosVirtualRenderer.render(sent.single())
        assertTrue(rendered.any { it.content.contains("CAFE POS") })
        assertTrue(rendered.any { it.content.contains("5.000") })
    }
}
