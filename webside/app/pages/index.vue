<script setup lang="ts">
definePageMeta({
  layout: 'default'
})

type ModuleKey = 'umbrella' | 'esc_pos' | 'cpcl' | 'starprnt' | 'ui'
type ProtocolKey = 'escpos' | 'cpcl' | 'starprnt' | 'tspl'

const selectedChannel = ref<'stable' | 'snapshot'>('stable')
const selectedModule = ref<ModuleKey>('umbrella')
const activeProtocol = ref<ProtocolKey>('escpos')
const copiedSnippet = ref(false)
const quickSearch = ref('')

const activeVersion = computed(() =>
  selectedChannel.value === 'stable' ? '3.0.0' : '2.4.3-SNAPSHOT'
)

const moduleOptions: Record<ModuleKey, { label: string; artifact: string; summary: string; badge: string }> = {
  umbrella: {
    label: 'All-in-One',
    artifact: 'kmp_printer',
    summary: 'Bundles core, ESC/POS, TSPL, CPCL, StarPRNT, Compose UI, and KmpPrinterCatalog.',
    badge: 'Umbrella'
  },
  esc_pos: {
    label: 'ESC/POS & TSPL',
    artifact: 'kmp_printer-esc_pos',
    summary: 'Headless thermal receipt engine, PDF/virtual renderers, NV logo caching, and TSPL labels.',
    badge: 'Receipts & Labels'
  },
  cpcl: {
    label: 'CPCL Waybill',
    artifact: 'kmp_printer-cpcl',
    summary: 'Mobile courier waybills & labels for Zebra, Bixolon, HPRT, and TSC portable printers.',
    badge: 'Mobile Logistics'
  },
  starprnt: {
    label: 'StarPRNT POS',
    artifact: 'kmp_printer-starprnt',
    summary: 'Star Line Mode & Raster graphics for Star Micronics TSP, mPOP, and mC-Print printers.',
    badge: 'Star Micronics'
  },
  ui: {
    label: 'Compose UI',
    artifact: 'kmp_printer-ui',
    summary: 'Adaptive Material 3 discovery sheet, status badges, device cards, and receipt paper preview.',
    badge: 'Compose UI'
  }
}

const gradleSnippet = computed(() => {
  const mod = moduleOptions[selectedModule.value]
  return `implementation("io.github.ringga-dev:${mod.artifact}:${activeVersion.value}")`
})

const copyGradle = async () => {
  if (typeof navigator !== 'undefined' && navigator.clipboard) {
    await navigator.clipboard.writeText(gradleSnippet.value)
    copiedSnippet.value = true
    setTimeout(() => {
      copiedSnippet.value = false
    }, 1800)
  }
}

