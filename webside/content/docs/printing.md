---
title: Printing
description: Build ESC/POS receipts, TSPL labels, CPCL waybills, StarPRNT POS jobs, and monitor status.
category: Protocols & UI
order: 5
prev: /docs/diagnostics
next: /docs/supported-printers
---

## Receipt DSL

```kotlin
printer.print(config) {
    initialize()
    alignCenter()
    bold(true)
    line("STORE RECEIPT")
    bold(false)
    divider()
    alignLeft()
    tableRow(listOf("Coffee", "1", "25.000"), listOf(2, 1, 1))
    feed(3)
    cut()
}
```

## Raw Bytes

```kotlin
val bytes = printer.newCommandBuilder(config)
    .initialize()
    .line("Raw ESC/POS")
    .cut()
    .build()

printer.printRaw(config, bytes).collect { status ->
    when (status) {
        is PrintStatus.Error -> println("${status.code}: ${status.message}")
        else -> println(status)
    }
}
```

## Status

```kotlin
printer.monitorStatus(config).collect { status ->
    if (!status.isStatusSupported) {
        println(status.message)
    }
}
```

Transport queues and write-only BLE characteristics usually cannot return printer status.

## Typed Devices & Factory

```kotlin
// Inisialisasi device secara strongly-typed
val kitchenDevice = PrinterDevices.network("Kitchen", host = "192.168.1.200", port = 9100)
val cashierUsb = PrinterDevices.usb("Cashier", "USB_RAW:04B8:0202")
val portableBt = PrinterDevices.bluetooth("RPP02N", "00:11:22:33:44:55")

// Cetak langsung dengan Device & Profile
printer.print(kitchenDevice, profile = PrinterProfile.MM80) {
    line("KITCHEN ORDER #42")
    cut()
}
```

## Multi-Printer Sessions

Gunakan `PrinterSession` untuk aplikasi kasir yang berkomunikasi ke banyak printer secara paralel:

```kotlin
val cashierSession = printer.openSession(cashierUsb)
val kitchenSession = printer.openSession(kitchenDevice)

cashierSession.print { line("Kasir Struk") }
kitchenSession.print { line("Dapur Order") }
```

## TSPL Label Printing (Stiker & Barcode)

Cetak label stiker menggunakan TSPL DSL:

```kotlin
printer.printLabel(cashierUsb, widthMm = 40.0, heightMm = 30.0) {
    direction(0)
    text(x = 10, y = 10, content = "PRODUK A", font = "3")
    barcode(x = 10, y = 45, data = "12345678", type = "128", height = 40)
    qrcode(x = 200, y = 45, data = "https://example.com")
    print(sets = 1, copies = 1)
}
```

## Arabic & RTL Shaping

```kotlin
printer.print(portableBt) {
    lineArabic("شكرا لزيارتكم")
    cut()
}
```

## Print Quality

Thermal output darkness depends on density, heat, power supply, paper quality, and printer firmware. KmpPrinter includes best-effort helpers for common ESC/POS-compatible density and heat commands:

```kotlin
printer.print(config) {
    printQuality(PrintQuality.Dark)
    line("Darkness test")
    cut()
}
```

Some printers ignore these commands or use vendor-specific alternatives. If output stays gray, check the adapter rating, thermal paper, printer head, and hardware density settings.

## CPCL Mobile Waybills (`:printer:cpcl`)

Build shipping labels and courier receipts for Zebra, Bixolon, HPRT, and TSC mobile CPCL printers:

```kotlin
import ngga.ring.printer.cpcl.CpclBarcode
import ngga.ring.printer.cpcl.printCpcl

printer.printCpcl(config, heightDots = 600, copies = 1) {
    pageWidth(576)
    setBold(1)
    text(x = 24, y = 24, font = 7, size = 1, data = "EXPRESS WAYBILL")
    setBold(0)
    line(x0 = 24, y0 = 64, x1 = 552, y1 = 64, width = 3)
    barcode(x = 24, y = 84, type = CpclBarcode.CODE128, data = "EXP99210", height = 80)
    qrCode(x = 390, y = 220, data = "https://track.example/EXP99210", size = 5)
    box(x0 = 24, y0 = 200, x1 = 552, y1 = 460, width = 2)
}
```

## StarPRNT POS Receipts (`:printer:starprnt`)

Print receipts, 1D/QR codes, raster bitmaps, and kick the cash drawer on Star Micronics printers:

```kotlin
import ngga.ring.printer.starprnt.StarPrntBarcode
import ngga.ring.printer.starprnt.printStarPrnt

printer.printStarPrnt(config) {
    alignCenter()
    bold(true)
    textSize(width = 2, height = 2)
    line("STAR CAFE POS")
    textSize(1, 1)
    bold(false)
    divider('=')
    segmentedLine("2x Americano", "Rp 50.000")
    barcode("ORD-2026", type = StarPrntBarcode.CODE128)
    qrCode("https://pos.example/ORD-2026", cellSize = 4)
    cut(full = true)
    openCashDrawer(pin = 0)
}
```

## Markdown & Mini-HTML Receipts (`:printer:esc_pos`)

Render formatted Markdown or mini-HTML directly into ESC/POS commands:

```kotlin
import ngga.ring.printer.util.markup.html
import ngga.ring.printer.util.markup.markdown

printer.print(config) {
    initialize()
    markdown(
        """
        # COFFEE HOUSE
        ---
        | Item | Qty | Total |
        | --- | :-: | ---: |
        | Espresso | 2 | 44.000 |
        ---
        **Total:** Rp 44.000
        """.trimIndent()
    )
    html("<center><p>Status: <b>LUNAS</b></p></center>")
    feed(3)
    cut()
}
```

## Multi-Protocol Preview, Status & Persistent Queue

- **Virtual Preview**: `ESCPosCommandBuilder.preview()`, `TsplCommandBuilder.preview()`, `CpclCommandBuilder.preview()`, and `StarPrntCommandBuilder.preview()` produce a unified `PreviewResult`.
- **Protocol Status Queries**: `PrinterStatusMonitor.queryStatus(connector, PrinterProtocol.TSPL)` (supports `ESC_POS`, `TSPL`, `CPCL`, and `STAR_PRNT`).
- **Crash-Safe Offline Queue (JVM & Android)**: Pass `FilePrintJobStore(queueDir)` to `printer.openSession(config, jobStore)` so queued jobs survive app restarts.
