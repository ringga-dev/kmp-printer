# Modular Umbrella & Protocol Submodules (`kmp_printer`, `kmp_printer-esc_pos`, `kmp_printer-cpcl`, `kmp_printer-starprnt`, `kmp_printer-ui`) Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use `executing-plans` or `subagent-driven-development` to implement this plan task-by-task on branch `dev` (targeted for **`v3.0.0`** because `:printer` becomes an all-in-one umbrella including `:printer:ui` and splits protocol APIs out of `:printer` into `:printer:esc_pos`, `:printer:cpcl`, and `:printer:starprnt`).

**Goal:** Mengubah arsitektur library menjadi **5 artefak utama yang dapat di-install sesuai kebutuhan** plus fondasi `:printer:core`, di mana `kmp_printer` menjadi bundel lengkap (termasuk UI), sementara `kmp_printer-esc_pos`, `kmp_printer-cpcl`, `kmp_printer-starprnt`, dan `kmp_printer-ui` berdiri independen, dan setiap modul protokol menyediakan katalog resmi brand & model printer yang didukung.

**Architecture:** Untuk mencegah *circular dependency* saat `:printer` (umbrella) mengekspos `:printer:esc_pos`, `:printer:cpcl`, `:printer:starprnt`, dan `:printer:ui` lewat `api(...)`, lapisan koneksi/transport, session, repository, model dasar, preview DTO, dan kontrak katalog printer dipisahkan ke `:printer:core` (`io.github.ringga-dev:kmp_printer-core`). Setiap modul protokol (`:printer:esc_pos`, `:printer:cpcl`, `:printer:starprnt`) dan modul UI (`:printer:ui`) hanya bergantung pada `api(project(":printer:core"))`.

**Tech Stack:** Kotlin Multiplatform `2.3.20`, Gradle `8.14.5`, Compose Multiplatform `1.10.3` (untuk `:printer:ui` & umbrella `:printer`), Kotlinx Coroutines `1.10.2`, Dokka `2.0.0`, Maven Central Portal & GitHub Actions.

---

## Peta Modul, Koordinat Maven & Cara Instalasi

```text
                    :printer:umbrella  (io.github.ringga-dev:kmp_printer — Umbrella / All-in-One)
         ┌──────────────┼──────────────┬──────────────┐
         ▼              ▼              ▼              ▼
  :printer:esc_pos  :printer:cpcl  :printer:starprnt  :printer:ui
  (kmp_printer-     (kmp_printer-  (kmp_printer-      (kmp_printer-
   esc_pos)          cpcl)          starprnt)          ui)
         └──────────────┴──────────────┴──────────────┘
                                       │ api(...)
                                       ▼
                                :printer:core
                            (kmp_printer-core)
```

| Gradle Module | Direktori | Maven Artifact (Root) | Isi & Tanggung Jawab |
|---|---|---|---|
| `:printer:core` | `printer/core/` | `kmp_printer-core` | Transport drivers (Android/iOS/JVM/JS/WasmJS), `KmpPrinter` base, `PrinterSession`, `DefaultPrinterRepository`, `PrinterConfig`, `PrinterDevice`, `PrinterProfile`, `ESCPosImageHelper`, `CharsetEncoder`, `PreviewResult`/`VirtualLine`/`TextAlignment`, kontrak `PrinterCatalog` & `SupportedPrinterSpec` |
| `:printer:esc_pos` | `printer/esc_pos/` | `kmp_printer-esc_pos` | `ESCPosCommandBuilder`, `ESCPosConfig`, `ESCPosTextLayout`, `NVGraphicsHelper`, `NvLogoCoordinator`, `ReceiptTemplate`, `PosReceiptTemplates`, `ESCPosVirtualRenderer`, `ReceiptService`, `ESCPosRenderer` (PDF/SVG), `TsplCommandBuilder` *(atau `:printer:tspl`)*, + **`EscPosSupportedPrinters`** |
| `:printer:cpcl` | `printer/cpcl/` | `kmp_printer-cpcl` | `CpclCommandBuilder`, `CpclBarcode`, bitmap/QR/box/line CPCL, extension `KmpPrinter.printCpcl(...)` & `PrinterSession.printCpcl(...)`, + **`CpclSupportedPrinters`** |
| `:printer:starprnt` | `printer/starprnt/` | `kmp_printer-starprnt` | `StarPrntCommandBuilder`, Star Line / Raster commands, extension `KmpPrinter.printStarPrnt(...)` & `PrinterSession.printStarPrnt(...)`, + **`StarPrntSupportedPrinters`** |
| `:printer:ui` | `printer/ui/` | `kmp_printer-ui` | Compose Multiplatform UI (`PrinterDiscoverySheet`, `PrinterDeviceCard`, `PrinterStatusBadge`, `ThermalReceiptPreview`, `ReceiptPaperTheme`) — pindah dari `:printer-ui` |
| `:printer:umbrella` | `printer/umbrella/` | `kmp_printer` | **Umbrella all-in-one**: mengekspos `api` ke `:printer:core`, `:printer:esc_pos`, `:printer:cpcl`, `:printer:starprnt`, dan `:printer:ui`, plus aggregator **`KmpPrinterCatalog`** |

