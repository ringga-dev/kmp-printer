package ngga.ring.printer.manager

/**
 * WasmJS implementation of [PrinterPermissionManager].
 *
 * In browser environments, device access permissions are managed through
 * browser prompts at connection time.
 */
actual class PrinterPermissionManager actual constructor() {
    actual fun hasPermissions(connectionType: String): Boolean = true

    actual fun requestPermissions(connectionType: String, onResult: (Boolean) -> Unit) {
        onResult(true)
    }
}
