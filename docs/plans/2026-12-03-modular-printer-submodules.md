# Modular Printer Submodules (`:printer:cpcl`, `:printer:starprnt`, `:printer:ui`) Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use `executing-plans` or `subagent-driven-development` to implement this plan task-by-task on branch `dev` before merging to `master`.

**Goal:** Menyediakan modul KMP terpisah (`:printer:cpcl`, `:printer:starprnt`, `:printer:ui`) di bawah `printer/` sehingga setiap kapabilitas (CPCL label, StarPRNT receipt, dan Compose UI) dapat di-install secara independen oleh consumer via Maven Central / GitHub Maven tanpa memutus kompatibilitas `io.github.ringga-dev:kmp_printer`.

**Architecture:** Modul `:printer` tetap menjadi inti (`KmpPrinter`, transport drivers, `PrinterSession`, ESC/POS, TSPL). Modul `:printer:cpcl`, `:printer:starprnt`, dan `:printer:ui` ditempatkan sebagai subproject Gradle di bawah direktori `printer/` (`printer/cpcl`, `printer/starprnt`, `printer/ui`), masing-masing mendeklarasikan `api(project(":printer"))` di `commonMain` serta mempublikasikan artefak Maven independen di semua target (`android`, `iosArm64`, `iosSimulatorArm64`, `jvm`, `js`, `wasmJs`). Konfigurasi publishing, signing, POM metadata, dan target KMP diekstrak ke helper bersama agar tidak terjadi duplikasi di 4 file `build.gradle.kts`.

**Tech Stack:** Kotlin Multiplatform `2.3.20`, Gradle `8.14.5`, Compose Multiplatform `1.10.3` (khusus `:printer:ui`), Kotlinx Coroutines `1.10.2`, Dokka `2.0.0`, Maven Central Portal & GitHub Actions.

---

## Peta Modul & Koordinat Maven

| Gradle Project | Direktori | Maven Artifact ID (Root) | Variant Prefix | Dependensi Utama |
|---|---|---|---|---|
| `:printer` | `printer/` | `kmp_printer` | `kmp_printer-*` | Core + ESC/POS + TSPL |
| `:printer:cpcl` | `printer/cpcl/` | `kmp_printer-cpcl` | `kmp_printer_cpcl-*` | `api(project(":printer"))` |
| `:printer:starprnt` | `printer/starprnt/` | `kmp_printer-starprnt` | `kmp_printer_starprnt-*` | `api(project(":printer"))` |
| `:printer:ui` | `printer/ui/` | `kmp_printer-ui` *(tetap sama)* | `kmp_printer_ui-*` | `api(project(":printer"))` + Compose |

### Contoh Instalasi Independen oleh Consumer
```kotlin
commonMain.dependencies {
    // 1. Hanya struk ESC/POS (atau core)
    implementation("io.github.ringga-dev:kmp_printer:<version>")

    // 2. Hanya printer mobile label / ekspedisi (otomatis menarik core :printer via api)
    implementation("io.github.ringga-dev:kmp_printer-cpcl:<version>")

    // 3. Hanya printer kasir Star Micronics (otomatis menarik core :printer via api)
    implementation("io.github.ringga-dev:kmp_printer-starprnt:<version>")

    // 4. Hanya komponen UI Compose (otomatis menarik core :printer via api)
    implementation("io.github.ringga-dev:kmp_printer-ui:<version>")
}
```

> **Catatan Gradle Nested Project:** Karena `printer/` adalah proyek `:printer` itu sendiri dan sekaligus induk direktori bagi `printer/cpcl`, `printer/starprnt`, serta `printer/ui`, pastikan tidak ada task atau sourceSet glob di `printer/build.gradle.kts` yang menyapu subdirektori `cpcl/`, `starprnt/`, atau `ui/`.

---

### Task 1: Shared KMP Publishing Helper & Migrasi `:printer-ui` → `:printer:ui`

