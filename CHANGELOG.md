# Changelog

## [3.0.0] — major release

Rilis arsitektur modular penuh yang memisahkan mesin transport inti, protokol cetak (**ESC/POS & TSPL**, **CPCL**, **StarPRNT**), komponen **Compose Multiplatform UI**, dan bundel umbrella `kmp_printer` dengan katalog resmi brand/model printer di setiap modul.

### Breaking Changes (vs `v2.4.2`)
- **All-in-One Umbrella (`io.github.ringga-dev:kmp_printer`):** Modul `:printer` pindah ke `:printer:umbrella` dan kini membundel `:printer:core`, `:printer:esc_pos`, `:printer:cpcl`, `:printer:starprnt`, dan `:printer:ui` (Compose Multiplatform). Proyek *headless* non-UI yang tidak ingin menarik dependensi Compose sebaiknya berpindah ke `io.github.ringga-dev:kmp_printer-esc_pos` (atau `-cpcl` / `-starprnt`).
- **Top-Level Protocol Extensions:** DSL cetak dan layanan protokol kini berupa *extension functions/properties* di modul protokol masing-masing (tidak lagi hardcoded di class `KmpPrinter`), sehingga pemanggil langsung perlu meng-import ekstensi terkait (`ngga.ring.printer.newCommandBuilder`, `print`, `printLabel`, `printTestPage`, `receiptService`, `ngga.ring.printer.util.preview.from`, `ngga.ring.printer.cpcl.printCpcl`, `ngga.ring.printer.starprnt.printStarPrnt`).
- **Struktur Proyek & Helper:** `:printer-ui` dipindahkan ke `:printer:ui` (artefak Maven tetap `kmp_printer-ui`), dan helper BLE desktop JVM (`ble-bridge`) dipindahkan keluar ke `tools/ble-bridge/`.

### Added
- **Standalone `:printer:cpcl` (`io.github.ringga-dev:kmp_printer-cpcl`):**
  - `CpclCommandBuilder`, `CpclBarcode` (`CODE128`, `EAN13`, `CODE39`, `UPCA`, `CODABAR`, `I2OF5`, `QR`), bitmap `EG` + Floyd-Steinberg grayscale dithering, line/box, alignment, `setMag`/`setBold`, `printCpcl(...)`, serta katalog resmi `CpclSupportedPrinters` (**Zebra**, **Bixolon**, **HPRT**, **TSC**, **Rongta**, **Panda**).
- **Standalone `:printer:starprnt` (`io.github.ringga-dev:kmp_printer-starprnt`):**
  - `StarPrntCommandBuilder` (Star Line Mode & Raster Graphics `ESC * r A/B`), `StarPrntBarcode`, styling (`align`, `bold`, `underline`, `invert`, `textSize`), `segmentedLine`, `divider`, `cut`, `openCashDrawer`, `beep`, `barcode`, `qrCode`, `printStarPrnt(...)`, serta katalog `StarPrntSupportedPrinters` (**Star Micronics** `TSP100III`, `TSP100IV`, `TSP650II`, `TSP700II`, `TSP800II`, `mPOP`, `mC-Print2/3`, `SM-S230i`, `SM-L200/300`, `SM-T300i`, `SP700`).
- **Standalone `:printer:esc_pos` (`io.github.ringga-dev:kmp_printer-esc_pos`):**
  - Memisahkan seluruh mesin **ESC/POS** (`ESCPosCommandBuilder`, `ReceiptService`, `ReceiptTemplate`, `PosReceiptTemplates`, `NVGraphicsHelper`, `NvLogoCoordinator`, `ESCPosVirtualRenderer`, `ESCPosRenderer` Android/iOS/JVM/Web) dan **TSPL** (`TsplCommandBuilder`, `printLabel`), lengkap dengan katalog `EscPosSupportedPrinters` (**Epson**, **XPrinter**, **Bixolon**, **Rongta**, **Panda**, **Zjiang**, **Sunmi**, **Eppos**) & `TsplSupportedPrinters` (**TSC**, **XPrinter**, **Gprinter**, **HPRT**, **Panda**).
- **Fondasi `:printer:core` (`io.github.ringga-dev:kmp_printer-core`):**
  - Menyediakan transport multiplatform (Android, iOS, JVM, JS, WasmJS), `KmpPrinter`, `PrinterSession`, `DefaultPrinterRepository`, `PrinterStatusMonitor`, diagnostik OS/USB/BLE/Serial, `ESCPosImageHelper`, `CharsetEncoder`, `ArabicShaper`, DTO preview (`PreviewResult`, `PreviewBlock`, `VirtualLine`), dan kontrak katalog `PrinterCatalog` / `SupportedPrinterSpec`.
