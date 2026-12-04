# 🖨️ KmpPrinter

**Kotlin Multiplatform Thermal Printing Library (ESC/POS, TSPL, CPCL, StarPRNT & Compose UI)**

[![GitHub Release](https://img.shields.io/github/v/release/ringga-dev/kmp-printer?style=flat&logo=github&color=blue)](https://github.com/ringga-dev/kmp-printer/releases)
[![License](https://img.shields.io/github/license/ringga-dev/kmp-printer?style=flat&color=green)](LICENSE)
[![GitHub Stars](https://img.shields.io/github/stars/ringga-dev/kmp-printer?style=flat&logo=github)](https://github.com/ringga-dev/kmp-printer/stargazers)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-blueviolet?style=flat&logo=kotlin)](https://kotlinlang.org)
[![CI](https://img.shields.io/github/actions/workflow/status/ringga-dev/kmp-printer/ci.yml?style=flat&logo=githubactions&label=CI)](https://github.com/ringga-dev/kmp-printer/actions/workflows/ci.yml)

A modular Kotlin Multiplatform printing suite for printer discovery, transport connections, **ESC/POS**, **TSPL**, **CPCL**, **StarPRNT**, status monitoring, and adaptive **Compose Multiplatform UI** — across **Android, iOS, JVM/Desktop, JS, and WasmJS**.


---

## ✨ Features

- ✅ **Modular Artifacts** — Install all-in-one `kmp_printer` or standalone modules (`esc_pos`, `cpcl`, `starprnt`, `ui`) sharing `kmp_printer-core`
- ✅ **Multiplatform** — Android, iOS, JVM/Desktop, JS, WasmJS
- ✅ **Multiple Transports** — Bluetooth Classic, BLE, USB, Network TCP, Serial, Virtual
- ✅ **Multi-Protocol Builders** — ESC/POS receipts/templates, TSPL labels, CPCL courier waybills, and StarPRNT / Star Line Mode POS
- ✅ **Built-in Printer Catalogs** — Official brand & model specs (`Epson`, `XPrinter`, `Bixolon`, `Zebra`, `HPRT`, `Star Micronics`, `TSC`, `Sunmi`, etc.)
- ✅ **Flow-based Discovery** — Reactive printer scanning via Kotlin coroutines
- ✅ **Status Monitoring** — Real-time paper out, cover open, error detection
- ✅ **Chunked Sending & Concurrency** — Buffer-safe chunked dispatch with mutex protection
- ✅ **Preview & File Rendering** — Virtual receipt preview, Compose UI components, image & PDF printing
- ✅ **MIT Licensed** — Free for commercial and personal use

---

## 📦 Modular Packages

| Artifact | Purpose | Pulls Automatically |
|---|---|---|
| `io.github.ringga-dev:kmp_printer` | All-in-one umbrella (all protocols + Compose UI + `KmpPrinterCatalog`) | All 5 submodules below |
| `io.github.ringga-dev:kmp_printer-esc_pos` | ESC/POS receipts, templates, NV logo caching, PDF/virtual rendering, TSPL labels | `kmp_printer-core` |
| `io.github.ringga-dev:kmp_printer-cpcl` | CPCL mobile label & shipping waybill commands (`printCpcl`, `CpclCommandBuilder`) | `kmp_printer-core` |
| `io.github.ringga-dev:kmp_printer-starprnt` | Star Micronics POS commands (`printStarPrnt`, `StarPrntCommandBuilder`) | `kmp_printer-core` |
| `io.github.ringga-dev:kmp_printer-ui` | Compose Multiplatform discovery, badge, card & receipt preview components | `kmp_printer-core` |
| `io.github.ringga-dev:kmp_printer-core` | Transports, `KmpPrinter`, `PrinterSession`, diagnostics, image/charset helpers | — |

---

## 📱 Platform Support

| Platform | Bluetooth Classic | BLE | USB | Network TCP | Status Query |
|---|---|---|---|---|---|
| **Android** | ✅ | ✅ | ✅ | ✅ | ✅ |
| **iOS** | ❌ | ✅ | ❌ | ✅ | ✅ |
| **JVM/Desktop** | ✅ OS serial/queue | ✅ BlueZ helper | ✅ raw USB/serial | ✅ | ⚠️ Transport dependent |
| **Web (JS / WasmJS)** | ❌ Not supported | ✅ (Chrome WebBLE) | ✅ (WebUSB) | ❌ Not supported | ⚠️ Browser dependent |

> Support depends on printer firmware, OS APIs, browser capabilities, and hardware transport. See [Transport Support](docs/TRANSPORT_SUPPORT.md) for details.

---

## 🚀 Quick Start

### 1. Add Repository

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://raw.githubusercontent.com/ringga-dev/kmp-printer/maven-repo")
        }
        // Optional: dev snapshot channel (`2.4.3-SNAPSHOT`)
        maven {
            url = uri("https://raw.githubusercontent.com/ringga-dev/kmp-printer/maven-repo-dev")
        }
    }
}
```

### 2. Add Dependency

```kotlin
// build.gradle.kts
kotlin {
    sourceSets {
        commonMain.dependencies {
            // Option A — All-in-one Umbrella (ESC/POS, TSPL, CPCL, StarPRNT + Compose UI)
            implementation("io.github.ringga-dev:kmp_printer:2.4.2")

            // Option B — Modular installation (each pulls kmp_printer-core automatically)
            implementation("io.github.ringga-dev:kmp_printer-esc_pos:2.4.2")   // ESC/POS & TSPL receipt/label
            implementation("io.github.ringga-dev:kmp_printer-cpcl:2.4.2")      // CPCL mobile label / expedition
            implementation("io.github.ringga-dev:kmp_printer-starprnt:2.4.2")  // Star Micronics POS
            implementation("io.github.ringga-dev:kmp_printer-ui:2.4.2")        // Compose Multiplatform UI only
        }
    }
}
```

> **Dev Snapshot (`dev` branch):** Gunakan `https://raw.githubusercontent.com/ringga-dev/kmp-printer/maven-repo-dev` dengan versi `2.4.3-SNAPSHOT` (lihat `Dev Snapshot CI/CD` untuk build `dev` terbaru).

> **Maven users:**
> ```xml
> <!-- All-in-one Umbrella -->
> <dependency>
>     <groupId>io.github.ringga-dev</groupId>
>     <artifactId>kmp_printer</artifactId>
>     <version>2.4.2</version>
> </dependency>
>
> <!-- Or install standalone submodules (esc_pos / cpcl / starprnt / ui) -->
> <dependency>
>     <groupId>io.github.ringga-dev</groupId>
>     <artifactId>kmp_printer-esc_pos</artifactId>
>     <version>2.4.2</version>
> </dependency>
> ```
> *Available on Maven Central — no extra repository needed.*

### 3. Print Your First Receipt

```kotlin
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.model.PrinterConfig

val printer = KmpPrinter()
val config = PrinterConfig(
    name = "Receipt Printer",
    connectionType = "NETWORK",
    address = "192.168.1.50",
    port = 9100,
    characterPerLine = 32,
    paperWidth = 58
)

printer.print(config) {
    alignCenter()
    bold(true)
    line("☕ COFFEE SHOP")
    bold(false)
    divider()
    tableRow(listOf("Americano", "2", "6.00"), listOf(2, 1, 1))
    tableRow(listOf("Latte", "1", "4.50"), listOf(2, 1, 1))
    divider()
    line("Total: $10.50", align = "RIGHT")
    feed(1)
    qrCodeNative("https://example.com", center = true)
    feed(3)
    cut()
}.collect { status -> println(status) }
```

---

## 🧩 Usage Examples

### 📋 Receipt Builder DSL

```kotlin
printer.print(config) {
    setCharset(PrinterCharset.USA_EUROPE)
    alignCenter()
    image(myBitmap, center = true)
    feed(2)
    bold(true)
    fontSize(2)
    line("HEADER")
    fontSize(1)
    bold(false)
    divider('=')
    table(listOf("Item", "Qty", "Price"), listOf(2, 1, 1))
    tableRow(listOf("Product 1", "3", "9.99"), listOf(2, 1, 1))
    barcode("123456789012", type = BarcodeType.EAN13)
    feed(2)
    cut()
}
```

### 📱 Typed Devices & Discovery (`PrinterDevice`)

Mendukung model `PrinterDevice` yang strongly-typed per tipe koneksi (`Bluetooth`, `Ble`, `Usb`, `Network`, `Serial`, `Virtual`):

```kotlin
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.model.PrinterDevices
import ngga.ring.printer.model.PrinterProfile

// 1. Scan / Discovery Otomatis
printer.discoverDevices(PrinterConnection.BLUETOOTH).collect { devices ->
    devices.forEach { device ->
        println("Device: ${device.name} - ${device.address}")
    }
}

// 2. Inisialisasi Manual via Factory
val cashierUsb = PrinterDevices.usb("Epson TM-T82", "USB_RAW:04B8:0202")
val kitchenNet = PrinterDevices.network("Kitchen", host = "192.168.1.200", port = 9100)
val portableBt = PrinterDevices.bluetooth("RPP02N", "00:11:22:33:44:55")

// 3. Cetak langsung dengan Device & Profile
printer.print(kitchenNet, profile = PrinterProfile.MM80) {
    line("ORDER #102")
    cut()
}
```

### ⚡ Multi-Printer Parallel Sessions (`PrinterSession`)

Untuk aplikasi POS yang mencetak ke banyak printer secara bersamaan tanpa saling memutus koneksi:

```kotlin
val cashierSession = printer.openSession(PrinterDevices.usb("Kasir", "USB_RAW:04B8:0202"))
val kitchenSession = printer.openSession(PrinterDevices.network("Dapur", "192.168.1.200"))

// Cetak paralel ke kasir dan dapur
cashierSession.print { line("Struk Pembayaran") }
kitchenSession.print { line("Pesanan Dapur") }
```

### 🏷️ TSPL Label Printing (Stiker & Barcode)

Dukungan pembuatan stiker label thermal (TSC/TSPL protocol di `:printer:esc_pos`):

```kotlin
import ngga.ring.printer.printLabel

printer.printLabel(cashierUsb, widthMm = 40.0, heightMm = 30.0) {
    direction(0)
    text(x = 10, y = 10, content = "PRODUK UTAMA", font = "3")
    barcode(x = 10, y = 45, data = "89912345678", type = "128", height = 40)
    qrcode(x = 200, y = 45, data = "https://example.com")
    print(sets = 1, copies = 1)
}
```

### 🚚 CPCL Mobile Waybill Printing (`:printer:cpcl`)

Cetak resi ekspedisi dan label mobile Zebra / Bixolon / HPRT via `printCpcl`:

```kotlin
import ngga.ring.printer.cpcl.CpclBarcode
import ngga.ring.printer.cpcl.CpclSupportedPrinters
import ngga.ring.printer.cpcl.printCpcl

val zebraSpec = CpclSupportedPrinters.findModel("ZQ520").first()
val zebraConfig = zebraSpec.toPrinterConfig(address = "AA:BB:CC:DD:EE:FF")

printer.printCpcl(zebraConfig, heightDots = 600, copies = 1) {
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

### 🧾 StarPRNT POS Printing (`:printer:starprnt`)

Cetak struk Star Line Mode / Raster untuk printer kasir Star Micronics (`TSP100III`, `TSP650II`, `mPOP`, `mC-Print3`):

```kotlin
import ngga.ring.printer.starprnt.StarPrntBarcode
import ngga.ring.printer.starprnt.StarPrntSupportedPrinters
import ngga.ring.printer.starprnt.printStarPrnt

val starSpec = StarPrntSupportedPrinters.findModel("TSP100III").first()
val starConfig = starSpec.toPrinterConfig(address = "192.168.1.77")

printer.printStarPrnt(starConfig) {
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

### 📚 Supported Printer Catalog (`KmpPrinterCatalog`)

Query brand & model printer yang didukung dan langsung konversi menjadi `PrinterConfig`:

```kotlin
import ngga.ring.printer.KmpPrinterCatalog
import ngga.ring.printer.catalog.PrinterProtocol

val mobileLabelPrinters = KmpPrinterCatalog.byProtocol(PrinterProtocol.CPCL)
val epsonModels = KmpPrinterCatalog.byBrand("Epson")
val config = KmpPrinterCatalog.findModel("TM-T82").first().toPrinterConfig(address = "192.168.1.50")
```

### 🌍 Arabic & RTL Text Shaping

Penataan teks bahasa Arab dan RTL otomatis untuk printer thermal:

```kotlin
printer.print(portableBt) {
    lineArabic("شكرا لزيارتكم - مرحباً بكم")
    cut()
}
```

### 🔍 Printer Discovery (Network)

```kotlin
printer.discovery("NETWORK") { log ->
    println("Scanning: $log")
}.collect { devices ->
    devices.forEach { device ->
        println("Found: ${device.name} at ${device.address}:${device.port}")
    }
}
```

### 📊 Status Monitoring

```kotlin
printer.monitorStatus(config, intervalMs = 2000).collect { status ->
    when {
        status.isPaperOut -> sendAlert("📢 Printer kehabisan kertas!")
        status.isCoverOpen -> sendAlert("🔓 Cover printer terbuka!")
        !status.isOnline -> sendAlert("⚠️ Printer offline!")
    }
}
```

### 🎛 Typed Transport Configs

```kotlin
val networkConfig = PrinterConfig(
    name = "Kitchen Printer",
    connection = PrinterConnection.NETWORK,
    profile = PrinterProfile.MM58,
    address = "192.168.1.50"
)
```

### 🎨 Print Quality

```kotlin
printer.print(config) {
    printQuality(PrintQuality.Dark)
    line("High density thermal output")
    cut()
}
```

### 📐 Layout: Margin, Centering & Line Spacing

`PrinterConfig` / `PrinterProfile` mendukung pengaturan margin, centering, dan
jarak antar baris:

```kotlin
val config = PrinterConfig(
    name = "Receipt Printer",
    connectionType = "NETWORK",
    address = "192.168.1.50",
    characterPerLine = 32,
    paperWidth = 58,
    paperWidthDots = 384,   // direkomendasikan eksplisit — fallback heuristic bisa meleset
    leftMargin = 20,        // margin kiri dalam dots
    rightMargin = 0,        // margin kanan dalam dots (baru sejak 2.3.6)
    autoCenter = false,     // true = margin kiri dicerminkan ke kanan (simetris)
    lineSpacing = 40        // jarak antar baris dalam dots; 0 = default printer
)
```

- Area printable = `paperWidthDots - leftMargin - rightMargin`, jadi isi tidak
  lagi meluap/terpotong di sisi kanan.
- `centerText(text)` dan `centerWrapped(text, maxLine)` memakai perataan
  **hardware** (`ESC a 1`) — semua baris hasil word-wrap tetap center, termasuk
  yang lebih dari 2 baris. Untuk perilaku lama (software padding) gunakan
  `centerTextSingleLine(text)`.
- `lineSpacing > 0` diterapkan otomatis saat `initialize()` via command
  `ESC 3 n`.

---

### 🖼️ Print File: Gambar & PDF

Cetak file langsung dari bytes — gambar (PNG/JPEG/BMP/GIF/WebP) maupun PDF —
tanpa menyusun teks manual:

```kotlin
val imageBytes = download("https://cdn.toko.com/logo.png")
val pdfBytes   = download("https://cdn.toko.com/invoice.pdf")

printer.print(profile = PrinterProfile.MM80) {
    printImageFile(imageBytes, center = true)  // gambar dari bytes
    printPdf(pdfBytes, pageIndex = 0)           // satu halaman PDF
    printPdfAll(pdfBytes)                      // semua halaman
    feed(3)
    cut()
}

// Atau satu fungsi dengan deteksi otomatis dari magic bytes
printer.print(profile = PrinterProfile.MM80) {
    printFile(fileBytes)                       // AUTO
    printFile(fileBytes, type = PrintFileType.PDF)
}
```

Gambar didukung di **semua platform**. PDF didukung di **JVM, Android, iOS**;
web belum (browser tidak punya rasterizer PDF bawaan — `printPdf` mengembalikan
`false` di sana, bukan gagal diam-diam). Lihat
[Print File](docs/PRINT_FILE.md).

---

## 📚 Documentation

| Document | Description |
|---|---|
| [Print File](docs/PRINT_FILE.md) | Cetak gambar & PDF langsung dari bytes |
| [Transport Support](docs/TRANSPORT_SUPPORT.md) | Platform-by-platform transport compatibility |
| [Printer OS Setup](docs/PRINTER_OS_SETUP.md) | OS-level driver & permission setup (Linux udev, Windows, macOS) |
| [API & Migration](docs/API_MIGRATION.md) | Typed configs, profiles, migration from v1 |
| [Releasing](RELEASING.md) | How to publish to GitHub Maven & Maven Central |
| [GitHub Pages](https://ringga-dev.github.io/kmp-printer/) | Online documentation site |

---

## 🛠 Development

```bash
# Build all platforms
./gradlew build

# Run JVM tests across all printer modules
./gradlew :printer:core:jvmTest :printer:esc_pos:jvmTest :printer:cpcl:jvmTest :printer:starprnt:jvmTest :printer:ui:jvmTest :printer:umbrella:jvmTest

# Compile specific targets
./gradlew :printer:core:compileKotlinMetadata
./gradlew :printer:esc_pos:compileKotlinJs
./gradlew :printer:umbrella:compileDebugKotlinAndroid

# Update version in docs after changing LIB_VERSION in gradle.properties
./gradlew syncDocumentationVersion
```

---

## 🏗 Architecture

```
printer/
├── core/                  # :printer:core — transports, KmpPrinter, session, models, catalog contracts
├── esc_pos/               # :printer:esc_pos — ESC/POS, TSPL, templates, virtual/PDF/SVG renderers + catalog
├── cpcl/                  # :printer:cpcl — CPCL mobile label/waybill builder + catalog
├── starprnt/              # :printer:starprnt — StarPRNT / Star Line POS builder + catalog
├── ui/                    # :printer:ui — Compose Multiplatform printer UI components
└── umbrella/              # :printer:umbrella (kmp_printer) — all-in-one bundle + KmpPrinterCatalog
tools/
└── ble-bridge/            # Optional Windows (C# WinRT) & macOS (Swift CoreBluetooth) JVM BLE helpers
androidApp/                # Android sample app
desktopApp/                # JVM Desktop sample app
iosApp/                    # iOS sample app
```

---

## 🤝 Contributing

We welcome contributions! Please see [CONTRIBUTING.md](CONTRIBUTING.md) for guidelines on:

- Code style and PR process
- Platform-specific testing
- How to add new transport support

---

## ☕ Donasi

Jika library ini membantu proyek Anda, dukung pengembangan dengan mentraktir kopi:

[![Trakteer Saya](https://img.shields.io/badge/-Trakteer%20Saya-red?style=for-the-badge&logo=trakteer)](https://trakteer.id/ringga_dev/gift)

👉 **[https://trakteer.id/ringga_dev/gift](https://trakteer.id/ringga_dev/gift)**

---

## 📄 License

**MIT License** — see [LICENSE](LICENSE).

Copyright (c) 2026 Ringga. Free to use, modify, and distribute in commercial and non-commercial applications.

---

Built with ❤️ and Kotlin Multiplatform — [⭐ Star on GitHub](https://github.com/ringga-dev/kmp-printer)