### Contoh Instalasi oleh Consumer
```kotlin
commonMain.dependencies {
    // 1. All-in-one (ESC/POS + CPCL + StarPRNT + UI)
    implementation("io.github.ringga-dev:kmp_printer:<version>")

    // 2. Hanya Receipt (ESC/POS) — otomatis menarik kmp_printer-core
    implementation("io.github.ringga-dev:kmp_printer-esc_pos:<version>")

    // 3. Hanya Mobile Label / Ekspedisi (CPCL) — otomatis menarik kmp_printer-core
    implementation("io.github.ringga-dev:kmp_printer-cpcl:<version>")

    // 4. Hanya Star Micronics POS (StarPRNT) — otomatis menarik kmp_printer-core
    implementation("io.github.ringga-dev:kmp_printer-starprnt:<version>")

    // 5. Hanya Komponen UI Printer (Compose) — otomatis menarik kmp_printer-core
    implementation("io.github.ringga-dev:kmp_printer-ui:<version>")
}
```

> **Catatan Breaking Change (`v3.0.0`):** Karena `kmp_printer` menjadi umbrella yang ikut membawa `kmp_printer-ui` (Compose Multiplatform), proyek headless/non-Compose yang sebelumnya memakai `kmp_printer` harus diarahkan ke `kmp_printer-esc_pos` atau `kmp_printer-core` saat rilis major ini dipublish.

---

## Desain Katalog Brand & Model Printer yang Didukung

Di `:printer:core` (`ngga.ring.printer.catalog`):
```kotlin
enum class PrinterProtocol {
    ESC_POS,
    TSPL,
    CPCL,
    STAR_PRNT
}

data class SupportedPrinterSpec(
    val brand: String,
    val model: String,
    val protocol: PrinterProtocol,
    val supportedConnections: Set<PrinterConnection>,
    val paperWidthMm: Int,
    val dpi: Int = 203,
    val defaultProfile: PrinterProfile = PrinterProfile.MM58,
    val notes: String = ""
) {
    fun toPrinterConfig(
        address: String? = null,
        connection: PrinterConnection = supportedConnections.first(),
        name: String = "$brand $model"
    ): PrinterConfig
}

interface PrinterCatalog {
    val protocol: PrinterProtocol
    val supportedPrinters: List<SupportedPrinterSpec>
    fun brands(): List<String> = supportedPrinters.map { it.brand }.distinct().sorted()
    fun byBrand(brand: String): List<SupportedPrinterSpec> =
        supportedPrinters.filter { it.brand.equals(brand, ignoreCase = true) }
    fun findModel(query: String): List<SupportedPrinterSpec> =
        supportedPrinters.filter {
            it.brand.contains(query, ignoreCase = true) ||
                it.model.contains(query, ignoreCase = true)
        }
}
```

### Daftar Brand & Model Awal Per Modul
1. **`:printer:esc_pos` (`EscPosSupportedPrinters`):**
   - **Epson:** `TM-T82`, `TM-T82X`, `TM-T88V`, `TM-T88VI`, `TM-M30II`, `TM-P20`, `TM-P80`
   - **XPrinter:** `XP-58IIH`, `XP-58IIL`, `XP-80C`, `XP-N160II`, `XP-Q200`, `XP-P300`
   - **Bixolon:** `SRP-350III`, `SRP-350plusIII`, `SRP-275III`, `SPP-R210 (ESC/POS)`
   - **Rongta:** `RP58`, `RP80`, `RP326`, `RPP200`
   - **Panda:** `PRJ-58D`, `PRJ-80B`, `PRJ-R58B`
   - **Zjiang:** `ZJ-5802`, `ZJ-5805`, `ZJ-8001`, `ZJ-8330`
   - **Sunmi:** `InnerPrinter (58mm)`, `InnerPrinter (80mm)`, `NT310`
   - **Eppos:** `EP5802AI`, `EP-RPP02N`, `EP802`
