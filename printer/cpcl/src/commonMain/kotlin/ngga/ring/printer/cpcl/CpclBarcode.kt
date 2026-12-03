package ngga.ring.printer.cpcl

/**
 * Supported 1D and 2D barcode symbologies in CPCL (`BARCODE` / `BARCODE QR`).
 */
enum class CpclBarcode(val cpclName: String) {
    CODE128("128"),
    EAN13("EAN13"),
    CODE39("39"),
    UPCA("UPCA"),
    CODABAR("CODABAR"),
    I2OF5("I2OF5"),
    QR("QR")
}
