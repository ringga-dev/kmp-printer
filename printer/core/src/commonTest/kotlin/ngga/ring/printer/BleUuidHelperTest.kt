package ngga.ring.printer

import ngga.ring.printer.util.BleUuidHelper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BleUuidHelperTest {

    @Test
    fun expands16BitAnd32BitShortUuidsToCanonical128Bit() {
        assertEquals(
            "0000FF00-0000-1000-8000-00805F9B34FB",
            BleUuidHelper.normalizeTo128Bit("ff00")
        )
        assertEquals(
            "0000FF01-0000-1000-8000-00805F9B34FB",
            BleUuidHelper.normalizeTo128Bit("0000ff01")
        )
        assertEquals(
            "49535343-FE7D-4AE5-8FA9-9FAFD205E455",
            BleUuidHelper.normalizeTo128Bit("49535343-fe7d-4ae5-8fa9-9fafd205e455")
        )
    }

    @Test
    fun matchesShortAndFullUuidsSemantically() {
        assertTrue(BleUuidHelper.matches("FF00", "0000ff00-0000-1000-8000-00805f9b34fb"))
        assertTrue(BleUuidHelper.matches("0000FF01", "0000ff01-0000-1000-8000-00805f9b34fb"))
        assertFalse(BleUuidHelper.matches("FF00", "FF01"))
        assertFalse(BleUuidHelper.matches("invalid", "FF00"))
    }

    @Test
    fun formatsCoreBluetoothUuidStringsSafely() {
        assertEquals("FF00", BleUuidHelper.toCoreBluetoothUuidString("0000ff00-0000-1000-8000-00805f9b34fb"))
        assertEquals(
            "49535343-FE7D-4AE5-8FA9-9FAFD205E455",
            BleUuidHelper.toCoreBluetoothUuidString("49535343-fe7d-4ae5-8fa9-9fafd205e455")
        )
        assertNull(BleUuidHelper.toCoreBluetoothUuidString("not-a-uuid"))
    }

    @Test
    fun validates128BitPeripheralIdentifiers() {
        assertTrue(BleUuidHelper.isValid128BitUuid("E621E1F8-C36C-495A-93FC-0C247A3E6E5F"))
        assertFalse(BleUuidHelper.isValid128BitUuid("AA:BB:CC:DD:EE:FF"))
        assertFalse(BleUuidHelper.isValid128BitUuid(""))
    }
}
