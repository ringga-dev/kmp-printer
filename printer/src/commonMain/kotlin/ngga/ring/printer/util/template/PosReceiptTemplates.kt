package ngga.ring.printer.util.template

import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.model.QRCodeLevel
import ngga.ring.printer.util.escpos.TextAlignment

/**
 * Line item for [RetailReceiptData].
 */
data class ReceiptItem(
    val name: String,
    val qty: Int = 1,
    val price: Long,
    val discount: Long = 0,
    val note: String? = null
)

/**
 * Strongly-typed payload for a standard retail / minimarket receipt ([ReceiptTemplate.Retail]).
 */
data class RetailReceiptData(
    val storeName: String,
    val storeAddress: String = "",
    val storePhone: String = "",
    val invoiceNo: String,
    val cashierName: String = "",
    val dateTime: String = "",
    val items: List<ReceiptItem>,
    val discount: Long = 0,
    val tax: Long = 0,
    val subtotal: Long? = null,
    val total: Long? = null,
    val paymentMethod: String = "CASH",
    val totalPaid: Long,
    val change: Long? = null,
    val currencyPrefix: String = "Rp ",
    val qrData: String? = null,
    val barcodeData: String? = null,
    val footerMessage: String = "Terima Kasih"
)

/**
 * Line item for [RestaurantOrderData].
 */
data class KitchenOrderItem(
    val name: String,
    val qty: Int = 1,
    val notes: String? = null,
    val modifiers: List<String> = emptyList()
)

/**
 * Strongly-typed payload for a kitchen / bar order ticket ([ReceiptTemplate.RestaurantOrder]).
 */
data class RestaurantOrderData(
    val kitchenName: String = "KITCHEN ORDER",
    val orderNo: String,
    val tableNumber: String,
    val orderType: String = "DINE IN",
    val serverName: String = "",
    val dateTime: String = "",
    val items: List<KitchenOrderItem>,
    val notes: String? = null
)

/**
 * Strongly-typed payload for a queue / counter ticket ([ReceiptTemplate.QueueTicket]).
 */
data class QueueTicketData(
    val organizationName: String,
    val queueNumber: String,
    val counterName: String,
    val serviceName: String = "",
    val estimatedWait: String? = null,
    val dateTime: String = "",
    val qrData: String? = null,
    val footerMessage: String = "Mohon menunggu panggilan"
)

/**
 * Strongly-typed payload for a parking entry ticket ([ReceiptTemplate.ParkingTicket]).
 */
data class ParkingTicketData(
    val facilityName: String,
    val ticketId: String,
    val plateNumber: String,
    val gateName: String = "GATE 1",
    val vehicleType: String = "MOBIL",
    val entryTime: String,
    val hourlyRate: String = "",
    val barcodeData: String? = null,
    val footerMessage: String = "Jangan tinggalkan karcis di kendaraan"
)

internal object PosReceiptTemplateBuilder {

