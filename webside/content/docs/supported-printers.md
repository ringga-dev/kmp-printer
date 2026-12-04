---
title: Supported Printers
description: Query official brand & model catalogs across ESC/POS, TSPL, CPCL, and StarPRNT.
category: Protocols & UI
order: 6
prev: /docs/printing
next: /docs/printer-ui
---

Every protocol module includes an official `PrinterCatalog` implementation listing supported hardware models, paper widths, DPI, and default transports.

## Querying Catalogs

```kotlin
import ngga.ring.printer.KmpPrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.cpcl.CpclSupportedPrinters
import ngga.ring.printer.escpos.EscPosSupportedPrinters
import ngga.ring.printer.starprnt.StarPrntSupportedPrinters

// Query a specific standalone module catalog
val epsonPrinters = EscPosSupportedPrinters.byBrand("Epson")
val zq520 = CpclSupportedPrinters.findModel("ZQ520").first()
val starMpop = StarPrntSupportedPrinters.findModel("mPOP").first()

// Or query across every bundled protocol from :printer:umbrella
val allBrands = KmpPrinterCatalog.brands()
val cpclSpecs = KmpPrinterCatalog.byProtocol(PrinterProtocol.CPCL)

// Convert any SupportedPrinterSpec straight to PrinterConfig
val config = zq520.toPrinterConfig(address = "AA:BB:CC:DD:EE:FF")
```

## Included Catalogs by Module

| Catalog | Module | Covered Brands / Models |
|---|---|---|
| `EscPosSupportedPrinters` | `kmp_printer-esc_pos` | **Epson** (`TM-T82`, `TM-T82X`, `TM-T88V`, `TM-T88VI`, `TM-M30II`, `TM-P20`, `TM-P80`), **XPrinter** (`XP-58IIH`, `XP-58IIL`, `XP-80C`, `XP-N160II`, `XP-Q200`, `XP-P300`), **Bixolon** (`SRP-350III`, `SRP-350plusIII`, `SRP-275III`), **Rongta** (`RP58`, `RP80`, `RP326`, `RPP200`), **Panda** (`PRJ-58D`, `PRJ-80B`, `PRJ-R58B`), **Zjiang** (`ZJ-5802`, `ZJ-5805`, `ZJ-8001`, `ZJ-8330`), **Sunmi** (`InnerPrinter 58mm/80mm`, `NT310`), **Eppos** (`EP5802AI`, `EP-RPP02N`, `EP802`) |
| `TsplSupportedPrinters` | `kmp_printer-esc_pos` | **TSC** (`TTP-244 Pro`, `TE200`), **XPrinter** (`XP-365B`, `XP-420B`, `XP-470B`), **Gprinter** (`GP-1324D`), **HPRT** (`N41`), **Panda** (`PRJ-L80`) |
| `CpclSupportedPrinters` | `kmp_printer-cpcl` | **Zebra** (`ZQ310`, `ZQ320`, `ZQ510`, `ZQ511`, `ZQ520`, `ZQ521`, `ZQ610`, `ZQ620`, `iMZ220`, `iMZ320`), **Bixolon** (`SPP-R200III`, `SPP-R310`, `SPP-R410`, `XM7-20`, `XM7-40`), **HPRT** (`HM-A300`, `HM-T300`, `HM-E200`, `HM-E300`), **TSC** (`Alpha-2R`, `Alpha-3R`, `Alpha-4L`), **Rongta** (`RPP300`, `RPP320`), **Panda** (`PRJ-CX58B`, `PRJ-CX80B`) |
| `StarPrntSupportedPrinters` | `kmp_printer-starprnt` | **Star Micronics** (`TSP100III`, `TSP100IV`, `TSP650II`, `TSP700II`, `TSP800II`, `mPOP`, `mC-Print2`, `mC-Print3`, `SM-S230i`, `SM-L200`, `SM-L300`, `SM-T300i`, `SP700`) |
| `KmpPrinterCatalog` | `kmp_printer` (`umbrella`) | Aggregator uniting all 4 protocol catalogs above |