const protocolDemos: Record<ProtocolKey, {
  label: string
  module: string
  title: string
  subtitle: string
  widthTag: string
  lines: Array<{ left: string; right?: string; bold?: boolean; center?: boolean; divider?: boolean }>
  codeFooter: string
  kotlinPreview: string
}> = {
  escpos: {
    label: 'ESC/POS',
    module: 'kmp_printer-esc_pos',
    title: 'KOPI NUSANTARA POS',
    subtitle: 'Jl. Sudirman No. 42 · Jakarta',
    widthTag: '80mm · ESC/POS',
    lines: [
      { left: 'Order #KMP-8821', right: 'Cashier 01' },
      { left: '', divider: true },
      { left: '2x Espresso Tonic', right: 'Rp 64.000' },
      { left: '1x Almond Croissant', right: 'Rp 38.000' },
      { left: '', divider: true },
      { left: 'TOTAL', right: 'Rp 102.000', bold: true },
      { left: 'QRIS PAID', center: true, bold: true }
    ],
    codeFooter: 'ESCPosCommandBuilder -> 214 bytes',
    kotlinPreview: `printer.print(config) {\n  alignCenter(); bold(true)\n  line("KOPI NUSANTARA POS")\n  tableRow(listOf("2x Espresso", "64.000"))\n  qrCodeNative("INV-8821"); cut()\n}`
  },
  cpcl: {
    label: 'CPCL',
    module: 'kmp_printer-cpcl',
    title: 'KMP EXPRESS · WAYBILL',
    subtitle: 'Zebra ZQ520 · 203 DPI',
    widthTag: '104mm · CPCL',
    lines: [
      { left: 'AWB: KMP-EXP-99210', bold: true },
      { left: '', divider: true },
      { left: 'TO: Budi Santoso' },
      { left: 'Jakarta Selatan 12190' },
      { left: '', divider: true },
      { left: '[ |||| || ||| |||| ]', center: true, bold: true },
      { left: 'POD: REGULER · 1.2 KG', right: 'COD Rp 0' }
    ],
    codeFooter: '! 0 200 200 620 1 ... PRINT',
    kotlinPreview: `printer.printCpcl(zebraConfig, heightDots = 620) {\n  pageWidth(576); setBold(1)\n  text(24, 24, "KMP EXPRESS")\n  barcode(24, 84, CpclBarcode.CODE128, "EXP99210")\n  qrCode(390, 220, "https://track.dev/99210")\n}`
  },
  starprnt: {
    label: 'StarPRNT',
    module: 'kmp_printer-starprnt',
    title: 'STAR BISTRO · KITCHEN',
    subtitle: 'Star mC-Print3 · LAN',
    widthTag: '80mm · Star Line',
    lines: [
      { left: 'TABLE #08 · DINE IN', center: true, bold: true },
      { left: '', divider: true },
      { left: '1x Wagyu Burger', right: 'Medium' },
      { left: '2x Truffle Fries', right: 'Extra Salt' },
      { left: '', divider: true },
      { left: 'CASH DRAWER PULSE', right: '0x07', bold: true }
    ],
    codeFooter: 'ESC @ ... ESC d 02 + 0x07',
    kotlinPreview: `printer.printStarPrnt(starConfig) {\n  alignCenter(); textSize(2, 2)\n  line("STAR BISTRO")\n  segmentedLine("1x Wagyu Burger", "Medium")\n  cut(full = true); openCashDrawer(0)\n}`
  },
  tspl: {
    label: 'TSPL',
    module: 'kmp_printer-esc_pos',
    title: 'COLD BREW 250ML',
    subtitle: 'TSC TE200 · 40x30mm Sticker',
    widthTag: '40x30mm · TSPL',
    lines: [
      { left: 'SKU: SKU-884210', bold: true },
      { left: 'EXP: 12/2026', right: 'Rp 28.000', bold: true },
      { left: '', divider: true },
      { left: '|||||| || ||| |||| |||', center: true, bold: true },
      { left: '8 991234 567890', center: true }
    ],
    codeFooter: 'SIZE 40 mm, 30 mm ... PRINT 1,1',
    kotlinPreview: `printer.printLabel(tscUsb, 40.0, 30.0) {\n  text(16, 16, "COLD BREW 250ML")\n  barcode(16, 88, "SKU-884210", "128")\n  qrcode(220, 84, "https://shop.dev/884210")\n}`
  }
}

const modularBoxes = [
  {
    name: ':printer:umbrella',
    artifact: 'kmp_printer',
    role: 'All-in-One Bundle',
    detail: 'Re-exports all 4 protocol/UI modules + core and adds unified KmpPrinterCatalog.',
    color: 'border-emerald-500/40 bg-emerald-500/5'
  },
  {
    name: ':printer:esc_pos',
    artifact: 'kmp_printer-esc_pos',
    role: 'ESC/POS + TSPL Engine',
    detail: 'ESCPosCommandBuilder, ReceiptService, templates, NV logo caching, PDF/SVG/virtual renderer & TsplCommandBuilder.',
    color: 'border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/70'
  },
  {
    name: ':printer:cpcl',
    artifact: 'kmp_printer-cpcl',
    role: 'CPCL Mobile Labels',
    detail: 'Pure-Kotlin CPCL courier waybill DSL, CODE128/EAN13/QR, EG graphics & Floyd-Steinberg dithering.',
    color: 'border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/70'
  },
  {
    name: ':printer:starprnt',
    artifact: 'kmp_printer-starprnt',
    role: 'Star Micronics POS',
    detail: 'Star Line Mode styling, raster mode bitmaps (ESC * r A/B), buzzer, cut, and cash drawer pulse.',
    color: 'border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/70'
  },
  {
    name: ':printer:ui',
    artifact: 'kmp_printer-ui',
    role: 'Compose Multiplatform UI',
    detail: 'PrinterDiscoverySheet, PrinterDiscoveryState, ThermalReceiptPreview, PaperCutDecoration & themes.',
    color: 'border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/70'
  },
  {
    name: ':printer:core',
    artifact: 'kmp_printer-core',
    role: 'Shared Transport Core',
    detail: 'Android, iOS, JVM, JS & WasmJS connectors, KmpPrinter, PrinterSession, diagnostics, image/charset tools.',
    color: 'border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/70'
  }
]

