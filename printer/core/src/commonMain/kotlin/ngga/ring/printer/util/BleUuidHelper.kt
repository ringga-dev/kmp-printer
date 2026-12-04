package ngga.ring.printer.util

/**
 * Normalizes and compares Bluetooth Low Energy (BLE) GATT UUIDs across
 * 16-bit (`"FF00"`), 32-bit (`"0000FF00"`), and full 128-bit formats.
 */
object BleUuidHelper {
    private const val BLUETOOTH_BASE_SUFFIX = "-0000-1000-8000-00805F9B34FB"
    private val HEX_REGEX = Regex("^[0-9A-Fa-f]+$")
    private val FULL_UUID_REGEX =
        Regex("^[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}$")

    /**
     * Expands 16-bit and 32-bit Bluetooth SIG short UUIDs to canonical uppercase
     * 128-bit UUID strings, or uppercases an existing valid 128-bit UUID.
     * Returns `null` if [rawUuid] is blank or not a valid hex/UUID string.
     */
    fun normalizeTo128Bit(rawUuid: String?): String? {
        val trimmed = rawUuid?.trim()?.uppercase().orEmpty()
        if (trimmed.isEmpty()) return null

        if (FULL_UUID_REGEX.matches(trimmed)) {
            return trimmed
        }

        if ((trimmed.length == 4 || trimmed.length == 8) && HEX_REGEX.matches(trimmed)) {
            val padded = trimmed.padStart(8, '0')
            return "$padded$BLUETOOTH_BASE_SUFFIX"
        }

        return null
    }

    /**
     * Returns the shortest canonical representation suitable for CoreBluetooth
     * `CBUUID.UUIDWithString(...)`: 16-bit UUIDs stay 4 hex digits when they match
     * the standard Bluetooth Base UUID (`0000XXXX-0000-1000-8000-00805F9B34FB`),
     * otherwise the full 128-bit uppercase UUID is returned.
     */
    fun toCoreBluetoothUuidString(rawUuid: String?): String? {
        val full = normalizeTo128Bit(rawUuid) ?: return null
        return if (full.startsWith("0000") && full.endsWith(BLUETOOTH_BASE_SUFFIX)) {
            full.substring(4, 8)
        } else {
            full
        }
    }

    /**
     * Compares two BLE UUIDs semantically (e.g. `"FF00"` matches
     * `"0000ff00-0000-1000-8000-00805f9b34fb"`).
     */
    fun matches(first: String?, second: String?): Boolean {
        val a = normalizeTo128Bit(first) ?: return false
        val b = normalizeTo128Bit(second) ?: return false
        return a == b
    }

    /**
     * Checks whether [rawUuid] is a syntactically valid 128-bit UUID
     * (such as an iOS CoreBluetooth peripheral identifier `NSUUID`).
     */
    fun isValid128BitUuid(rawUuid: String?): Boolean {
        val trimmed = rawUuid?.trim().orEmpty()
        return FULL_UUID_REGEX.matches(trimmed)
    }
}