    fun buildRetail(data: RetailReceiptData): ReceiptTemplate {
        val computedSubtotal = data.subtotal ?: data.items.sumOf { (it.price * it.qty) - it.discount }
        val computedTotal = data.total ?: (computedSubtotal - data.discount + data.tax).coerceAtLeast(0)
        val computedChange = data.change ?: (data.totalPaid - computedTotal).coerceAtLeast(0)

        val elements = mutableListOf<TemplateElement>()
        elements += TemplateElement.Text(
            content = data.storeName,
            alignment = TextAlignment.CENTER,
            isBold = true,
            width = 2,
            height = 2
        )
        if (data.storeAddress.isNotBlank()) {
            elements += TemplateElement.Text(data.storeAddress, alignment = TextAlignment.CENTER)
        }
        if (data.storePhone.isNotBlank()) {
            elements += TemplateElement.Text(data.storePhone, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Divider('=')
        elements += TemplateElement.KeyValue("No", data.invoiceNo)
        if (data.dateTime.isNotBlank()) {
            elements += TemplateElement.KeyValue("Tanggal", data.dateTime)
        }
        if (data.cashierName.isNotBlank()) {
            elements += TemplateElement.KeyValue("Kasir", data.cashierName)
        }
        elements += TemplateElement.Divider('-')

        val rows = mutableListOf<List<String>>()
        data.items.forEach { item ->
            val lineTotal = (item.price * item.qty) - item.discount
            rows += listOf(
                item.name,
                item.qty.toString(),
                formatCurrency(data.currencyPrefix, lineTotal)
            )
            if (!item.note.isNullOrBlank()) {
                rows += listOf("  * ${item.note}", "", "")
            }
        }
        elements += TemplateElement.Table(
            headers = listOf("Item", "Qty", "Subtotal"),
            weights = listOf(3, 1, 2),
            rows = rows,
            alignments = listOf(TextAlignment.LEFT, TextAlignment.CENTER, TextAlignment.RIGHT),
            autoWrap = true
        )

        elements += TemplateElement.Divider('-')
        elements += TemplateElement.KeyValue("Subtotal", formatCurrency(data.currencyPrefix, computedSubtotal))
        if (data.discount > 0) {
            elements += TemplateElement.KeyValue("Diskon", "-${formatCurrency(data.currencyPrefix, data.discount)}")
        }
        if (data.tax > 0) {
            elements += TemplateElement.KeyValue("PPN", formatCurrency(data.currencyPrefix, data.tax))
        }
        elements += TemplateElement.KeyValue("TOTAL", formatCurrency(data.currencyPrefix, computedTotal), isBold = true)
        elements += TemplateElement.Divider('-')
        elements += TemplateElement.KeyValue("Bayar (${data.paymentMethod})", formatCurrency(data.currencyPrefix, data.totalPaid))
        elements += TemplateElement.KeyValue("Kembali", formatCurrency(data.currencyPrefix, computedChange))

        if (!data.qrData.isNullOrBlank()) {
            elements += TemplateElement.Space(1)
            elements += TemplateElement.QRCode(data.qrData, size = 6, level = QRCodeLevel.M, alignment = TextAlignment.CENTER)
        }
        if (!data.barcodeData.isNullOrBlank()) {
            elements += TemplateElement.Space(1)
            elements += TemplateElement.Barcode(data.barcodeData, type = BarcodeType.CODE128, alignment = TextAlignment.CENTER)
        }
        if (data.footerMessage.isNotBlank()) {
            elements += TemplateElement.Space(1)
            elements += TemplateElement.Text(data.footerMessage, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Feed(3)
        elements += TemplateElement.Cut(full = true)
        return ReceiptTemplate(elements)
    }

    fun buildRestaurantOrder(data: RestaurantOrderData): ReceiptTemplate {
        val elements = mutableListOf<TemplateElement>()
        elements += TemplateElement.Text(
            content = data.kitchenName,
            alignment = TextAlignment.CENTER,
            isBold = true,
            width = 1,
            height = 2
        )
        elements += TemplateElement.Text(
            content = "MEJA ${data.tableNumber}",
            alignment = TextAlignment.CENTER,
            isBold = true,
            width = 2,
            height = 2
        )
        elements += TemplateElement.Text(
            content = "[ ${data.orderType.uppercase()} ]",
            alignment = TextAlignment.CENTER,
            isBold = true
        )
        elements += TemplateElement.Divider('=')
        elements += TemplateElement.KeyValue("Order", data.orderNo, isBold = true)
        if (data.serverName.isNotBlank()) {
            elements += TemplateElement.KeyValue("Pelayan", data.serverName)
        }
        if (data.dateTime.isNotBlank()) {
            elements += TemplateElement.KeyValue("Waktu", data.dateTime)
        }
        elements += TemplateElement.Divider('-')

        data.items.forEach { item ->
            elements += TemplateElement.Text(
                content = "${item.qty}x ${item.name}",
                isBold = true,
                width = 1,
                height = 2
            )
            item.modifiers.forEach { mod ->
                elements += TemplateElement.Text("   + $mod")
            }
            if (!item.notes.isNullOrBlank()) {
                elements += TemplateElement.Text("   * Note: ${item.notes}", isBold = true)
            }
        }

        if (!data.notes.isNullOrBlank()) {
            elements += TemplateElement.Divider('-')
            elements += TemplateElement.Text("CATATAN: ${data.notes}", isBold = true)
        }
        elements += TemplateElement.Divider('=')
        elements += TemplateElement.Feed(3)
        elements += TemplateElement.Cut(full = true)
        return ReceiptTemplate(elements)
    }

    fun buildQueueTicket(data: QueueTicketData): ReceiptTemplate {
        val elements = mutableListOf<TemplateElement>()
        elements += TemplateElement.Text(
            content = data.organizationName,
            alignment = TextAlignment.CENTER,
            isBold = true
        )
        if (data.serviceName.isNotBlank()) {
            elements += TemplateElement.Text(data.serviceName, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Divider('-')
        elements += TemplateElement.Space(1)
        elements += TemplateElement.Text(
            content = data.queueNumber,
            alignment = TextAlignment.CENTER,
            isBold = true,
            width = 3,
            height = 3
        )
        elements += TemplateElement.Space(1)
        elements += TemplateElement.Text(
            content = data.counterName,
            alignment = TextAlignment.CENTER,
            isBold = true
        )
        if (!data.estimatedWait.isNullOrBlank()) {
            elements += TemplateElement.Text("Estimasi Tunggu: ${data.estimatedWait}", alignment = TextAlignment.CENTER)
        }
        if (data.dateTime.isNotBlank()) {
            elements += TemplateElement.Text(data.dateTime, alignment = TextAlignment.CENTER)
        }
        if (!data.qrData.isNullOrBlank()) {
            elements += TemplateElement.Space(1)
            elements += TemplateElement.QRCode(data.qrData, size = 5, level = QRCodeLevel.L, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Divider('-')
        if (data.footerMessage.isNotBlank()) {
            elements += TemplateElement.Text(data.footerMessage, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Feed(3)
        elements += TemplateElement.Cut(full = true)
        return ReceiptTemplate(elements)
    }

    fun buildParkingTicket(data: ParkingTicketData): ReceiptTemplate {
        val elements = mutableListOf<TemplateElement>()
        elements += TemplateElement.Text(
            content = data.facilityName,
            alignment = TextAlignment.CENTER,
            isBold = true,
            width = 1,
            height = 2
        )
        elements += TemplateElement.Text("KARCIS PARKIR", alignment = TextAlignment.CENTER, isBold = true)
        elements += TemplateElement.Divider('=')
        elements += TemplateElement.Text(
            content = data.plateNumber.uppercase(),
            alignment = TextAlignment.CENTER,
            isBold = true,
            width = 2,
            height = 2
        )
        elements += TemplateElement.Divider('-')
        elements += TemplateElement.KeyValue("No. Tiket", data.ticketId)
        elements += TemplateElement.KeyValue("Gate", data.gateName)
        elements += TemplateElement.KeyValue("Kendaraan", data.vehicleType)
        elements += TemplateElement.KeyValue("Masuk", data.entryTime)
        if (data.hourlyRate.isNotBlank()) {
            elements += TemplateElement.KeyValue("Tarif", data.hourlyRate)
        }

        val barcodeValue = data.barcodeData ?: data.ticketId
        if (barcodeValue.isNotBlank()) {
            elements += TemplateElement.Space(1)
            elements += TemplateElement.Barcode(barcodeValue, type = BarcodeType.CODE128, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Divider('-')
        if (data.footerMessage.isNotBlank()) {
            elements += TemplateElement.Text(data.footerMessage, alignment = TextAlignment.CENTER)
        }
        elements += TemplateElement.Feed(3)
        elements += TemplateElement.Cut(full = true)
        return ReceiptTemplate(elements)
    }

    private fun formatCurrency(prefix: String, amount: Long): String {
        val negative = amount < 0
        val digits = kotlin.math.abs(amount).toString()
        val grouped = buildString {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) append('.')
                append(digits[i])
            }
        }
        return if (negative) "-$prefix$grouped" else "$prefix$grouped"
    }
}