**Files:**
- Create: `gradle/kmp-publish.gradle.kts` *(atau script plugin bersama untuk POM, Javadoc JAR, LocalRepo, GPG signing, dan `artifactId` mapping)*
- Modify: `settings.gradle.kts`
- Move: `printer-ui/` → `printer/ui/` (`printer/ui/build.gradle.kts`, `printer/ui/consumer-rules.pro`, `printer/ui/src/**`)
- Modify: `shared/build.gradle.kts`
- Modify: `.github/workflows/ci.yml`
- Modify: `.github/workflows/publish.yml`

**Step 1: Siapkan konvensi publishing bersama**
- Ekstrak konfigurasi berulang (`mavenPublication` mapping untuk `kotlinMultiplatform`, `androidRelease`, `wasmJs`, `iosArm64`, `iosSimulatorArm64`, `jvm`, `js`; registrasi `*JavadocJar`; POM metadata; `LocalRepo`; dan `signing`) ke helper Gradle bersama dengan parameter:
  - `rootArtifactId` (mis. `"kmp_printer-cpcl"`)
  - `variantPrefix` (mis. `"kmp_printer_cpcl"`)
  - `pomName` & `pomDescription`

**Step 2: Pindahkan `:printer-ui` ke `printer/ui` (`:printer:ui`)**
- Update `settings.gradle.kts`:
  ```kotlin
  include(":printer")
  include(":printer:cpcl")
  include(":printer:starprnt")
  include(":printer:ui")
  ```
- Update `shared/build.gradle.kts` dari `implementation(project(":printer-ui"))` menjadi `implementation(project(":printer:ui"))`.
- Pastikan `printer/ui/build.gradle.kts` tetap memakai `rootArtifactId = "kmp_printer-ui"` dan `variantPrefix = "kmp_printer_ui"` agar koordinat Maven existing tidak berubah.

**Step 3: Verifikasi migrasi `:printer:ui`**
Run: `.\gradlew.bat :printer:ui:jvmTest :printer:ui:testDebugUnitTest :printer:ui:compileKotlinJs :printer:ui:compileKotlinWasmJs :shared:compileKotlinJvm --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 4: Commit**
`git commit -am "build: migrate :printer-ui to :printer:ui and extract shared KMP publish convention"`

---

### Task 2: Modul `:printer:cpcl` (Issue #10 — CPCL Driver)

**Files:**
- Create: `printer/cpcl/build.gradle.kts`
- Create: `printer/cpcl/consumer-rules.pro`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclBarcode.kt`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclCommandBuilder.kt`
- Create: `printer/cpcl/src/commonMain/kotlin/ngga/ring/printer/cpcl/CpclExtensions.kt`
- Create: `printer/cpcl/src/commonTest/kotlin/ngga/ring/printer/cpcl/CpclCommandBuilderTest.kt`

**Step 1: Tulis failing tests di `CpclCommandBuilderTest.kt`**
- Verifikasi header CPCL (`! <offset> <dpiX> <dpiY> <height> <qty>\r\n`).
- Verifikasi perintah `TEXT`, `LINE`, `BOX`, `BARCODE` (CODE128, EAN13, CODE39), `BARCODE QR`, bitmap (`EG` / `CG` compressed/expanded graphics via `ESCPosImageHelper`), `FORM`, dan auto-commit `PRINT`.
- Verifikasi extension `KmpPrinter.printCpcl(...)` & `PrinterSession.printCpcl(...)` menggunakan fake connector.

**Step 2: Jalankan test untuk memastikan fail sebelum implementasi**
Run: `.\gradlew.bat :printer:cpcl:jvmTest --no-daemon`
Expected: FAIL (class/module belum ada atau belum terimplementasi).

**Step 3: Implementasikan `CpclBarcode`, `CpclCommandBuilder`, dan `CpclExtensions`**
- `CpclBarcode` enum: `CODE128("128")`, `EAN13("EAN13")`, `CODE39("39")`, `UPCA("UPCA")`, `QR("QR")`.
- `CpclCommandBuilder(heightDots, copies = 1, offset = 0, dpiX = 200, dpiY = 200)`:
  - `text(x, y, data, font = 7, size = 0)`
  - `line(x0, y0, x1, y1, width = 1)`
  - `box(x0, y0, x1, y1, width = 1)`
  - `barcode(x, y, type, data, height = 80, width = 2, ratio = 1)`
  - `qrCode(x, y, data, size = 6)`
  - `image(rasterBytes, width, height, x, y)` & `image(grayscale, width, height, x, y, threshold = 128)` (menggunakan `ESCPosImageHelper` dari `:printer`)
  - `form()`, `print()`, `build()` (crlf `\r\n`).
- `CpclExtensions.kt`:
  - `suspend fun KmpPrinter.printCpcl(config: PrinterConfig, heightDots: Int = 600, copies: Int = 1, block: CpclCommandBuilder.() -> Unit): Flow<PrintStatus>` (+ overload `PrinterDevice` & `PrinterTransportConfig`)
  - `suspend fun PrinterSession.printCpcl(heightDots: Int = 600, copies: Int = 1, block: CpclCommandBuilder.() -> Unit): Flow<PrintStatus>`

**Step 4: Verifikasi lintas target**
Run: `.\gradlew.bat :printer:cpcl:jvmTest :printer:cpcl:testDebugUnitTest :printer:cpcl:jsBrowserTest :printer:cpcl:wasmJsBrowserTest --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 5: Commit**
`git commit -am "feat(cpcl): add standalone :printer:cpcl KMP module with CpclCommandBuilder and tests"`

