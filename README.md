# 🖨️ KmpPrinter

**Kotlin Multiplatform ESC/POS Thermal Printing Library**

[![GitHub Release](https://img.shields.io/github/v/release/ringga-dev/kmp-printer?style=flat&logo=github&color=blue)](https://github.com/ringga-dev/kmp-printer/releases)
[![License](https://img.shields.io/github/license/ringga-dev/kmp-printer?style=flat&color=green)](LICENSE)
[![GitHub Stars](https://img.shields.io/github/stars/ringga-dev/kmp-printer?style=flat&logo=github)](https://github.com/ringga-dev/kmp-printer/stargazers)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.x-blueviolet?style=flat&logo=kotlin)](https://kotlinlang.org)
[![CI](https://img.shields.io/github/actions/workflow/status/ringga-dev/kmp-printer/ci.yml?style=flat&logo=githubactions&label=CI)](https://github.com/ringga-dev/kmp-printer/actions/workflows/ci.yml)

A single unified API for thermal printer discovery, connection, ESC/POS receipt building, and status monitoring — across **Android, iOS, JVM/Desktop, JS, and WasmJS**.


---

## ✨ Features

- ✅ **Multiplatform** — Android, iOS, JVM/Desktop, JS, WasmJS
- ✅ **Multiple Transports** — Bluetooth Classic, BLE, USB, Network TCP, Serial, Virtual
- ✅ **ESC/POS Receipt DSL** — text styling, alignment, tables, dividers, images, barcodes, QR codes
- ✅ **Flow-based Discovery** — reactive printer scanning via Kotlin coroutines
- ✅ **Status Monitoring** — real-time paper out, cover open, error detection
- ✅ **Chunked Sending** — prevents printer buffer overflow
- ✅ **Concurrency Protection** — built-in mutex for safe multi-thread printing
- ✅ **Preview Rendering** — render receipts virtually for UI preview
- ✅ **MIT Licensed** — free for commercial and personal use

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

> **Supported Printer Catalogs:** Every protocol module ships a built-in brand & model catalog (`EscPosSupportedPrinters`, `TsplSupportedPrinters`, `CpclSupportedPrinters`, `StarPrntSupportedPrinters`), or query all bundled models via `KmpPrinterCatalog` in `:printer:umbrella`.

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

Dukungan pembuatan stiker label thermal (TSC/TSPL protocol):

```kotlin
printer.printLabel(cashierUsb, widthMm = 40.0, heightMm = 30.0) {
    direction(0)
    text(x = 10, y = 10, content = "PRODUK UTAMA", font = "3")
    barcode(x = 10, y = 45, data = "89912345678", type = "128", height = 40)
    qrcode(x = 200, y = 45, data = "https://example.com")
    print(sets = 1, copies = 1)
}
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
