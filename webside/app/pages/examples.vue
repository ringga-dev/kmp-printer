<script setup lang="ts">
const copiedId = ref<string | null>(null)

const copyCode = async (id: string, code: string) => {
  if (typeof navigator !== 'undefined' && navigator.clipboard) {
    await navigator.clipboard.writeText(code)
    copiedId.value = id
    setTimeout(() => {
      if (copiedId.value === id) copiedId.value = null
    }, 1800)
  }
}

const examples = [
  {
    id: 'escpos',
    badge: 'ESC/POS · kmp_printer-esc_pos',
    title: 'Thermal Retail Receipt & Template Engine',
    description: 'Build structured invoices, tables, NV stored logos, barcodes, QR codes, or parse server-driven JSON templates.',
    code: `import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.model.*
import ngga.ring.printer.print

val printer = KmpPrinter()
val config = NetworkPrinterConfig("Cashier", "192.168.1.50")

printer.print(config) {
    alignCenter()
    bold(true)
    line("ENTERPRISE STORE")
    bold(false)
    divider('=')
    alignLeft()
    tableRow(listOf("Item", "Qty", "Subtotal"), listOf(2, 1, 1))
    tableRow(listOf("Arabica 250g", "2x", "130.000"), listOf(2, 1, 1))
    divider()
    qrCodeNative("TRX-2026-8810", center = true)
    feed(3)
    cut()
}.collect { println(it) }`
  },
  {
    id: 'cpcl',
    badge: 'CPCL · kmp_printer-cpcl',
    title: 'Mobile Courier Waybill (Zebra / Bixolon / HPRT)',
    description: 'Emit CPCL text, lines, bordered recipient boxes, 1D barcodes, QR codes, and Floyd-Steinberg dithered bitmaps.',
    code: `import ngga.ring.printer.cpcl.CpclBarcode
import ngga.ring.printer.cpcl.CpclSupportedPrinters
import ngga.ring.printer.cpcl.printCpcl

val zq520 = CpclSupportedPrinters.findModel("ZQ520").first()
    .toPrinterConfig(address = "AA:BB:CC:DD:EE:FF")

printer.printCpcl(zq520, heightDots = 620, copies = 1) {
    pageWidth(576)
    setBold(1)
    text(x = 24, y = 24, font = 7, size = 1, data = "KMP EXPRESS - WAYBILL")
    setBold(0)
    line(x0 = 24, y0 = 64, x1 = 552, y1 = 64, width = 3)
    barcode(x = 24, y = 84, type = CpclBarcode.CODE128, data = "EXP-99210", height = 80)
    box(x0 = 24, y0 = 200, x1 = 552, y1 = 440, width = 2)
    text(x = 40, y = 224, data = "TO: Budi Santoso")
    qrCode(x = 380, y = 240, data = "https://track.example/EXP-99210", size = 5)
}.collect { println(it) }`
  },
  {
    id: 'starprnt',
    badge: 'StarPRNT · kmp_printer-starprnt',
    title: 'Star Micronics POS Receipt & Cash Drawer',
    description: 'Native Star Line Mode styling, raster graphics, paper cutting, buzzer alerts, and drawer kick commands.',
    code: `import ngga.ring.printer.starprnt.StarPrntBarcode
import ngga.ring.printer.starprnt.StarPrntSupportedPrinters
import ngga.ring.printer.starprnt.printStarPrnt

val starConfig = StarPrntSupportedPrinters.findModel("TSP100III").first()
    .toPrinterConfig(address = "192.168.1.77")

printer.printStarPrnt(starConfig) {
    alignCenter()
    bold(true)
    textSize(width = 2, height = 2)
    line("STAR CAFE POS")
    textSize(1, 1)
    bold(false)
    divider('=')
    segmentedLine("TOTAL", "Rp 81.000")
    barcode("ORD-2026-042", type = StarPrntBarcode.CODE128)
    qrCode("https://pos.example/ORD-2026-042", cellSize = 4)
    cut(full = true)
    openCashDrawer(pin = 0)
}.collect { println(it) }`
  },
  {
    id: 'tspl',
    badge: 'TSPL · kmp_printer-esc_pos',
    title: 'Adhesive Product & Barcode Labels',
    description: 'Configure millimeter sticker dimensions, gap spacing, Code128 barcodes, QR codes, and copy counts.',
    code: `import ngga.ring.printer.TsplSupportedPrinters
import ngga.ring.printer.printLabel

val tscSpec = TsplSupportedPrinters.findModel("TE200").first()
val tscConfig = tscSpec.toPrinterConfig(address = "USB_RAW:1203:0271")

printer.printLabel(tscConfig, widthMm = 40.0, heightMm = 30.0) {
    direction(0)
    text(x = 16, y = 16, content = "COLD BREW 250ML", font = "3")
    text(x = 16, y = 50, content = "Rp 28.000", font = "2")
    barcode(x = 16, y = 88, data = "SKU-884210", type = "128", height = 48)
    qrcode(x = 220, y = 84, data = "https://catalog.example/SKU-884210")
    print(sets = 1, copies = 2)
}.collect { println(it) }`
  },
  {
    id: 'ui-catalog',
    badge: 'Compose UI + Catalog · kmp_printer-ui / kmp_printer',
    title: 'Catalog Lookup + Adaptive ThermalPreview UI',
    description: 'Search built-in supported printer catalogs and render authentic paper previews in Compose Multiplatform.',
    code: `import ngga.ring.printer.KmpPrinterCatalog
import ngga.ring.printer.receiptService
import ngga.ring.printer.ui.components.ThermalReceiptPreview
import ngga.ring.printer.ui.theme.ReceiptPaperTheme
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.from

val config = KmpPrinterCatalog.findModel("TM-T82").first()
    .toPrinterConfig(address = "192.168.1.50")

val blocks = printer.receiptService.generateTestPreview(config)
val preview = PreviewResult.from(blocks, ESCPosConfig(charsPerLine = 42, paperWidthDots = 576))

ThermalReceiptPreview(
    previewResult = preview,
    theme = ReceiptPaperTheme.ClassicThermal,
    showCutEdgeZigzag = true
)`
  }
]
</script>

