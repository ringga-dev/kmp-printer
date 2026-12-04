# API Migration and Transport Quickstart

The old `PrinterConfig` API remains supported. New code can use typed transport configs and convert them through `toPrinterConfig()`.

`PrinterConfig.connectionType` remains a `String` for compatibility. New code that still uses `PrinterConfig` directly can avoid hardcoded strings with `PrinterConnection`:

```kotlin
val config = PrinterConfig(
    name = "Kitchen Printer",
    connection = PrinterConnection.NETWORK,
    profile = PrinterProfile.MM58,
    address = "192.168.1.50"
)
```

## Modular Packages Migration

Starting from the modular architecture on `dev` (`v3` / `2.4.3-SNAPSHOT`), choose artifacts by capability:

- **`io.github.ringga-dev:kmp_printer` (`:printer:umbrella`):** All-in-one bundle exposing `core`, `esc_pos`, `cpcl`, `starprnt`, and `ui` (`Compose Multiplatform`).
- **`io.github.ringga-dev:kmp_printer-esc_pos`:** Headless receipt & label engine (ESC/POS, templates, NV logo caching, PDF/virtual renderers, TSPL labels); automatically pulls `kmp_printer-core`.
- **`io.github.ringga-dev:kmp_printer-cpcl`:** Standalone CPCL mobile label/waybill module; automatically pulls `kmp_printer-core`.
- **`io.github.ringga-dev:kmp_printer-starprnt`:** Standalone StarPRNT / Star Line POS module; automatically pulls `kmp_printer-core`.
- **`io.github.ringga-dev:kmp_printer-ui`:** Standalone Compose Multiplatform UI components; automatically pulls `kmp_printer-core`.

Because protocol DSLs are top-level Kotlin extension functions rather than methods hardcoded inside `KmpPrinter`, import them explicitly in files that call them directly:

```kotlin
import ngga.ring.printer.newCommandBuilder
import ngga.ring.printer.print
import ngga.ring.printer.printLabel
import ngga.ring.printer.printTestPage
import ngga.ring.printer.receiptService
import ngga.ring.printer.util.preview.from
import ngga.ring.printer.cpcl.printCpcl
import ngga.ring.printer.starprnt.printStarPrnt
```

Use `PrinterConnection.BLE` as a short alias for `PrinterConnection.BLUETOOTH_LE`.

## Paper Profiles

New code can use built-in printer profiles instead of repeating paper width values:

```kotlin
val mm58 = PrinterConfig(
    name = "Counter",
    connection = PrinterConnection.NETWORK,
    profile = PrinterProfile.MM58,
    address = "192.168.1.50"
)

val mm80 = PrinterConfig(
    name = "Cashier",
    connection = PrinterConnection.USB,
    profile = PrinterProfile.MM80,
    address = "USB_RAW:04B8:0202"
)
```

Profiles dan config juga menerima opsi layout (semuanya default-aman, tanpa breaking change):

```kotlin
PrinterProfile(
    paperWidth = 58,
    paperWidthDots = 384,
    characterPerLine = 32,
    leftMargin = 20,   // margin kiri (dots)
    rightMargin = 0,   // margin kanan (dots) — baru di 2.3.6
    autoCenter = false,// true = margin kiri dicerminkan ke kanan
    lineSpacing = 40   // jarak antar baris (dots), 0 = default printer — baru di 2.3.6
)
```

## Network

```kotlin
val config = NetworkPrinterConfig(
    name = "Kitchen Printer",
    host = "192.168.1.50",
    port = 9100
)

printer.print(config) {
    initialize()
    line("Network test")
    cut()
}
```

## USB

```kotlin
val config = UsbPrinterConfig(
    name = "USB Printer",
    address = "USB_RAW:04B8:0202"
)
```

Use `printer.diagnoseUsb(config.toPrinterConfig())` to get driver, permission, and udev guidance.

## Bluetooth Classic

Windows and macOS use the OS-created serial port or printer queue. Linux can use an `rfcomm` binding.

```kotlin
val windows = BluetoothClassicPrinterConfig(
    name = "Bluetooth Printer",
    osPortQueueOrMac = "COM7"
)

val linux = BluetoothClassicPrinterConfig(
    name = "Bluetooth Printer",
    osPortQueueOrMac = "AA:BB:CC:DD:EE:FF",
    linuxAutoBind = true,
    linuxRfcommDevice = "/dev/rfcomm0"
)
```

## BLE

```kotlin
val config = BlePrinterConfig(
    name = "BLE Printer",
    address = "AA:BB:CC:DD:EE:FF",
    autoDiscover = true
)
```

Android BLE supports MTU negotiation, service discovery retry, write result handling, and read/notify status where the printer exposes readable or notifiable characteristics.

## Status Query

```kotlin
val status = printer.queryStatus()
if (!status.isStatusSupported) {
    println(status.message)
}
```

Status support depends on the transport and printer firmware. Write-only BLE characteristics and OS print queues often cannot return status bytes.

## Error Handling

`PrintStatus.Error` now includes a structured `PrinterErrorCode` while keeping the old `message` field.

```kotlin
when (val status = result) {
    is PrintStatus.Error -> println("${status.code}: ${status.message}")
    else -> Unit
}
```

## Logging

```kotlin
printer.setLogger { event ->
    println("${event.level}/${event.tag}: ${event.message}")
}
```

## Hardware Integration Test

```bash
PRINTER_IT_TYPE=NETWORK
PRINTER_IT_ADDRESS=192.168.1.50
PRINTER_IT_PORT=9100
./gradlew :printer:esc_pos:jvmTest
```

The test is skipped unless `PRINTER_IT_TYPE` and `PRINTER_IT_ADDRESS` are set.

## Troubleshooting

| Symptom | Likely Cause | Action |
| --- | --- | --- |
| USB access denied | OS permission/driver missing | Run USB diagnostics and apply udev/WinUSB guidance |
| Bluetooth Classic MAC fails on JVM | JVM needs OS serial/queue, not raw MAC | Use discovery or Linux rfcomm auto-bind |
| `queryStatus()` unsupported | Transport has no readback | Check `isStatusSupported` and continue with print-only flow |
| BLE write fails | Characteristic or MTU issue | Use auto discovery, reduce chunk size, verify write characteristic |
| Printer queue prints but no status | OS queue is write-only | Use serial/network/raw USB for status where possible |