---

### Task 3: Modul `:printer:starprnt` (Issue #10 — StarPRNT Mode)

**Files:**
- Create: `printer/starprnt/build.gradle.kts`
- Create: `printer/starprnt/consumer-rules.pro`
- Create: `printer/starprnt/src/commonMain/kotlin/ngga/ring/printer/starprnt/StarPrntCommandBuilder.kt`
- Create: `printer/starprnt/src/commonMain/kotlin/ngga/ring/printer/starprnt/StarPrntExtensions.kt`
- Create: `printer/starprnt/src/commonTest/kotlin/ngga/ring/printer/starprnt/StarPrntCommandBuilderTest.kt`

**Step 1: Tulis failing tests di `StarPrntCommandBuilderTest.kt`**
- Verifikasi perintah StarPRNT / Star Line Mode:
  - Initialize (`ESC @`)
  - Alignment (`ESC GS a 0|1|2`)
  - Bold (`ESC E` / `ESC F`), Underline (`ESC - 1|0`), Invert (`ESC 4` / `ESC 5`), Text size (`ESC i h w`)
  - Cut (`ESC d 2` / `ESC d 3`)
  - Cash drawer (`0x07` / `ESC 0x07`) & buzzer
  - Barcode 1D (`ESC b ... 0x1E`), QR Code (`ESC GS y ...`), dan Raster Image (`ESC G` / Star raster)
  - Extension `KmpPrinter.printStarPrnt(...)` & `PrinterSession.printStarPrnt(...)`.

**Step 2: Jalankan test untuk memastikan fail sebelum implementasi**
Run: `.\gradlew.bat :printer:starprnt:jvmTest --no-daemon`
Expected: FAIL.

**Step 3: Implementasikan `StarPrntCommandBuilder` & `StarPrntExtensions`**
- Konsisten dengan gaya DSL `ESCPosCommandBuilder` (`initialize`, `alignLeft`/`alignCenter`/`alignRight`, `bold`, `underline`, `invert`, `textSize`, `line`, `segmentedLine`, `divider`, `barcode`, `qrCode`, `image`, `feed`, `cut`, `openCashDrawer`, `build`).
- Memakai ulang `encodeString(...)`, `ESCPosTextLayout`, dan `ESCPosImageHelper` dari `:printer`.

