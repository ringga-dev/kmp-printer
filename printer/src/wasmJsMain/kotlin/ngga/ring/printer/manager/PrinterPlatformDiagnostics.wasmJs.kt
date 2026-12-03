package ngga.ring.printer.manager

import ngga.ring.printer.model.PrinterBleDiagnostic
import ngga.ring.printer.model.PrinterBleFailureReason
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType
import ngga.ring.printer.model.PrinterPlatformReport
import ngga.ring.printer.model.PrinterSerialDiagnostic
import ngga.ring.printer.model.PrinterSerialFailureReason
import ngga.ring.printer.model.PrinterTransportCapability
import ngga.ring.printer.model.PrinterUsbDiagnostic
import ngga.ring.printer.model.PrinterUsbFailureReason

actual class PrinterPlatformDiagnostics actual constructor() {
    actual fun getReport(): PrinterPlatformReport {
        return PrinterPlatformReport(
            platformName = "WasmJS Browser",
            osName = "Browser",
            capabilities = listOf(
                capability(PrinterConnectionType.BLUETOOTH_LE, supported = false, native = false, discovery = false),
                capability(PrinterConnectionType.USB, supported = false, native = false, discovery = false),
                capability(PrinterConnectionType.SERIAL, supported = false, native = false, discovery = false),
                capability(PrinterConnectionType.NETWORK, supported = false, native = false, discovery = false),
                capability(PrinterConnectionType.VIRTUAL, supported = true, native = true, discovery = true)
            ),
            notes = listOf(
                "WasmJS currently provides virtual printing, command building, charset encoding, and virtual preview.",
                "Browser hardware bindings (WebUSB/WebSerial/WebBluetooth) are not yet enabled in WasmJS; use the JS target for direct browser hardware printing."
            )
        )
    }

    actual fun troubleshootingHint(connectionType: String): String {
        return when (PrinterConnectionType.normalize(connectionType)) {
            PrinterConnectionType.USB -> "WebUSB bindings are not yet enabled in the WasmJS target; use the JS target or virtual printing."
            PrinterConnectionType.SERIAL -> "Web Serial bindings are not yet enabled in the WasmJS target; use the JS target or virtual printing."
            PrinterConnectionType.BLUETOOTH,
            PrinterConnectionType.BLUETOOTH_LE -> "Web Bluetooth bindings are not yet enabled in the WasmJS target; use the JS target or virtual printing."
            PrinterConnectionType.NETWORK -> "Browsers cannot open raw TCP sockets; raw network printing is unsupported."
            PrinterConnectionType.VIRTUAL -> "Virtual printing is supported on WasmJS."
            else -> "No WasmJS-specific troubleshooting hint available."
        }
    }

    actual fun diagnoseUsb(config: PrinterConfig): PrinterUsbDiagnostic {
        return PrinterUsbDiagnostic(
            deviceFound = false,
            canOpen = false,
            canClaimInterface = false,
            failureReason = PrinterUsbFailureReason.UNSUPPORTED_PLATFORM,
            message = "WasmJS WebUSB bindings are not enabled yet.",
            suggestedFix = troubleshootingHint(PrinterConnectionType.USB)
        )
    }

    actual fun diagnoseBle(config: PrinterConfig): PrinterBleDiagnostic {
        return PrinterBleDiagnostic(
            adapterAvailable = false,
            deviceFound = false,
            serviceFound = false,
            writableCharacteristicFound = false,
            failureReason = PrinterBleFailureReason.UNSUPPORTED_PLATFORM,
            message = "WasmJS Web Bluetooth bindings are not enabled yet.",
            suggestedFix = troubleshootingHint(PrinterConnectionType.BLUETOOTH_LE)
        )
    }

    actual fun diagnoseSerial(config: PrinterConfig): PrinterSerialDiagnostic {
        return PrinterSerialDiagnostic(
            portFound = false,
            canOpen = false,
            canWrite = false,
            failureReason = PrinterSerialFailureReason.UNSUPPORTED_PLATFORM,
            message = "WasmJS Web Serial bindings are not enabled yet.",
            suggestedFix = troubleshootingHint(PrinterConnectionType.SERIAL)
        )
    }

    private fun capability(
        type: String,
        supported: Boolean,
        native: Boolean,
        discovery: Boolean
    ): PrinterTransportCapability {
        return PrinterTransportCapability(type, supported, native, discovery)
    }
}
