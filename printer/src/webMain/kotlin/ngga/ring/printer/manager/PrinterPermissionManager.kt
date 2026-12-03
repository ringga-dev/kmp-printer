package ngga.ring.printer.manager

/**
 * Web (JS & WasmJS) implementation of [PrinterPermissionManager].
 *
 * In browser environments, device access permissions are managed via browser
 * prompts triggered when opening WebUSB, Web Serial, or Web Bluetooth sessions.
 */
actual class PrinterPermissionManager actual constructor() {
    actual fun hasPermissions(connectionType: String): Boolean = true

    actual fun requestPermissions(connectionType: String, onResult: (Boolean) -> Unit) {
        onResult(true)
    }
}