- **Umbrella Catalog (`KmpPrinterCatalog`) & UI Updates:**
  - `KmpPrinterCatalog` menggabungkan seluruh katalog protokol (`ESC_POS`, `TSPL`, `CPCL`, `STAR_PRNT`).
  - `:printer:ui` (`kmp_printer-ui`) mengekspor dependensi `compose.ui`/`foundation`/`material3`/`runtime` via `api(...)` sehingga konsumen `:printer:umbrella` dan `:printer:ui` langsung mendapat akses tipe Compose UI publik.
  - Sample app (`:shared`) kini menyertakan `ProtocolHubScreen` interaktif (CPCL · StarPRNT · TSPL Studio + browser katalog seluruh brand/model).

## [2.4.2] — patch release

### Added
- **NV Image & Bitonal Logo Caching (Issue #8)**: Penambahan `NvImageMode`, `NvStorageMode` (`LEGACY_FS`, `GS_L`, `RASTER_FALLBACK`), `KmpPrinter.registerNvLogo` / `registerNvLogoRaster` / `markNvUnsupported`, `PrinterSession.registerNvLogo`, serta `ESCPosCommandBuilder.registerNvImage` / `printNvLogo` / `printNvImage` dengan fallback otomatis ke raster `GS v 0` apabila firmware tidak mendukung NV RAM.
- **Built-in Standard POS Receipt Templates & Base64 Image (Issue #9)**: Penambahan model data dan template bawaan `ReceiptTemplate.Retail`, `ReceiptTemplate.RestaurantOrder`, `ReceiptTemplate.QueueTicket`, dan `ReceiptTemplate.ParkingTicket`, helper `ESCPosCommandBuilder.applyTemplate` / `applyTemplateAsync`, `KmpPrinter.printTemplate`, serta dukungan gambar Base64 (`data:image/...;base64,...` maupun raw raster) di `ReceiptTemplate.fromJson` / `fromMap`.
- **Unified `webMain` Browser Drivers for JS & WasmJS (Issue #7)**: Menyatukan `WebUsbConnector`, `WebSerialConnector`, `WebBluetoothConnector`, `PrinterConnectorFactory`, `PrinterPlatformDiagnostics`, `PrinterPermissionManager`, `WebESCPosRenderer`, dan `ESCPosImageHelper` (`<canvas>` + `Blob` PNG/JPEG decoding) ke `webMain` dan `webTest`, sehingga target `wasmJs` memiliki paritas fitur browser penuh dengan target `js`.

## [2.4.1] — patch release

### Added
- **Restored `wasmJs` Target (`kmp_printer-wasm-js` & `kmp_printer_ui-wasm-js`)**: Mengaktifkan kembali target `wasmJs { browser() }` pada `:printer` dan `:printer-ui` sehingga aplikasi KMP yang menargetkan `[android, jvm, ios, js, wasmJs]` dapat me-resolve dependensi dari `commonMain` (menjawab [issue #7 comment #7064190181](https://github.com/ringga-dev/kmp-printer/issues/7#issuecomment-7064190181)).
- **WasmJS Pure-Kotlin Charset & Virtual Printing**: `PlatformEncoder` di `wasmJsMain` mendelegasikan encoding ke `CharsetEncoder` (CP437, ISO-8859-1, Windows-1252, GBK, Big5), `VirtualPrinterConnector` aktif untuk preview/testing, dan transport hardware browser melaporkan `UNSUPPORTED_PLATFORM` / gagal secara aman tanpa crash sambil menunggu binding WebUSB/WebSerial Wasm penuh.
- **WasmJS Browser Tests & CI**: Menambahkan `WasmPrinterFactoryTest` dan `WasmPlatformDiagnosticsTest` serta mengintegrasikan `compileKotlinWasmJs` dan `wasmJsBrowserTest` ke workflow CI/publish.

## [2.4.0] — minor release

### Added
- **Direct File & PDF Printing from Bytes**: Cetak file langsung dari raw bytes (`printFile`, `printImageFile`, `printPdf`, `printPdfAll`) dengan multiplatform renderer untuk Android (`PdfRenderer` & `BitmapFactory`), JVM (`PDFBox` & `ImageIO`), iOS (`PDFKit` & `UIImage`), dan Web (`HTML5 Canvas` & `PDF.js`).
- **Automatic Magic-Bytes File Type Detection**: `PrintFileType` mendeteksi format file secara otomatis (PNG, JPEG, GIF, BMP, WebP, PDF) tanpa bergantung pada ekstensi file atau MIME type.
- **TSPL Label Command Builder**: Dukungan protokol cetak label barcode/thermal TSPL (`tspl { ... }`) mencakup drawing text, barcode 1D, QR code, box, line, directional bitwise image printing, dan auto-commit `PRINT 1,1`.
- **Server-Driven Template Engine**: Deserializer template cetak dinamis berbasis AST dengan Pure-Kotlin recursive-descent JSON parser (`ReceiptTemplate.fromJson`) dan Map parser (`ReceiptTemplate.fromMap`) tanpa dependensi JSON eksternal, mendukung elemen header, key-value, table, barcode, qr, cut, dan feed.
- **Table Formatting & Word-Wrapping**: Penambahan `tableRowWrapped` dan `lineWrapped` dengan per-column custom alignment (`LEFT`, `CENTER`, `RIGHT`) pada `ESCPosCommandBuilder` agar teks panjang tidak terpotong (*silent truncation*).
- **Direct Hardware Controls**: Shortcut method `openCashDrawer(pin)` dan `beep(count, duration)` langsung pada `PrinterSession` dan `KmpPrinter`.
- **Exponential Backoff & Reconnect Policy**: Penambahan `ReconnectPolicy` dengan jitter dan backoff eksponensial murni KMP untuk stabilitas koneksi jaringan dan Bluetooth.
- **Extended ASCII Virtual Preview Renderer**: Support decoding byte extended `0x80..0xFF` untuk codepages CP437, ISO-8859-1, dan Windows-1252 pada ESC/POS virtual previewer.

### Fixed
- **OS Print Spooler Glitch (JVM)**: Mengirim seluruh payload byte array dalam satu `DocPrintJob` utuh, mengeliminasi chunking 512-byte yang memicu form-feed/line-cut berulang pada spooler Windows & CUPS.
- **Bluetooth Classic Double-Chunking (JVM)**: Mengeliminasi secondary chunking di layer hardware transport.
- **Thread-Safety & Race Condition**: Melindungi `DefaultPrinterRepository.printRaw()` dan `disconnect()` dengan `Mutex` reentrant-safe.
- **Android USB Non-Blocking Suspend**: Mengganti loop polling izin USB dengan `suspendCancellableCoroutine` dan dynamic `BroadcastReceiver` (`RECEIVER_NOT_EXPORTED` untuk Android 13+).
- **Multiplatform Memory & Pointer Safety (iOS/JS)**: Menggunakan safe UIImage decoding pada iOS, guard pinned memory buffer kosong, dan universal `new Blob([data])` pada Kotlin/JS.
- **Dithering & Monokrom Raster (Issue #5)**: Validasi dan verifikasi algoritma Floyd-Steinberg & Atkinson dithering serta bitonal raster packing.

## [2.3.6] — patch release

### Fixed
- **Margin overflow (Issue #1)**: saat `autoCenter=false`, `printWidth` di
  `ESCPosCommandBuilder.fromPrinterConfig` sekarang `dots - leftMargin - rightMargin`,
  sehingga `leftMargin + lebar teks + rightMargin` tidak lagi melebihi lebar kertas
  (sisi kanan tidak terpotong).
- `effectiveChars` selalu dihitung dari `printWidth / dotsPerChar`, bukan mentah
  `characterPerLine`.
- `centeringPadding` memakai `roundToInt()` (sebelumnya `toInt()`), sehingga tidak
  miring 1 dot untuk karakter ganjil.
- **Centering teks**: `centerText()` dan `centerWrapped()` sekarang memakai
  perataan HARDWARE (`ESC a 1`) untuk semua baris hasil wrap (termasuk >2 baris),
  bukan software padding. `ESCPosTextLayout.centeredText()` tidak lagi memotong
  teks (`take(safeMax)` dihapus) — teks di-word-wrap dulu, padding kiri/kanan seimbang.
- `ESCPosTextLayout.centerText()` memakai `wrapText` (potong di batas kata),
  bukan `chunked`.

### Added
- `rightMargin: Int = 0` pada `PrinterConfig`, `PrinterProfile`, dan
  `PrinterViewModel.updateRightMargin()`.
- `lineSpacing: Int = 0` pada `PrinterConfig`, `PrinterProfile`, `ESCPosConfig`
  (diterapkan via `ESC 3 n` di `initialize()` saat > 0), plus
  `PrinterViewModel.updateLineSpacing()`.
  (Catatan: versi ini dirilis sebagai patch 2.3.6 meskipun menambah API baru,
  sesuai keputusan maintainer.)
- `ESCPosTextLayout.wrapText(text, maxWidth): List<String>` — word-wrap pure Kotlin
  (normalisasi spasi, hard-split kata panjang, minimal satu elemen).
- `ESCPosCommandBuilder.centerTextSingleLine()` — perilaku centering versi lama
  (software padding) bila dibutuhkan.
- Test: `ESCPosCenteringTest` (14 kasus) mencakup wrap, keseimbangan padding,
  bracketing byte `ESC a 1`…`ESC a 0`, centering multi-baris, dan line spacing.

### Documentation
- Komentar `paperWidthDots` diperjelas: heuristic fallback `(paperWidth - 10) * 8`
  bisa meleset 10–20 dots; disarankan diisi eksplisit.
