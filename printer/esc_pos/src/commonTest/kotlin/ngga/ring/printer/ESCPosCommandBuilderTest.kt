package ngga.ring.printer

import ngga.ring.printer.util.escpos.ESCPosCommandBuilder
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.model.QRCodeLevel
import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.model.PrintQuality
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import kotlin.test.Test
import kotlin.test.assertTrue

class ESCPosCommandBuilderTest {

    @Test
    fun testInitialize() {
        val builder = ESCPosCommandBuilder().initialize()
        val bytes = builder.build()
        // ESC @ is 1B 40
        assertTrue(bytes.size >= 2)
        assertTrue(bytes[0] == 0x1B.toByte())
        assertTrue(bytes[1] == 0x40.toByte())
    }

    @Test
    fun testBeep() {
        val builder = ESCPosCommandBuilder().beep(3, 2)
        val bytes = builder.build()
        // ESC ( A 02 00 03 02 -> 1B 28 41 02 00 03 02
        val expected = byteArrayOf(0x1B, 0x28, 0x41, 0x02, 0x00, 0x03, 0x02)
        assertTrue(bytes.contentEquals(expected))
    }

    @Test
    fun testQRCodeLevel() {
        val builder = ESCPosCommandBuilder().qrCode("test", level = QRCodeLevel.H)
        val bytes = builder.build()
        // Find the error correction level byte (51 for Level H)
        // 1D 28 6B 03 00 31 45 n
        var found = false
        for (i in 0 until bytes.size - 7) {
            if (bytes[i] == 0x1D.toByte() && bytes[i+1] == 0x28.toByte() && 
                bytes[i+2] == 0x6B.toByte() && bytes[i+5] == 0x31.toByte() && 
                bytes[i+6] == 0x45.toByte()) {
                if (bytes[i+7] == 51.toByte()) {
                    found = true
                    break
                }
            }
        }
        assertTrue(found, "QR Code Level H byte (51) not found in expected sequence")
    }

    @Test
    fun testPrintDensity() {
        val bytes = ESCPosCommandBuilder().setPrintDensity(99).build()
        val expected = byteArrayOf(0x12, 0x23, 0x0F)
        assertTrue(bytes.contentEquals(expected))
    }

    @Test
    fun testHeatConfig() {
        val bytes = ESCPosCommandBuilder().setHeatConfig(dots = 11, time = 120, interval = 40).build()
        val expected = byteArrayOf(0x1B, 0x37, 0x0B, 0x78, 0x28)
        assertTrue(bytes.contentEquals(expected))
    }

    @Test
    fun testPrintQualityDark() {
        val bytes = ESCPosCommandBuilder().printQuality(PrintQuality.Dark).build()
        val expected = byteArrayOf(0x12, 0x23, 0x0F, 0x1B, 0x37, 0x0B, 0x78, 0x28)
        assertTrue(bytes.contentEquals(expected))
    }

    @Test
    fun testWithBoldMarksPreviewBlocksBold() {
        val builder = ESCPosCommandBuilder()
        builder.withBold {
            segmentedLine("TOTAL", "Rp 10.000")
        }

        val keyValue = builder.buildPreview()
            .filterIsInstance<PreviewBlock.KeyValue>()
            .single()
        assertTrue(keyValue.isBold, "Preview block inside withBold must be marked bold")
    }

    @Test
    fun testBarcodeAndQrUseConfiguredCharset() {
        val bytes = ESCPosCommandBuilder(ESCPosConfig(charset = "GBK"))
            .barcode("中")
            .qrCodeNative("中", center = false)
            .build()

        // GBK encodes '中' as D6 D0; UTF-8 would be E4 B8 AD.
        val gbk = byteArrayOf(0xD6.toByte(), 0xD0.toByte())
        val utf8 = byteArrayOf(0xE4.toByte(), 0xB8.toByte(), 0xAD.toByte())

        assertTrue(countOccurrences(bytes, gbk) >= 2, "Barcode and QR payload must use the configured GBK charset")
        assertTrue(countOccurrences(bytes, utf8) == 0, "No payload should leak UTF-8 when GBK is configured")
    }

    @Test
    fun testFromPrinterConfigThreadsCharsetNameAndAppliesCodePage() {
        val config = PrinterConfig(
            name = "Test",
            connectionType = PrinterConnection.VIRTUAL.value,
            charsetName = "GBK",
            escPosCodePage = 0x16
        )
        val bytes = ESCPosCommandBuilder.fromPrinterConfig(config)
            .initialize()
            .barcode("中")
            .build()

        // Byte-level charset comes from PrinterConfig.charsetName (GBK -> D6 D0).
        assertTrue(countOccurrences(bytes, byteArrayOf(0xD6.toByte(), 0xD0.toByte())) >= 1)
        assertTrue(countOccurrences(bytes, byteArrayOf(0xE4.toByte(), 0xB8.toByte(), 0xAD.toByte())) == 0)
        // Hardware code page from PrinterConfig.escPosCodePage applied via ESC t n.
        assertTrue(countOccurrences(bytes, byteArrayOf(0x1B, 0x74, 0x16)) >= 1, "ESC t 0x16 should be emitted")
    }

    @Test
    fun testDefaultEscPosCodePageZeroEmitsNoCodePageCommand() {
        val config = PrinterConfig(name = "Test", connectionType = PrinterConnection.VIRTUAL.value)
        val bytes = ESCPosCommandBuilder.fromPrinterConfig(config).initialize().build()
        assertTrue(countOccurrences(bytes, byteArrayOf(0x1B, 0x74)) == 0, "No ESC t when escPosCodePage == 0")
    }

    private fun countOccurrences(source: ByteArray, target: ByteArray): Int {
        if (target.isEmpty() || source.size < target.size) return 0
        var count = 0
        for (start in 0..source.size - target.size) {
            var matches = true
            for (offset in target.indices) {
                if (source[start + offset] != target[offset]) {
                    matches = false
                    break
                }
            }
            if (matches) count++
        }
        return count
    }
}