2. **`:printer:cpcl` (`CpclSupportedPrinters`):**
   - **Zebra:** `ZQ310`, `ZQ320`, `ZQ510`, `ZQ511`, `ZQ520`, `ZQ521`, `ZQ610`, `ZQ620`, `iMZ220`, `iMZ320`
   - **Bixolon:** `SPP-R200III`, `SPP-R310`, `SPP-R410`, `XM7-20`, `XM7-40`
   - **HPRT:** `HM-A300`, `HM-T300`, `HM-E200`, `HM-E300`
   - **TSC:** `Alpha-2R`, `Alpha-3R`, `Alpha-4L`
   - **Rongta:** `RPP300`, `RPP320`, `ACE-V1`
   - **Panda:** `PRJ-CX58B`, `PRJ-CX80B`
3. **`:printer:starprnt` (`StarPrntSupportedPrinters`):**
   - **Star Micronics:** `TSP100III (TSP143III)`, `TSP100IV`, `TSP650II (TSP654II)`, `TSP700II`, `TSP800II`, `mPOP`, `mC-Print2`, `mC-Print3`, `SM-S230i`, `SM-L200`, `SM-L300`, `SM-T300i`, `SP700`
4. **`:printer` umbrella (`KmpPrinterCatalog`):**
   - Menggabungkan `EscPosSupportedPrinters`, `CpclSupportedPrinters`, dan `StarPrntSupportedPrinters` dalam satu API `KmpPrinterCatalog.allSupportedPrinters` / `byProtocol(...)` / `findModel(...)`.

---

### Task 1: Ekstraksi `:printer:core` & Shared Gradle Publish Convention

**Files:**
- Create: `gradle/kmp-publish.gradle.kts` *(konvensi target KMP, Javadoc JAR, POM, `LocalRepo`, `mavenPublication` `artifactId`, GPG signing)*
- Create: `printer/core/build.gradle.kts`
- Create: `printer/core/consumer-rules.pro`
- Move from `printer/src/` → `printer/core/src/`:
  - `KmpPrinter.kt` *(versi core: transport, discovery, diagnostics, `printRaw`, `openCashDrawer`/`beep` opsional atau via ESC/POS, `openSession`, `monitorStatus`, `queryStatus`, `disconnect` — metode DSL ESC/POS & Template dipindah menjadi extension functions di `:printer:esc_pos`)*
  - `manager/**`, `repository/**`, `session/**`, `usecase/**` *(kecuali `PrintTestPageUseCase` jika bergantung pada `ReceiptService`)*
  - `model/**` (`PrinterModels`, `PrinterDevice`, `PrinterProfile`, `PrinterTransportConfigs`, `PrinterConnectionType`, `BarcodeType`, `QRCodeLevel`, `PrintStatus`, `PrintFileType`, `DiscoveryConfig`, diagnostics models) + `SupportedPrinterCatalog.kt`
  - `util/Chunking.kt`, `util/CommandQueue.kt`, `util/ConnectionState.kt`, `util/PrinterLogger.kt`, `util/ReconnectPolicy.kt`
  - `util/bidi/ArabicShaper.kt`, `util/platform/**`, `util/escpos/ESCPosImageHelper.kt`, `util/escpos/ImageScaler.kt`, `util/escpos/ESCPosConfig.kt` *(berisi `TextAlignment`)*
  - `util/preview/PreviewModels.kt`, `util/preview/PreviewResult.kt`, `util/preview/VirtualLine.kt`
- Modify: `settings.gradle.kts`

**Step 1: Ekstrak `:printer:core` dan pindahkan platform actuals (`androidMain`, `iosMain`, `jvmMain`, `webMain`, `jsMain`, `wasmJsMain`)**
- Pastikan `commonTest` core (`DefaultPrinterRepositoryTest`, `PrinterConnectionTypeTest`, `PrinterDeviceTest`, `PrinterProfileTest`, `PrinterSessionTest`, `PrinterTransportConfigsTest`, `PrintFileTypeTest`, `ReconnectPolicyTest`, `CharsetEncoderTest`, `ArabicShaperTest`, `ESCPosRasterTest`) tetap berada di `printer/core/src/commonTest/` + `jvmTest`/`iosTest`/`webTest`.

