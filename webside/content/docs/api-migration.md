---
title: API Migration
description: Move from monolithic kmp_printer or PrinterConfig to modular packages and typed configs.
category: Migration & Setup
order: 8
prev: /docs/printer-ui
next: /docs/os-setup
---

## Legacy API

`PrinterConfig` remains supported and source-compatible.

```kotlin
val config = PrinterConfig(
    name = "Receipt Printer",
    connectionType = "NETWORK",
    address = "192.168.1.50"
)
```

New code can avoid hardcoded strings and paper values:

```kotlin
val config = PrinterConfig(
    name = "Receipt Printer",
    connection = PrinterConnection.NETWORK,
    profile = PrinterProfile.MM58,
    address = "192.168.1.50"
)
```

`PrinterConnection.BLE` is available as a short alias for `PrinterConnection.BLUETOOTH_LE`.

## Typed Configs

```kotlin
val network = NetworkPrinterConfig("Kitchen", "192.168.1.50")
val usb = UsbPrinterConfig("USB", "USB_RAW:04B8:0202")
val classic = BluetoothClassicPrinterConfig("BT", "COM7")
val ble = BlePrinterConfig("BLE", "AA:BB:CC:DD:EE:FF")
```

Typed configs can be passed directly to `KmpPrinter.print` and `KmpPrinter.printRaw`.

```kotlin
printer.print(network) {
    line("Typed config")
    cut()
}
```

## Factory Helpers

`PrinterConfigs` provides non-breaking helpers for apps that still prefer `PrinterConfig`.

```kotlin
val config = PrinterConfigs.bluetoothClassicLinuxRfcomm(
    name = "BT Printer",
    macAddress = "AA:BB:CC:DD:EE:FF"
)
```

## Modular Artifacts

You can use the all-in-one umbrella or pick standalone modules depending on your app:

- `io.github.ringga-dev:kmp_printer` — Umbrella (`core` + `esc_pos` + `cpcl` + `starprnt` + `ui`)
- `io.github.ringga-dev:kmp_printer-esc_pos` — Headless ESC/POS & TSPL engine + `kmp_printer-core`
- `io.github.ringga-dev:kmp_printer-cpcl` — CPCL mobile label/waybill engine + `kmp_printer-core`
- `io.github.ringga-dev:kmp_printer-starprnt` — StarPRNT POS engine + `kmp_printer-core`
- `io.github.ringga-dev:kmp_printer-ui` — Compose Multiplatform UI components + `kmp_printer-core`

Import protocol DSL extensions directly where used:

```kotlin
import ngga.ring.printer.newCommandBuilder
import ngga.ring.printer.print
import ngga.ring.printer.printLabel
import ngga.ring.printer.printTestPage
import ngga.ring.printer.cpcl.printCpcl
import ngga.ring.printer.starprnt.printStarPrnt
```
