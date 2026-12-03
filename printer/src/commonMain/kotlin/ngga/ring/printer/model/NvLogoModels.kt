package ngga.ring.printer.model

import ngga.ring.printer.util.escpos.NVGraphicsHelper

/**
 * Print scaling mode for cached Non-Volatile (NV) logos (`FS p` and `GS ( L`).
 */
enum class NvImageMode(val code: Int) {
    NORMAL(0),
    DOUBLE_WIDTH(1),
    DOUBLE_HEIGHT(2),
    QUADRUPLE(3)
}

/**
 * Storage protocol used when defining and recalling NV logos in printer flash memory.
 */
enum class NvStorageMode {
    /** Classic ESC/POS NV bit image (`FS q` / `FS p`). Widest compatibility on thermal receipt printers. */
    LEGACY_FS,

    /** Modern ESC/POS download/NV graphics (`GS ( L`). Supported on newer Epson-compatible printers. */
    GS_L,

    /** Bypasses flash storage and prints the cached bitonal raster directly (`GS v 0`). */
    RASTER_FALLBACK
}

/**
 * In-memory cached bitonal logo entry for a registered NV logo slot.
 *
 * Used both as a fast client-side reference and as an automatic raster (`GS v 0`)
 * fallback when printer firmware does not support NV RAM flash storage.
 */
data class NvCachedLogo(
    val key: Int,
    val rasterBytes: ByteArray,
    val width: Int,
    val height: Int,
    val storageMode: NvStorageMode = NvStorageMode.LEGACY_FS,
    val nvSupported: Boolean = true
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NvCachedLogo) return false
        return key == other.key &&
            width == other.width &&
            height == other.height &&
            storageMode == other.storageMode &&
            nvSupported == other.nvSupported &&
            rasterBytes.contentEquals(other.rasterBytes)
    }

    override fun hashCode(): Int {
        var result = key
        result = 31 * result + rasterBytes.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + storageMode.hashCode()
        result = 31 * result + nvSupported.hashCode()
        return result
    }
}

/**
 * Helper mapping a numeric logo key (`1..255`) to deterministic 2-byte `GS ( L` key codes.
 */
internal fun nvKeyCodes(key: Int): Pair<Int, Int> {
    return NVGraphicsHelper.keyCodesForSlot(key)
}