const catalogPreviewList = [
  { brand: 'Epson', model: 'TM-T82 / TM-T88VI', protocol: 'ESC/POS', width: '80mm', transports: 'USB · NET · BT · SERIAL' },
  { brand: 'Zebra', model: 'ZQ520 / ZQ521 / ZQ320', protocol: 'CPCL', width: '48–104mm', transports: 'BT · BLE · USB · NET' },
  { brand: 'Star Micronics', model: 'TSP100III / mPOP / mC-Print3', protocol: 'StarPRNT', width: '58–80mm', transports: 'USB · NET · BT · BLE' },
  { brand: 'TSC', model: 'TTP-244 Pro / TE200 / Alpha-3R', protocol: 'TSPL / CPCL', width: '72–108mm', transports: 'USB · NET · BT · SERIAL' },
  { brand: 'HPRT', model: 'HM-A300 / HM-T300 / N41', protocol: 'CPCL / TSPL', width: '72–108mm', transports: 'BT · BLE · USB' },
  { brand: 'Bixolon', model: 'SRP-350III / SPP-R310 / XM7-40', protocol: 'ESC/POS / CPCL', width: '48–104mm', transports: 'BT · BLE · USB · NET' },
  { brand: 'XPrinter', model: 'XP-58IIH / XP-80C / XP-420B', protocol: 'ESC/POS / TSPL', width: '58–108mm', transports: 'BT · USB · NET' },
  { brand: 'Sunmi', model: 'InnerPrinter 58/80 / NT310', protocol: 'ESC/POS', width: '58–80mm', transports: 'BT · SERIAL · USB · NET' }
]

const filteredSpotlight = computed(() => {
  const q = quickSearch.value.trim().toLowerCase()
  if (!q) return catalogPreviewList
  return catalogPreviewList.filter(
    item =>
      item.brand.toLowerCase().includes(q) ||
      item.model.toLowerCase().includes(q) ||
      item.protocol.toLowerCase().includes(q)
  )
})
</script>