**Step 2: Verifikasi `:printer:core` berdiri sendiri**
Run: `.\gradlew.bat :printer:core:jvmTest :printer:core:testDebugUnitTest :printer:core:jsBrowserTest :printer:core:wasmJsBrowserTest --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 3: Commit**
`git commit -am "refactor(core): extract :printer:core module with transport, session, preview DTOs, and printer catalog contracts"`

---

### Task 2: Modul `:printer:esc_pos` & `EscPosSupportedPrinters`

**Files:**
- Create: `printer/esc_pos/build.gradle.kts`
- Create: `printer/esc_pos/consumer-rules.pro`
- Move from `printer/src/` → `printer/esc_pos/src/`:
  - `ReceiptService.kt`, `usecase/PrintTestPageUseCase.kt`
  - `util/escpos/ESCPosCommandBuilder.kt`, `ESCPosCharsetMapper.kt`, `ESCPosTextLayout.kt`, `ESCPosRenderer.kt` (+ platform renderers), `NVGraphicsHelper.kt`, `NvLogoCoordinator.kt`, `model/NvLogoModels.kt`
  - `util/preview/ESCPosVirtualRenderer.kt`
  - `util/template/PrinterTemplate.kt`, `PosReceiptTemplates.kt`
  - `util/PrinterExtensions.kt` + `EscPosPrinterExtensions.kt` (`KmpPrinter.print(...)`, `KmpPrinter.printTemplate(...)`, `KmpPrinter.registerNvLogo(...)`, `KmpPrinter.printTestPage(...)`, `PrinterSession.print(...)`, `PrinterSession.registerNvLogo(...)`)
  - *(Opsional: `TsplCommandBuilder.kt` di `:printer:tspl` atau tetap tersedia melalui umbrella `:printer`)*
- Create: `printer/esc_pos/src/commonMain/kotlin/ngga/ring/printer/escpos/EscPosSupportedPrinters.kt`
- Move ESC/POS tests ke `printer/esc_pos/src/commonTest/` + `EscPosSupportedPrintersTest.kt`

**Step 1: Tulis test `EscPosSupportedPrintersTest.kt`**
- Verifikasi daftar brand/model (Epson, XPrinter, Bixolon, Rongta, Panda, Zjiang, Sunmi, Eppos), pencarian `byBrand`/`findModel`, dan konversi `toPrinterConfig()`.

**Step 2: Jalankan verifikasi penuh `:printer:esc_pos`**
Run: `.\gradlew.bat :printer:esc_pos:jvmTest :printer:esc_pos:testDebugUnitTest :printer:esc_pos:jsBrowserTest :printer:esc_pos:wasmJsBrowserTest --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 3: Commit**
`git commit -am "feat(esc_pos): extract :printer:esc_pos module and add EscPosSupportedPrinters catalog"`

---

### Task 3: Modul `:printer:cpcl` & `CpclSupportedPrinters` (Issue #10)

**Files:**
- Create: `printer/cpcl/build.gradle.kts`
- Create: `printer/cpcl/consumer-rules.pro`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclBarcode.kt`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclCommandBuilder.kt`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclExtensions.kt`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclSupportedPrinters.kt`
- Create: `printer/cpcl/src/commonTest/kotlin/ngga/ring/printer/cpcl/CpclCommandBuilderTest.kt`
- Create: `printer/cpcl/src/commonTest/kotlin/ngga/ring/printer/cpcl/CpclSupportedPrintersTest.kt`

**Step 1: Tulis failing tests (`CpclCommandBuilderTest`, `CpclSupportedPrintersTest`)**
- Verifikasi `! <offset> <dpiX> <dpiY> <height> <qty>`, `TEXT`, `LINE`, `BOX`, `BARCODE` (128/EAN13/39), `BARCODE QR`, bitmap `EG`/`CG` via `ESCPosImageHelper`, `FORM`, `PRINT`, `KmpPrinter.printCpcl(...)`, `PrinterSession.printCpcl(...)`, dan katalog brand/model Zebra, Bixolon, HPRT, TSC, Rongta, Panda.

**Step 2: Implementasikan modul `:printer:cpcl` (`api(project(":printer:core"))`)**