<template>
  <div class="max-w-7xl mx-auto px-4 sm:px-6 py-16 space-y-12">
    <div class="max-w-3xl space-y-4">
      <span class="enterprise-badge">v3.0 Cookbook</span>
      <h1 class="text-4xl sm:text-5xl font-black tracking-tight text-slate-950 dark:text-white">
        Implementation Examples
      </h1>
      <p class="text-lg text-slate-600 dark:text-slate-400">
        Production-ready Kotlin Multiplatform snippets across every protocol module, hardware catalog, and Compose UI component.
      </p>
    </div>

    <div class="space-y-8">
      <div
        v-for="item in examples"
        :key="item.id"
        class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 overflow-hidden shadow-sm"
      >
        <div class="p-6 sm:p-8 grid lg:grid-cols-12 gap-8 items-start">
          <div class="lg:col-span-5 space-y-3">
            <span class="inline-block px-2.5 py-1 rounded-md text-xs font-mono font-bold bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 border border-emerald-500/20">
              {{ item.badge }}
            </span>
            <h2 class="text-2xl font-bold text-slate-950 dark:text-white">
              {{ item.title }}
            </h2>
            <p class="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">
              {{ item.description }}
            </p>
            <div class="pt-2">
              <button
                type="button"
                class="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-bold bg-slate-100 dark:bg-slate-800 hover:bg-emerald-500/15 text-slate-800 dark:text-slate-200 transition-colors cursor-pointer"
                @click="copyCode(item.id, item.code)"
              >
                <UIcon :name="copiedId === item.id ? 'i-heroicons-check' : 'i-heroicons-clipboard-document'" class="w-4 h-4 text-emerald-600 dark:text-emerald-400" />
                <span>{{ copiedId === item.id ? 'Copied Kotlin snippet' : 'Copy Kotlin snippet' }}</span>
              </button>
            </div>
          </div>

          <div class="lg:col-span-7">
            <pre class="rounded-xl bg-[#0d1117] text-slate-100 p-5 text-xs font-mono overflow-x-auto border border-slate-800 shadow-inner"><code>{{ item.code }}</code></pre>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