<template>
  <div>
    <!-- Hero Split Section -->
    <section class="relative overflow-hidden bg-dot-matrix border-b border-slate-200/80 dark:border-slate-800/80">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 pt-14 pb-20 lg:pt-20 lg:pb-24">
        <div class="grid lg:grid-cols-12 gap-12 items-start">
          <!-- Left Column: Identity + Interactive Dependency Switcher -->
          <div class="lg:col-span-7 space-y-7 animate-fade-rise">
            <div class="flex flex-wrap items-center gap-2.5">
              <span class="enterprise-badge">
                <UIcon name="i-heroicons-sparkles-solid" class="w-3.5 h-3.5" />
                Release v3.0.0 · Modular Architecture
              </span>
              <span class="text-xs font-mono text-slate-500 dark:text-slate-400">
                Kotlin 2.3.20 · Compose 1.10.3
              </span>
            </div>

            <h1 class="text-4xl sm:text-6xl font-black tracking-tight text-slate-950 dark:text-white leading-[1.03]">
              Thermal printing, <br />
              <span class="text-emerald-600 dark:text-emerald-400">modular</span> across every target.
            </h1>

            <p class="text-lg text-slate-600 dark:text-slate-300 max-w-2xl leading-relaxed">
              One consistent Kotlin Multiplatform suite for <strong>ESC/POS</strong>, <strong>TSPL</strong>, <strong>CPCL</strong>, <strong>StarPRNT</strong>, and <strong>Compose UI</strong>. Install the all-in-one bundle or ship only the exact protocol module your app requires.
            </p>

            <!-- Interactive Module Install Card -->
            <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-4 sm:p-5 shadow-xl shadow-slate-900/5 space-y-4">
              <div class="flex flex-wrap items-center justify-between gap-2">
                <div class="flex flex-wrap gap-1.5">
                  <button
                    v-for="(item, key) in moduleOptions"
                    :key="key"
                    type="button"
                    class="px-3 py-1.5 rounded-lg text-xs font-bold transition-all cursor-pointer"
                    :class="selectedModule === key
                      ? 'bg-emerald-600 text-white shadow-sm'
                      : 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-slate-700'"
                    @click="selectedModule = key as ModuleKey"
                  >
                    {{ item.label }}
                  </button>
                </div>

                <div class="inline-flex rounded-lg p-0.5 bg-slate-100 dark:bg-slate-800 text-[11px] font-bold">
                  <button
                    type="button"
                    class="px-2.5 py-1 rounded-md transition-colors cursor-pointer"
                    :class="selectedChannel === 'stable' ? 'bg-white dark:bg-slate-950 text-emerald-600 dark:text-emerald-400 shadow-xs' : 'text-slate-500'"
                    @click="selectedChannel = 'stable'"
                  >
                    3.0.0 Stable
                  </button>
                  <button
                    type="button"
                    class="px-2.5 py-1 rounded-md transition-colors cursor-pointer"
                    :class="selectedChannel === 'snapshot' ? 'bg-white dark:bg-slate-950 text-emerald-600 dark:text-emerald-400 shadow-xs' : 'text-slate-500'"
                    @click="selectedChannel = 'snapshot'"
                  >
                    2.4.3-SNAPSHOT
                  </button>
                </div>
              </div>

              <div class="flex items-center justify-between gap-3 rounded-xl bg-slate-950 px-4 py-3 text-emerald-300 font-mono text-xs sm:text-sm border border-slate-800">
                <span class="overflow-x-auto whitespace-nowrap">{{ gradleSnippet }}</span>
                <button
                  type="button"
                  class="shrink-0 inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-sans font-semibold cursor-pointer transition-colors"
                  @click="copyGradle"
                >
                  <UIcon :name="copiedSnippet ? 'i-heroicons-check' : 'i-heroicons-clipboard-document'" class="w-4 h-4 text-emerald-400" />
                  <span>{{ copiedSnippet ? 'Copied' : 'Copy' }}</span>
                </button>
              </div>

              <div class="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500 dark:text-slate-400">
                <span>{{ moduleOptions[selectedModule].summary }}</span>
                <span class="font-mono text-[11px] text-emerald-700 dark:text-emerald-400 font-semibold">
                  {{ selectedModule === 'umbrella' ? 'Includes :core + all 4' : 'Auto-pulls kmp_printer-core' }}
                </span>
              </div>
            </div>

            <div class="flex flex-wrap gap-3 pt-1">
              <UButton to="/docs/getting-started" size="lg" color="primary" class="font-bold px-6">
                Read Documentation
              </UButton>
              <UButton to="/docs/supported-printers" size="lg" color="neutral" variant="outline" class="font-bold px-6">
                Supported Printers
              </UButton>
              <UButton to="/examples" size="lg" color="neutral" variant="ghost" class="font-bold px-5">
                Interactive Examples &rarr;
              </UButton>
            </div>
          </div>

          <!-- Right Column: Interactive Thermal Paper Simulator -->
          <div class="lg:col-span-5 space-y-4">
            <div class="flex items-center justify-between gap-2 px-1">
              <span class="text-xs font-bold uppercase tracking-widest text-slate-500 dark:text-slate-400">
                Live Protocol Output
              </span>
              <div class="flex flex-wrap gap-1">
                <button
                  v-for="(demo, pKey) in protocolDemos"
                  :key="pKey"
                  type="button"
                  class="px-2.5 py-1 rounded-md text-xs font-bold transition-colors cursor-pointer"
                  :class="activeProtocol === pKey
                    ? 'bg-slate-900 dark:bg-emerald-600 text-white'
                    : 'bg-white/80 dark:bg-slate-900 text-slate-600 dark:text-slate-300 border border-slate-200 dark:border-slate-800'"
                  @click="activeProtocol = pKey as ProtocolKey"
                >
                  {{ demo.label }}
                </button>
              </div>
            </div>

            <!-- Serrated Thermal Paper Feed -->
            <div class="thermal-paper-shell max-w-md mx-auto lg:max-w-none">
              <div class="thermal-zigzag-top" />
              <div class="thermal-paper px-6 py-5 space-y-3 text-xs">
                <div class="flex items-center justify-between text-[10px] text-slate-500 uppercase tracking-wider">
                  <span>{{ protocolDemos[activeProtocol].module }}</span>
                  <span>{{ protocolDemos[activeProtocol].widthTag }}</span>
                </div>

                <div class="text-center pt-1 pb-2 border-b border-dashed border-slate-400/70">
                  <div class="text-sm font-extrabold tracking-tight">{{ protocolDemos[activeProtocol].title }}</div>
                  <div class="text-[11px] text-slate-600">{{ protocolDemos[activeProtocol].subtitle }}</div>
                </div>

                <div class="space-y-1.5 py-1">
                  <template v-for="(row, idx) in protocolDemos[activeProtocol].lines" :key="idx">
                    <div v-if="row.divider" class="border-t border-dashed border-slate-400/70 my-2" />
                    <div
                      v-else
                      class="flex justify-between gap-2"
                      :class="[row.bold ? 'font-extrabold' : '', row.center ? 'justify-center text-center' : '']"
                    >
                      <span>{{ row.left }}</span>
                      <span v-if="row.right">{{ row.right }}</span>
                    </div>
                  </template>
                </div>

                <div class="pt-3 border-t border-dashed border-slate-400/70 flex items-center justify-between text-[10px] text-slate-500">
                  <span>{{ protocolDemos[activeProtocol].codeFooter }}</span>
                  <span>OK</span>
                </div>
              </div>
              <div class="thermal-zigzag-bottom" />
            </div>

            <pre class="rounded-xl bg-slate-950 text-emerald-300 text-xs font-mono p-4 border border-slate-800 overflow-x-auto shadow-lg"><code>{{ protocolDemos[activeProtocol].kotlinPreview }}</code></pre>
          </div>
        </div>
      </div>
    </section>

    <!-- 6-Module Architecture -->
    <section class="max-w-7xl mx-auto px-4 sm:px-6 py-20">
      <div class="flex flex-col md:flex-row md:items-end justify-between gap-4 mb-10">
        <div>
          <span class="enterprise-badge mb-2">v3.0 Architecture</span>
          <h2 class="text-3xl font-black tracking-tight text-slate-950 dark:text-white">
            Six clean modules, zero dead weight.
          </h2>
        </div>
        <NuxtLink to="/docs/api-migration" class="text-sm font-bold text-emerald-600 dark:text-emerald-400 hover:underline">
          View v3.0 migration notes &rarr;
        </NuxtLink>
      </div>

      <div class="grid md:grid-cols-2 lg:grid-cols-3 gap-5">
        <div
          v-for="mod in modularBoxes"
          :key="mod.name"
          class="rounded-2xl p-6 border transition-all hover:shadow-lg"
          :class="mod.color"
        >
          <div class="flex items-center justify-between gap-2 mb-3">
            <code class="text-xs font-mono font-bold text-emerald-700 dark:text-emerald-300 bg-emerald-500/10 px-2 py-0.5 rounded">
              {{ mod.name }}
            </code>
            <span class="text-[11px] font-mono text-slate-500">{{ mod.artifact }}</span>
          </div>
          <h3 class="text-lg font-bold text-slate-900 dark:text-white mb-2">{{ mod.role }}</h3>
          <p class="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">{{ mod.detail }}</p>
        </div>
      </div>
    </section>

    <!-- Supported Hardware Spotlight -->
    <section class="border-y border-slate-200/80 dark:border-slate-800/80 bg-white/60 dark:bg-slate-900/30 py-20">
      <div class="max-w-7xl mx-auto px-4 sm:px-6">
        <div class="flex flex-col md:flex-row md:items-center justify-between gap-6 mb-8">
          <div>
            <span class="enterprise-badge mb-2">Built-in PrinterCatalog</span>
            <h2 class="text-3xl font-black tracking-tight text-slate-950 dark:text-white">
              Verified hardware profiles ready out of the box.
            </h2>
          </div>

          <div class="w-full md:w-80">
            <UInput
              v-model="quickSearch"
              icon="i-heroicons-magnifying-glass"
              placeholder="Filter Epson, Zebra, Star, HPRT..."
              size="md"
            />
          </div>
        </div>

        <div class="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <div
            v-for="item in filteredSpotlight"
            :key="item.brand + item.model"
            class="rounded-xl p-4 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 space-y-2"
          >
            <div class="flex items-center justify-between">
              <span class="text-xs font-extrabold uppercase tracking-wider text-emerald-600 dark:text-emerald-400">{{ item.brand }}</span>
              <span class="text-[10px] font-mono px-2 py-0.5 rounded bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">{{ item.protocol }}</span>
            </div>
            <div class="text-sm font-bold text-slate-900 dark:text-white">{{ item.model }}</div>
            <div class="text-[11px] font-mono text-slate-500">{{ item.width }} · {{ item.transports }}</div>
          </div>
        </div>

        <div class="mt-8 flex justify-center">
          <UButton to="/docs/supported-printers" color="neutral" variant="outline" class="font-bold">
            Explore Full Brand &amp; Model Catalog &rarr;
          </UButton>
        </div>
      </div>
    </section>

    <!-- Diagnostics Telemetry + Multiplatform Targets -->
    <section class="max-w-7xl mx-auto px-4 sm:px-6 py-20 space-y-16">
      <div class="grid lg:grid-cols-2 gap-12 items-center">
        <div class="space-y-6">
          <span class="enterprise-badge">Diagnostics &amp; Reliability</span>
          <h2 class="text-3xl font-black tracking-tight text-slate-950 dark:text-white">
            Transport-aware hardware diagnostics built into <code class="text-emerald-600 dark:text-emerald-400">:printer:core</code>.
          </h2>
          <p class="text-slate-600 dark:text-slate-400 leading-relaxed">
            Inspect WinUSB/udev permissions, Bluetooth Classic port scoring, BLE bridge health, real-time <code>DLE EOT</code> status readback, and mutex-protected print queues without platform guesswork.
          </p>
          <div class="grid sm:grid-cols-2 gap-4">
            <div class="p-4 rounded-xl bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800">
              <div class="text-sm font-bold mb-1">diagnoseUsb / Ble / Serial</div>
              <p class="text-xs text-slate-500 dark:text-slate-400">Actionable failure codes, udev hints, and bridge probes.</p>
            </div>
            <div class="p-4 rounded-xl bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800">
              <div class="text-sm font-bold mb-1">Parallel PrinterSession</div>
              <p class="text-xs text-slate-500 dark:text-slate-400">Print cashier + kitchen receipts concurrently with per-session state.</p>
            </div>
          </div>
        </div>

        <div class="console-box h-72">
          <div class="text-slate-500 mb-2"># KmpPrinter Telemetry Session</div>
          <div class="text-slate-400 mb-1.5">[INFO/CORE] KmpPrinterCatalog loaded: ESC/POS, TSPL, CPCL, StarPRNT</div>
          <div class="text-emerald-400 mb-1.5">[DIAG/USB] Bulk OUT + Bulk IN verified (Epson TM-T88VI)</div>
          <div class="text-sky-400 mb-1.5">[SESSION] cashier.openSession() &amp; kitchen.openSession() active</div>
          <div class="text-amber-300 mb-1.5">[CPCL] Waybill payload 312 bytes -> Zebra ZQ520 (Bluetooth)</div>
          <div class="text-emerald-300 mb-1.5">[STAR] Cash drawer pin=0 pulsed · Cut complete</div>
          <div class="text-emerald-400 mb-1.5">[STATUS] isStatusSupported=true, online=true, paperOk=true</div>
          <div class="animate-pulse">_</div>
        </div>
      </div>

      <div class="pt-8 border-t border-slate-200 dark:border-slate-800">
        <p class="text-center text-xs font-bold tracking-[0.2em] text-slate-400 uppercase mb-8">
          Verified Multiplatform Targets
        </p>
        <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-4">
          <PlatformIcon name="Android" detail="BT · BLE · USB · TCP" icon="i-simple-icons-android" />
          <PlatformIcon name="iOS" detail="CoreBluetooth · TCP" icon="i-simple-icons-apple" />
          <PlatformIcon name="JVM Desktop" detail="USB · Serial · TCP · Spool" icon="i-simple-icons-openjdk" />
          <PlatformIcon name="Web JS" detail="WebUSB · WebBLE · Canvas" icon="i-simple-icons-javascript" />
          <PlatformIcon name="WasmJS" detail="Unified webMain Drivers" icon="i-simple-icons-webassembly" />
        </div>
      </div>
    </section>
  </div>
</template>