**Step 3: Jalankan verifikasi lintas target**
Run: `.\gradlew.bat :printer:cpcl:jvmTest :printer:cpcl:testDebugUnitTest :printer:cpcl:jsBrowserTest :printer:cpcl:wasmJsBrowserTest --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 4: Commit**
`git commit -am "feat(cpcl): add standalone :printer:cpcl module with CpclCommandBuilder and CpclSupportedPrinters"`

---

### Task 4: Modul `:printer:starprnt` & `StarPrntSupportedPrinters` (Issue #10)

**Files:**
- Create: `printer/starprnt/build.gradle.kts`
- Create: `printer/starprnt/consumer-rules.pro`
- Create: `printer/starprnt/src/commonMain/kotlin/ngga/ring/printer/starprnt/StarPrntCommandBuilder.kt`
- Create: `printer/starprnt/src/commonMain/kotlin/ngga/ring/printer/starprnt/StarPrntExtensions.kt`
- Create: `printer/starprnt/src/commonMain/kotlin/ngga/ring/printer/starprnt/StarPrntSupportedPrinters.kt`
- Create: `printer/starprnt/src/commonTest/kotlin/ngga/ring/printer/starprnt/StarPrntCommandBuilderTest.kt`
- Create: `printer/starprnt/src/commonTest/kotlin/ngga/ring/printer/starprnt/StarPrntSupportedPrintersTest.kt`

**Step 1: Tulis failing tests (`StarPrntCommandBuilderTest`, `StarPrntSupportedPrintersTest`)**
- Verifikasi byte sequence Star Line/PRNT (`ESC @`, `ESC GS a`, `ESC E`/`ESC F`, `ESC -`, `ESC i`, `ESC d`, cash drawer/buzzer, barcode, QR, raster graphics), `KmpPrinter.printStarPrnt(...)`, `PrinterSession.printStarPrnt(...)`, dan katalog brand/model Star Micronics (`TSP100III`, `TSP650II`, `mPOP`, `mC-Print2`, `mC-Print3`, `SM-S230i`, `SM-L200`, `SP700`).

**Step 2: Implementasikan modul `:printer:starprnt` (`api(project(":printer:core"))`)**

**Step 3: Jalankan verifikasi lintas target**
Run: `.\gradlew.bat :printer:starprnt:jvmTest :printer:starprnt:testDebugUnitTest :printer:starprnt:jsBrowserTest :printer:starprnt:wasmJsBrowserTest --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 4: Commit**
`git commit -am "feat(starprnt): add standalone :printer:starprnt module with StarPrntCommandBuilder and StarPrntSupportedPrinters"`

---

### Task 5: Migrasi `:printer-ui` → `:printer:ui` & Pindahkan Umbrella ke `:printer:umbrella`

**Files:**
- Move: `printer-ui/` → `printer/ui/` (ubah dependency ke `api(project(":printer:core"))`)
- Create: `printer/umbrella/build.gradle.kts` & `printer/umbrella/src/commonMain/kotlin/ngga/ring/printer/KmpPrinterCatalog.kt`
- Move: `printer/native/ble-bridge` → `tools/ble-bridge/` (`printer/` bersih tanpa `printer/src` maupun `printer/build.gradle.kts`)
- Modify: `settings.gradle.kts`, `shared/build.gradle.kts`, `androidApp/build.gradle.kts`
- Modify: `.github/workflows/ci.yml`, `.github/workflows/publish.yml`, `build.gradle.kts` (`syncDocumentationVersion`), `README.md`

**Step 1: Verifikasi build & publikasi lokal semua 6 artefak (`kmp_printer`, `kmp_printer-core`, `kmp_printer-esc_pos`, `kmp_printer-cpcl`, `kmp_printer-starprnt`, `kmp_printer-ui`)**
Run:
```powershell
.\gradlew.bat :printer:core:jvmTest :printer:esc_pos:jvmTest :printer:cpcl:jvmTest :printer:starprnt:jvmTest :printer:ui:jvmTest :printer:umbrella:jvmTest `
  :printer:core:publishAllPublicationsToLocalRepoRepository `
  :printer:esc_pos:publishAllPublicationsToLocalRepoRepository `
  :printer:cpcl:publishAllPublicationsToLocalRepoRepository `
  :printer:starprnt:publishAllPublicationsToLocalRepoRepository `
  :printer:ui:publishAllPublicationsToLocalRepoRepository `
  :printer:umbrella:publishAllPublicationsToLocalRepoRepository --no-daemon
```
Expected: `BUILD SUCCESSFUL`, dan file `.module` setiap artefak memuat seluruh target (`android`, `iosarm64`, `iossimulatorarm64`, `jvm`, `js`, `wasm-js`) dengan dependency graph yang akurat (umbrella `kmp_printer` menarik semua; tiap submodul hanya menarik `kmp_printer-core`).

**Step 2: Commit**
`git commit -am "feat(modular): turn :printer into umbrella bundle and wire :printer:ui, :printer:core, :printer:esc_pos, :printer:cpcl, :printer:starprnt"`