**Step 4: Verifikasi lintas target**
Run: `.\gradlew.bat :printer:starprnt:jvmTest :printer:starprnt:testDebugUnitTest :printer:starprnt:jsBrowserTest :printer:starprnt:wasmJsBrowserTest --no-daemon`
Expected: `BUILD SUCCESSFUL`

**Step 5: Commit**
`git commit -am "feat(starprnt): add standalone :printer:starprnt KMP module with StarPrntCommandBuilder and tests"`

---

### Task 4: Integrasi CI, Publishing Pipeline, & Dokumentasi

**Files:**
- Modify: `.github/workflows/ci.yml`
- Modify: `.github/workflows/publish.yml`
- Modify: `build.gradle.kts` (`syncDocumentationVersion`)
- Modify: `README.md`
- Modify: `webside/content/docs/getting-started.md`

**Step 1: Update `ci.yml` & `publish.yml`**
- Tambahkan `:printer:cpcl`, `:printer:starprnt`, dan `:printer:ui` ke:
  - `Run JVM tests`, `Compile KMP targets`, `Compile Android library`, `Run Android unit tests`, `Run JS & WasmJS tests in Chrome headless`
  - `build-android` (`assembleRelease`), `build-ios` (`assemble*ReleaseXCFramework` + `iosSimulatorArm64Test`), `build-jvm` (`jvmJar`)
  - `deploy-github-maven` (`publishAllPublicationsToLocalRepoRepository` untuk keempat modul ke `build/unified-repo`)
  - `create-release` body snippet untuk 4 koordinat Maven (`kmp_printer`, `kmp_printer-cpcl`, `kmp_printer-starprnt`, `kmp_printer-ui`).

**Step 2: Update `syncDocumentationVersion` & dokumentasi**
- Pastikan regex `syncDocumentationVersion` di `build.gradle.kts` ikut meng-update versi `kmp_printer-cpcl` dan `kmp_printer-starprnt`.
- Dokumentasikan instalasi opsional per modul di `README.md`.

**Step 3: Commit**
`git commit -am "ci: wire :printer:cpcl, :printer:starprnt, and :printer:ui into CI and release workflows"`

---

### Task 5: Verifikasi Akhir Publikasi Independen (`.module` & `LocalRepo`)

**Step 1: Jalankan seluruh test & publikasi lokal untuk keempat modul**
```powershell
.\gradlew.bat :printer:jvmTest :printer:cpcl:jvmTest :printer:starprnt:jvmTest :printer:ui:jvmTest `
  :printer:testDebugUnitTest :printer:cpcl:testDebugUnitTest :printer:starprnt:testDebugUnitTest :printer:ui:testDebugUnitTest `
  :printer:jsBrowserTest :printer:cpcl:jsBrowserTest :printer:starprnt:jsBrowserTest `
  :printer:wasmJsBrowserTest :printer:cpcl:wasmJsBrowserTest :printer:starprnt:wasmJsBrowserTest `
  :printer:publishAllPublicationsToLocalRepoRepository `
  :printer:cpcl:publishAllPublicationsToLocalRepoRepository `
  :printer:starprnt:publishAllPublicationsToLocalRepoRepository `
  :printer:ui:publishAllPublicationsToLocalRepoRepository --no-daemon
```

**Step 2: Verifikasi file `.module` masing-masing modul**
- Cek bahwa `kmp_printer-cpcl`, `kmp_printer-starprnt`, dan `kmp_printer-ui` masing-masing memiliki seluruh varian platform (`android`, `iosarm64`, `iossimulatorarm64`, `jvm`, `js`, `wasm-js`) dan mendeklarasikan dependency ke `io.github.ringga-dev:kmp_printer` dengan versi yang sama.
- Verifikasi di sample app atau smoke build bahwa memasang hanya `kmp_printer-cpcl` atau hanya `kmp_printer-starprnt` bisa langsung dipakai tanpa perlu menginstal modul lain.
