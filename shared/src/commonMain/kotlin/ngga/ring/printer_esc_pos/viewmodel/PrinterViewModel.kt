package ngga.ring.printer_esc_pos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.ImageBitmap
import ngga.ring.printer.KmpPrinter
import ngga.ring.printer.KmpPrinterCatalog
import ngga.ring.printer.TsplSupportedPrinters
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.cpcl.CpclBarcode
import ngga.ring.printer.cpcl.CpclCommandBuilder
import ngga.ring.printer.cpcl.CpclSupportedPrinters
import ngga.ring.printer.cpcl.CpclVirtualRenderer
import ngga.ring.printer.cpcl.printCpcl
import ngga.ring.printer.escpos.EscPosSupportedPrinters
import ngga.ring.printer.model.*
import ngga.ring.printer.newCommandBuilder
import ngga.ring.printer.printLabel
import ngga.ring.printer.printTestPage
import ngga.ring.printer.receiptService
import ngga.ring.printer.starprnt.StarPrntBarcode
import ngga.ring.printer.starprnt.StarPrntCommandBuilder
import ngga.ring.printer.starprnt.StarPrntSupportedPrinters
import ngga.ring.printer.starprnt.StarPrntVirtualRenderer
import ngga.ring.printer.starprnt.printStarPrnt
import ngga.ring.printer.util.ConnectionState
import ngga.ring.printer.util.escpos.ESCPosConfig
import ngga.ring.printer.util.escpos.TextAlignment
import ngga.ring.printer.util.markup.html
import ngga.ring.printer.util.markup.markdown
import ngga.ring.printer.util.platform.ESCPosImageHelper
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.from
import ngga.ring.printer.util.tspl.TsplCommandBuilder
import ngga.ring.printer.util.tspl.TsplVirtualRenderer

class PrinterViewModel : ViewModel() {
    private val printer = KmpPrinter()

    // --- Config State ---
    private val _config = MutableStateFlow(PrinterConfig(name = "Not Selected", connectionType = "VIRTUAL", address = ""))
    val config: StateFlow<PrinterConfig> = _config.asStateFlow()

    private val _showVirtual = MutableStateFlow(false)
    val showVirtual: StateFlow<Boolean> = _showVirtual.asStateFlow()

    // --- Discovery State ---
    private val _discoveryMode = MutableStateFlow("NETWORK")
    val discoveryMode: StateFlow<String> = _discoveryMode.asStateFlow()

    private val _discoveredPrinters = MutableStateFlow<List<DiscoveredPrinter>>(emptyList())
    val discoveredPrinters: StateFlow<List<DiscoveredPrinter>> = _discoveredPrinters.asStateFlow()

    private val _discoveryLog = MutableStateFlow("Ready")
    val discoveryLog: StateFlow<String> = _discoveryLog.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var _discoveryJob: Job? = null

    private val _availableModes = MutableStateFlow(listOf("BLUETOOTH", "USB", "NETWORK", "SERIAL"))
    val availableModes: StateFlow<List<String>> = _availableModes.asStateFlow()

    // --- Code Preview State ---
    private val _rawCommandHex = MutableStateFlow("")
    val rawCommandHex: StateFlow<String> = _rawCommandHex.asStateFlow()

    private val _rawCommandBytes = MutableStateFlow(0)
    val rawCommandBytes: StateFlow<Int> = _rawCommandBytes.asStateFlow()

    // --- Connection & Print State ---
    val connectionState: StateFlow<ConnectionState> = printer.connectionState

    private val _printStatus = MutableStateFlow<PrintStatus>(PrintStatus.Idle)
    val printStatus: StateFlow<PrintStatus> = _printStatus.asStateFlow()

    private val _isPrinting = MutableStateFlow(false)
    val isPrinting: StateFlow<Boolean> = _isPrinting.asStateFlow()

    // --- Printer Monitoring State ---
    private val _printerHealth = MutableStateFlow<PrinterStatus?>(null)
    val printerHealth: StateFlow<PrinterStatus?> = _printerHealth.asStateFlow()

    private var _monitorJob: Job? = null

    private val _previewResult = MutableStateFlow(PreviewResult.EMPTY)
    val previewResult: StateFlow<PreviewResult> = _previewResult.asStateFlow()

    // --- Logo State ---
    private val _originalLogoSource = MutableStateFlow<Any?>(null)
    private val _selectedLogoBytes = MutableStateFlow<ByteArray?>(null)
    private val _logoWidth = MutableStateFlow(0)
    private val _logoHeight = MutableStateFlow(0)
    
    private val _logoPreview = MutableStateFlow<ImageBitmap?>(null)
    val logoPreview: StateFlow<ImageBitmap?> = _logoPreview.asStateFlow()

    // --- Profile & Feature State ---
    private val _barcodeType = MutableStateFlow(BarcodeType.CODE128)
    val barcodeType: StateFlow<BarcodeType> = _barcodeType.asStateFlow()

    private val _qrLevel = MutableStateFlow(QRCodeLevel.L)
    val qrLevel: StateFlow<QRCodeLevel> = _qrLevel.asStateFlow()

    private val _charset = MutableStateFlow(PrinterCharset.UTF8)
    val charset: StateFlow<PrinterCharset> = _charset.asStateFlow()

    private val _printQuality = MutableStateFlow(PrintQuality.Default)
    val printQuality: StateFlow<PrintQuality> = _printQuality.asStateFlow()

    // --- Multi-Protocol Studio & Catalog State ---
    private val _activeStudioProtocol = MutableStateFlow(PrinterProtocol.CPCL)
    val activeStudioProtocol: StateFlow<PrinterProtocol> = _activeStudioProtocol.asStateFlow()

    private val _protocolAsciiPreview = MutableStateFlow("")
    val protocolAsciiPreview: StateFlow<String> = _protocolAsciiPreview.asStateFlow()

    private val _protocolHexPreview = MutableStateFlow("")
    val protocolHexPreview: StateFlow<String> = _protocolHexPreview.asStateFlow()

    private val _protocolByteCount = MutableStateFlow(0)
    val protocolByteCount: StateFlow<Int> = _protocolByteCount.asStateFlow()

    private val _protocolPreviewResult = MutableStateFlow(PreviewResult.EMPTY)
    val protocolPreviewResult: StateFlow<PreviewResult> = _protocolPreviewResult.asStateFlow()

    private val _catalogProtocolFilter = MutableStateFlow<PrinterProtocol?>(null)
    val catalogProtocolFilter: StateFlow<PrinterProtocol?> = _catalogProtocolFilter.asStateFlow()

    private val _catalogBrandFilter = MutableStateFlow<String?>(null)
    val catalogBrandFilter: StateFlow<String?> = _catalogBrandFilter.asStateFlow()

    private val _catalogQuery = MutableStateFlow("")
    val catalogQuery: StateFlow<String> = _catalogQuery.asStateFlow()

    private val _selectedCatalogSpec = MutableStateFlow<SupportedPrinterSpec?>(null)
    val selectedCatalogSpec: StateFlow<SupportedPrinterSpec?> = _selectedCatalogSpec.asStateFlow()

    val catalogProtocolCounts: Map<PrinterProtocol, Int> = mapOf(
        PrinterProtocol.ESC_POS to EscPosSupportedPrinters.supportedPrinters.size,
        PrinterProtocol.TSPL to TsplSupportedPrinters.supportedPrinters.size,
        PrinterProtocol.CPCL to CpclSupportedPrinters.supportedPrinters.size,
        PrinterProtocol.STAR_PRNT to StarPrntSupportedPrinters.supportedPrinters.size
    )

    val filteredCatalogPrinters: StateFlow<List<SupportedPrinterSpec>> = combine(
        _catalogProtocolFilter,
        _catalogBrandFilter,
        _catalogQuery
    ) { protocolFilter, brandFilter, query ->
        val pool = when (protocolFilter) {
            null -> KmpPrinterCatalog.allSupportedPrinters
            PrinterProtocol.ESC_POS -> EscPosSupportedPrinters.supportedPrinters
            PrinterProtocol.TSPL -> TsplSupportedPrinters.supportedPrinters
            PrinterProtocol.CPCL -> CpclSupportedPrinters.supportedPrinters
            PrinterProtocol.STAR_PRNT -> StarPrntSupportedPrinters.supportedPrinters
        }
        val trimmed = query.trim()
        pool.filter { spec ->
            (brandFilter == null || spec.brand.equals(brandFilter, ignoreCase = true)) &&
                (trimmed.isEmpty() ||
                    spec.brand.contains(trimmed, ignoreCase = true) ||
                    spec.model.contains(trimmed, ignoreCase = true) ||
                    spec.notes.contains(trimmed, ignoreCase = true))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, KmpPrinterCatalog.allSupportedPrinters)

    val availableCatalogBrands: StateFlow<List<String>> = _catalogProtocolFilter
        .map { protocol ->
            when (protocol) {
                null -> KmpPrinterCatalog.brands()
                PrinterProtocol.ESC_POS -> EscPosSupportedPrinters.brands()
                PrinterProtocol.TSPL -> TsplSupportedPrinters.brands()
                PrinterProtocol.CPCL -> CpclSupportedPrinters.brands()
                PrinterProtocol.STAR_PRNT -> StarPrntSupportedPrinters.brands()
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, KmpPrinterCatalog.brands())

    // --- Enterprise Imaging State ---
    private val _imagingDithering = MutableStateFlow("THRESHOLD")
    val imagingDithering: StateFlow<String> = _imagingDithering.asStateFlow()
    
    private val _imagingContrast = MutableStateFlow(0)
    val imagingContrast: StateFlow<Int> = _imagingContrast.asStateFlow()
    
    private val _imagingBrightness = MutableStateFlow(0)
    val imagingBrightness: StateFlow<Int> = _imagingBrightness.asStateFlow()

    fun setLogo(image: Any, preview: ImageBitmap) {
        _originalLogoSource.value = image
        _logoPreview.value = preview
        reprocessLogo()
    }

    fun updateImaging(dithering: String? = null, contrast: Int? = null, brightness: Int? = null) {
        dithering?.let { _imagingDithering.value = it }
        contrast?.let { _imagingContrast.value = it }
        brightness?.let { _imagingBrightness.value = it }
        reprocessLogo()
    }

    private fun reprocessLogo() {
        val source = _originalLogoSource.value ?: return
        viewModelScope.launch {
            try {
                val maxWidth = _config.value.paperWidthDots.let { if (it > 0) it else 384 }
                // Use standard raster for now, dithering is showcased in printExpertReceipt if using grayscale
                val (bytes, w, h) = ESCPosImageHelper.processToRaster(source, maxWidth)
                
                _selectedLogoBytes.value = bytes
                _logoWidth.value = w
                _logoHeight.value = h
                
                updatePreview(_config.value)
            } catch (e: Exception) {
                _discoveryLog.value = "Error processing: ${e.message}"
            }
        }
    }

    fun runStressTest() {
        viewModelScope.launch {
            _printStatus.value = PrintStatus.Processing
            _discoveryLog.value = "Starting Stress Test (Mutex Demonstration)..."
            
            // Launch 10 concurrent print jobs
            (1..10).forEach { i ->
                launch {
                    val buildConfig = _config.value
                    val data = printer.newCommandBuilder(buildConfig)
                        .initialize()
                        .line("STRESS TEST TICKET #$i")
                        .line("Mutex protection check...")
                        .feed(2)
                        .cut()
                        .build()
                    
                    printer.printRaw(buildConfig, data).collect { status ->
                        if (status is PrintStatus.Success) {
                            _discoveryLog.value = "Ticket #$i printed successfully"
                        }
                    }
                }
            }
        }
    }

    fun clearLogo() {
        _selectedLogoBytes.value = null
        _logoPreview.value = null
        _config.value = _config.value.copy()
        updatePreview(_config.value)
    }

    fun resetPrintStatus() {
        _printStatus.value = PrintStatus.Idle
    }

    init {
        _config.onEach { updatePreview(it) }.launchIn(viewModelScope)
        _showVirtual.onEach { virtual ->
            val base = listOf("BLUETOOTH", "USB", "NETWORK", "SERIAL")
            _availableModes.value = if (virtual) base + "VIRTUAL" else base
        }.launchIn(viewModelScope)
        previewCpclWaybill()
    }

    fun cancelDiscovery() {
        _discoveryJob?.cancel()
        _discoveryJob = null
        _isScanning.value = false
    }

    fun disconnect() {
        viewModelScope.launch {
            stopMonitoring()
            printer.disconnect()
            _discoveryLog.value = "Disconnected."
            _printerHealth.value = null
        }
    }

    fun stopMonitoring() {
        _monitorJob?.cancel()
        _monitorJob = null
    }

    fun startMonitoring() {
        stopMonitoring()
        val cfg = _config.value
        _monitorJob = viewModelScope.launch {
            printer.monitorStatus(cfg, 2000, cfg.protocol).collect { status ->
                _printerHealth.value = status
            }
        }
    }

    fun queryPrinterStatus() {
        viewModelScope.launch {
            val status = printer.queryStatus(_config.value.protocol)
            _printerHealth.value = status
            _discoveryLog.value = status.message.ifBlank {
                if (status.isOnline) "Printer online" else "Printer offline"
            }
        }
    }

    fun setConnectionType(type: String) {
        cancelDiscovery()
        _discoveryMode.value = type
        _config.value = _config.value.copy(connectionType = type)
        _discoveredPrinters.value = emptyList()
        _discoveryLog.value = "Connection: $type"
    }

    fun toggleVirtual(enabled: Boolean) {
        _showVirtual.value = enabled
    }

    fun startDiscovery() {
        cancelDiscovery()
        val mode = _discoveryMode.value
        val showVirtual = _showVirtual.value
        _discoveryJob = viewModelScope.launch {
            _isScanning.value = true
            _discoveredPrinters.value = emptyList()
            _discoveryLog.value = "Scanning $mode..."
            printer.checkAndRequestPermissions(mode) { granted ->
                if (granted) {
                    viewModelScope.launch {
                        doDiscovery(mode, showVirtual)
                    }
                } else {
                    _discoveryLog.value = "Permission denied. Please enable in settings."
                    _isScanning.value = false
                }
            }
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            _discoveryLog.value = "Testing connection..."
            val status = printer.testConnection(_config.value)
            _discoveryLog.value = when (status) {
                PrintStatus.Success -> "Connection test success."
                is PrintStatus.Error -> "Connection test failed: ${status.message}"
                else -> "Connection test: $status"
            }
            _printStatus.value = status
        }
    }

    fun runDiagnostics() {
        val cfg = _config.value
        val report = printer.platformReport()
        val diag = when (cfg.connectionType) {
            PrinterConnectionType.USB -> {
                val usb = printer.diagnoseUsb(cfg)
                buildString {
                    append("USB: ${usb.failureReason}. ${usb.message}")
                    if (usb.suggestedFix.isNotBlank()) append(" Fix: ${usb.suggestedFix}")
                    if (usb.udevRule != null) append(" Udev: ${usb.udevRule}")
                }
            }
            PrinterConnectionType.BLUETOOTH_LE -> {
                val ble = printer.diagnoseBle(cfg)
                "BLE: ${ble.failureReason}. ${ble.message} Fix: ${ble.suggestedFix}"
            }
            PrinterConnectionType.BLUETOOTH,
            PrinterConnectionType.SERIAL -> {
                val serial = printer.diagnoseSerial(cfg)
                buildString {
                    append("${cfg.connectionType}: ${serial.failureReason}. ${serial.message}")
                    if (serial.suggestedFix.isNotBlank()) append(" Fix: ${serial.suggestedFix}")
                    if (serial.ports.isNotEmpty()) {
                        append(" Ports: ")
                        append(serial.ports.joinToString { "${it.address}(${it.confidence}%)" })
                    }
                }
            }
            else -> {
                val capability = report.capabilityFor(cfg.connectionType)
                "Platform ${report.platformName}/${report.osName}. ${cfg.connectionType}: supported=${capability?.isSupported}, native=${capability?.isNative}."
            }
        }
        _discoveryLog.value = diag
    }

    // --- Individual field updaters (to avoid Map.copy() ambiguity) ---
    fun updateName(value: String) { _config.update { it.copy(name = value) } }
    fun updateAddress(value: String) { _config.update { it.copy(address = value.ifBlank { null }) } }
    fun updatePort(value: Int) { _config.update { it.copy(port = value) } }
    fun updateBaudRate(value: Int) { _config.update { it.copy(baudRate = value) } }
    fun updateCharsPerLine(value: Int) { _config.update { it.copy(characterPerLine = value) } }
    fun updatePaperDots(value: Int) { _config.update { it.copy(paperWidthDots = value) } }
    fun updateLeftMargin(value: Int) { _config.update { it.copy(leftMargin = value) } }
    fun updateRightMargin(value: Int) { _config.update { it.copy(rightMargin = value) } }
    fun updateLineSpacing(value: Int) { _config.update { it.copy(lineSpacing = value) } }
    fun updateAutoCenter(value: Boolean) { _config.update { it.copy(autoCenter = value) } }
    fun updateBleServiceUuid(value: String) { _config.update { it.copy(bleServiceUuid = value) } }
    fun updateBleCharacteristicUuid(value: String) { _config.update { it.copy(bleWriteCharacteristicUuid = value) } }
    fun updateBleAutoDiscover(value: Boolean) { _config.update { it.copy(bleAutoDiscover = value) } }
    fun updateBleHandshake(value: Boolean) { _config.update { it.copy(bleHandshakeEnabled = value) } }
    fun updateBluetoothAutoBind(value: Boolean) { _config.update { it.copy(bluetoothClassicAutoBind = value) } }
    fun updateBluetoothRfcomm(value: String) { _config.update { it.copy(bluetoothClassicRfcommDevice = value) } }

    fun applyProfile(profile: PrinterProfile) {
        _config.update {
            it.copy(
                paperWidthDots = profile.paperWidthDots,
                characterPerLine = profile.characterPerLine,
                leftMargin = profile.leftMargin,
                autoCenter = profile.autoCenter,
                rightMargin = profile.rightMargin,
                lineSpacing = profile.lineSpacing
            )
        }
    }

    fun setBarcodeType(type: BarcodeType) { _barcodeType.value = type }
    fun setQrLevel(level: QRCodeLevel) { _qrLevel.value = level }
    fun setCharset(charset: PrinterCharset) { _charset.value = charset }
    fun setPrintQuality(quality: PrintQuality) { _printQuality.value = quality }

    fun buildRawHex() {
        viewModelScope.launch {
            try {
                val cfg = _config.value
                val data = printer.newCommandBuilder(cfg)
                    .initialize()
                    .alignCenter()
                    .bold(true)
                    .line("KMP PRINTER")
                    .bold(false)
                    .line("Test Receipt")
                    .divider()
                    .alignLeft()
                    .line("Type: ${cfg.connectionType}")
                    .line("Name: ${cfg.name}")
                    .line("Address: ${cfg.address ?: "-"}")
                    .feed(3)
                    .cut()
                    .build()

                val hexLines = data.toHexDump()
                _rawCommandHex.value = hexLines
                _rawCommandBytes.value = data.size
            } catch (e: Exception) {
                _rawCommandHex.value = "Error: ${e.message}"
                _rawCommandBytes.value = 0
            }
        }
    }

    private fun ByteArray.toHexDump(): String {
        val sb = StringBuilder()
        var offset = 0
        while (offset < size) {
            val lineEnd = minOf(offset + 16, size)
            val hexPart = (offset until lineEnd).joinToString(" ") { this[it].toUByte().toString(16).padStart(2, '0') }
            val asciiPart = (offset until lineEnd).joinToString("") {
                val c = this[it].toInt().toChar()
                if (c in ' '..'~') c.toString() else "."
            }
            val addrHex = offset.toString(16).padStart(8, '0')
            sb.appendLine("$addrHex  $hexPart  |$asciiPart|")
            offset = lineEnd
        }
        return sb.toString().trimEnd()
    }

    private suspend fun doDiscovery(mode: String, showVirtual: Boolean) {
        val discoveryConfig = DiscoveryConfig(showVirtualDevices = showVirtual)
        printer.discovery(mode, discoveryConfig) { log ->
            _discoveryLog.value = log
        }.collectLatest { devices ->
            _discoveredPrinters.value = devices
            _isScanning.value = false
            _discoveryLog.value = if (devices.isEmpty()) "No devices found."
            else "Found ${devices.size} device(s)."
        }
    }

    fun selectPrinter(discovered: DiscoveredPrinter) {
        _config.value = _config.value.copy(
            name = discovered.name,
            connectionType = discovered.connectionType,
            address = discovered.address,
            port = discovered.port
        )
    }

    fun updateConfig(newConfig: PrinterConfig) {
        _config.value = newConfig
    }

    fun beep() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        viewModelScope.launch {
            try {
                val data = printer.newCommandBuilder(_config.value)
                    .beep()
                    .build()
                printer.printRaw(_config.value, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun openCashDrawer() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        viewModelScope.launch {
            try {
                val data = printer.newCommandBuilder(_config.value)
                    .openCashDrawer()
                    .build()
                printer.printRaw(_config.value, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun defineNVBitImage() {
        val logoBytes = _selectedLogoBytes.value ?: run {
            _discoveryLog.value = "No logo loaded to store."
            return
        }
        val pixels = IntArray(logoBytes.size) { logoBytes[it].toInt() and 0xFF }
        if (_isPrinting.value) return
        _isPrinting.value = true
        viewModelScope.launch {
            try {
                val data = printer.newCommandBuilder(_config.value)
                    .defineNVBitImage(pixels, _logoWidth.value, _logoHeight.value)
                    .build()
                printer.printRaw(_config.value, data).collect { status ->
                    _printStatus.value = status
                    if (status is PrintStatus.Success) {
                        _discoveryLog.value = "Logo stored to NV memory."
                    }
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun printNVImage() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        viewModelScope.launch {
            try {
                val data = printer.newCommandBuilder(_config.value)
                    .printNVImage(1)
                    .build()
                printer.printRaw(_config.value, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun deleteNVBitImages() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        viewModelScope.launch {
            try {
                val data = printer.newCommandBuilder(_config.value)
                    .deleteNVBitImages()
                    .build()
                printer.printRaw(_config.value, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun printTestPage() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                printer.printTestPage(_config.value).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun printCalibrationPage() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                val bytes = printer.receiptService.generateCalibrationReceipt(_config.value)
                printer.printRaw(_config.value, bytes).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun applyCalibration(leftMostDot: Int, rightMostDot: Int) {
        val current = _config.value
        // If paper starts at leftMostDot (e.g. 40) and ends at rightMostDot (e.g. 580)
        // Then printable width is 580 - 40 = 540 dots.
        // We set leftMargin to 40 so dot 0 in code starts at 40 on paper.
        val newWidth = (rightMostDot - leftMostDot).coerceAtLeast(384)
        
        // Suggest chars per line based on standard font (12 dots)
        val suggestedChars = (newWidth / 12).coerceAtMost(64)

        _config.value = current.copy(
            leftMargin = leftMostDot,
            paperWidthDots = newWidth,
            characterPerLine = suggestedChars,
            autoCenter = true // Enable by default for calibrated devices
        )
    }

    fun printExpertTest() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                val buildConfig = _config.value
                val data = printer.newCommandBuilder(buildConfig)
                    .initialize()
                    .selectCodePage(buildConfig.escPosCodePage)
                    .line("EXPERT NATIVE TEST")
                    .divider()
                    .line("Native Barcode (128):")
                    .barcode("KMP-PRINTER-V2")
                    .feed(1)
                    .line("Native QR Code:")
                    .qrCodeNative("https://github.com/ringga-dev", size = 8, center = true)
                    .feed(1)
                    .line("Charset: ${buildConfig.charsetName}")
                    .line("Special Char: " + if(buildConfig.charsetName == "UTF-8") "€ £ ¥ ©" else "Testing Charset")
                    .feed(3)
                    .cut()
                    .build()
                
                printer.printRaw(buildConfig, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun printPageModeDemo() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                val buildConfig = _config.value
                val data = printer.newCommandBuilder(buildConfig)
                    .initialize()
                    .line("--- PAGE MODE DEMO ---")
                    .enterPageMode()
                    .setPagePrintArea(0, 0, 384, 200)
                    .setHorizontalPosition(10)
                    .setPageVerticalPosition(10)
                    .text("X:10, Y:10")
                    .setHorizontalPosition(100)
                    .setPageVerticalPosition(50)
                    .text("X:100, Y:50")
                    .setHorizontalPosition(200)
                    .setPageVerticalPosition(90)
                    .text("X:200, Y:90")
                    .printPageAndReturn()
                    .feed(3)
                    .cut()
                    .build()
                
                printer.printRaw(buildConfig, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun printBarcodeSuite() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                val buildConfig = _config.value
                val data = printer.newCommandBuilder(buildConfig)
                    .initialize()
                    .alignCenter()
                    .line("--- BARCODE SUITE ---")
                    .feed(1)
                    .line("PDF417 (High Density)")
                    .pdf417("KMP-PRINTER-PDF417-TEST")
                    .feed(1)
                    .line("DataMatrix")
                    .dataMatrix("KMP-PRINTER-DATAMATRIX")
                    .feed(1)
                    .line("Native QR Code")
                    .qrCodeNative("https://github.com/ringga-dev", size = 10)
                    .feed(3)
                    .cut()
                    .build()
                
                printer.printRaw(buildConfig, data).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun printExpertReceipt() {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                val buildConfig = _config.value
                val logoBytes = _selectedLogoBytes.value
                val logoW = _logoWidth.value
                val logoH = _logoHeight.value

                val data = printer.newCommandBuilder(buildConfig)
                    .initialize()
                    .alignCenter()
                    
                if (logoBytes != null) {
                    data.image(logoBytes, logoW, logoH)
                    data.feed(1)
                }
                
                data.bold(true)
                    .line("ENTERPRISE STORE POS")
                    .bold(false)
                    .line("Sudirman St. 123, Jakarta")
                    .line("Tel: +62 21 555-0199")
                    .divider()
                    .alignLeft()
                    .tableRow(listOf("Cappuccino", "1x", "45.000"), listOf(2, 1, 1))
                    .tableRow(listOf("Croissant Cheese", "2x", "60.000"), listOf(2, 1, 1))
                    .tableRow(listOf("Iced Matcha", "1x", "38.000"), listOf(2, 1, 1))
                    .divider()
                    .alignRight()
                    .bold(true)
                    .line("TOTAL: 143.000")
                    .bold(false)
                    .divider()
                    .alignCenter()
                    .line("Order #88901 - 2024-10-21")
                    .feed(1)
                    .qrCodeNative("TRX-88901-VERIFIED", size = 6)
                    .feed(1)
                    .line("Thank you for your visit!")
                    .feed(4)
                    .cut()
                
                printer.printRaw(buildConfig, data.build()).collect { status ->
                    _printStatus.value = status
                }
            } finally {
                _isPrinting.value = false
            }
        }
    }


    private fun updatePreview(config: PrinterConfig) {
        try {
            val blocks = printer.receiptService.generateTestPreview(config).toMutableList()
            _logoPreview.value?.let { bitmap ->
                if (blocks.none { it is PreviewBlock.Image }) {
                    blocks.add(0, PreviewBlock.Image(
                        width = _logoWidth.value,
                        height = _logoHeight.value,
                        alignment = TextAlignment.CENTER,
                        previewData = bitmap
                    ))
                }
            }
            val escPosConfig = ESCPosConfig(
                charsPerLine = config.characterPerLine,
                paperWidthDots = config.paperWidthDots,
                leftMargin = config.leftMargin,
                charset = config.charsetName
            )
            _previewResult.value = PreviewResult.from(blocks, escPosConfig)
        } catch (e: Exception) {
            _discoveryLog.value = "Preview error: ${e.message}"
            _previewResult.value = PreviewResult.EMPTY
        }
    }

    // ── Multi-Protocol Studio (CPCL, StarPRNT, TSPL) & Catalog ──────────────────

    fun setStudioProtocol(protocol: PrinterProtocol) {
        _activeStudioProtocol.value = protocol
        when (protocol) {
            PrinterProtocol.CPCL -> previewCpclWaybill()
            PrinterProtocol.STAR_PRNT -> previewStarPrntReceipt()
            PrinterProtocol.TSPL -> previewTsplLabel()
            PrinterProtocol.ESC_POS -> buildRawHex()
        }
    }

    fun setCatalogProtocolFilter(protocol: PrinterProtocol?) {
        _catalogProtocolFilter.value = protocol
        if (_catalogBrandFilter.value != null && protocol != null) {
            val brandsForProtocol = when (protocol) {
                PrinterProtocol.ESC_POS -> EscPosSupportedPrinters.brands()
                PrinterProtocol.TSPL -> TsplSupportedPrinters.brands()
                PrinterProtocol.CPCL -> CpclSupportedPrinters.brands()
                PrinterProtocol.STAR_PRNT -> StarPrntSupportedPrinters.brands()
            }
            if (!brandsForProtocol.contains(_catalogBrandFilter.value)) {
                _catalogBrandFilter.value = null
            }
        }
    }

    fun setCatalogBrandFilter(brand: String?) {
        _catalogBrandFilter.value = if (_catalogBrandFilter.value == brand) null else brand
    }

    fun setCatalogQuery(query: String) {
        _catalogQuery.value = query
    }

    fun useVirtualDemoPrinter(name: String = "Virtual Demo Printer") {
        _config.update {
            it.copy(
                name = name,
                connectionType = PrinterConnection.VIRTUAL.value,
                address = ""
            )
        }
        _discoveryLog.value = "Switched to $name (zero-hardware simulation)."
    }

    fun applyCatalogPrinterSpec(
        spec: SupportedPrinterSpec,
        connection: PrinterConnection? = null
    ) {
        val current = _config.value
        val resolvedConnection = connection
            ?: spec.supportedConnections.firstOrNull { it.value == current.connectionType }
            ?: spec.supportedConnections.firstOrNull()
            ?: PrinterConnection.BLUETOOTH
        val resolvedConfig = spec.toPrinterConfig(
            address = current.address,
            connection = resolvedConnection
        )
        _selectedCatalogSpec.value = spec
        _config.value = resolvedConfig
        _discoveryLog.value = "Loaded ${spec.brand} ${spec.model} (${spec.protocol.name}, ${spec.paperWidthMm}mm, ${resolvedConnection.value})."
        setStudioProtocol(spec.protocol)
    }

    fun previewCpclWaybill(
        trackingCode: String = "KMP-EXP-99210",
        recipient: String = "Budi Santoso",
        destination: String = "Jakarta Selatan 12190",
        copies: Int = 1
    ) {
        val bytes = buildCpclWaybillPayload(trackingCode, recipient, destination, copies)
        updateProtocolPreview(PrinterProtocol.CPCL, bytes, isTextProtocol = true)
    }

    fun printCpclWaybill(
        trackingCode: String = "KMP-EXP-99210",
        recipient: String = "Budi Santoso",
        destination: String = "Jakarta Selatan 12190",
        copies: Int = 1
    ) {
        val cfg = _config.value
        val previewBytes = buildCpclWaybillPayload(trackingCode, recipient, destination, copies)
        updateProtocolPreview(PrinterProtocol.CPCL, previewBytes, isTextProtocol = true)
        launchProtocolPrint {
            printer.printCpcl(cfg, heightDots = 620, copies = copies.coerceIn(1, 10)) {
                configureCpclWaybill(trackingCode, recipient, destination)
            }
        }
    }

    fun previewStarPrntReceipt(
        storeName: String = "STAR CAFE & POS",
        orderNumber: String = "ORD-2026-042",
        openCashDrawer: Boolean = true
    ) {
        val bytes = buildStarPrntPayload(storeName, orderNumber, openCashDrawer)
        updateProtocolPreview(PrinterProtocol.STAR_PRNT, bytes, isTextProtocol = false)
    }

    fun printStarPrntReceipt(
        storeName: String = "STAR CAFE & POS",
        orderNumber: String = "ORD-2026-042",
        openCashDrawer: Boolean = true
    ) {
        val cfg = _config.value
        val previewBytes = buildStarPrntPayload(storeName, orderNumber, openCashDrawer)
        updateProtocolPreview(PrinterProtocol.STAR_PRNT, previewBytes, isTextProtocol = false)
        launchProtocolPrint {
            printer.printStarPrnt(cfg) {
                configureStarPrntReceipt(storeName, orderNumber, openCashDrawer)
            }
        }
    }

    fun previewTsplLabel(
        productName: String = "COLD BREW 250ML",
        sku: String = "SKU-884210",
        priceText: String = "Rp 28.000",
        widthMm: Double = 40.0,
        heightMm: Double = 30.0
    ) {
        val bytes = buildTsplLabelPayload(productName, sku, priceText, widthMm, heightMm)
        updateProtocolPreview(PrinterProtocol.TSPL, bytes, isTextProtocol = true)
    }

    fun printTsplLabel(
        productName: String = "COLD BREW 250ML",
        sku: String = "SKU-884210",
        priceText: String = "Rp 28.000",
        widthMm: Double = 40.0,
        heightMm: Double = 30.0
    ) {
        val cfg = _config.value
        val previewBytes = buildTsplLabelPayload(productName, sku, priceText, widthMm, heightMm)
        updateProtocolPreview(PrinterProtocol.TSPL, previewBytes, isTextProtocol = true)
        launchProtocolPrint {
            printer.printLabel(cfg, widthMm = widthMm, heightMm = heightMm) {
                configureTsplLabel(productName, sku, priceText)
            }
        }
    }

    private fun launchProtocolPrint(block: suspend () -> Flow<PrintStatus>) {
        if (_isPrinting.value) return
        _isPrinting.value = true
        _printStatus.value = PrintStatus.Idle
        viewModelScope.launch {
            try {
                block().collect { status ->
                    _printStatus.value = status
                }
            } catch (e: Exception) {
                _printStatus.value = PrintStatus.Error(
                    e.message ?: "Protocol print failed",
                    PrinterErrorCode.UNKNOWN
                )
            } finally {
                _isPrinting.value = false
            }
        }
    }

    fun previewMarkdownDemoReceipt() {
        val builder = printer.newCommandBuilder(_config.value)
            .initialize()
            .markdown(
                """
                # KMP COFFEE SHOP
                Jl. Sudirman No. 45, Jakarta
                ---
                **Kasir:** Andi | **Meja:** 04
                | Menu | Qty | Total |
                | --- | :-: | ---: |
                | Espresso | 2 | 44.000 |
                | Croissant | 1 | 21.000 |
                ---
                **TOTAL:** Rp 65.000
                [x] Lunas via QRIS
                """.trimIndent()
            )
            .html("<center><p>Wi-Fi: <b>KmpGuest2026</b></p></center>")
            .feed(2)
            .cut()
        val preview = builder.preview()
        val bytes = builder.build()
        _previewResult.value = preview
        _rawCommandHex.value = bytes.toHexDump()
        _rawCommandBytes.value = bytes.size
    }

    private fun updateProtocolPreview(protocol: PrinterProtocol, bytes: ByteArray, isTextProtocol: Boolean) {
        _activeStudioProtocol.value = protocol
        _protocolByteCount.value = bytes.size
        _protocolHexPreview.value = bytes.toHexDump()
        _protocolPreviewResult.value = when (protocol) {
            PrinterProtocol.CPCL -> CpclVirtualRenderer.preview(bytes)
            PrinterProtocol.STAR_PRNT -> StarPrntVirtualRenderer.preview(
                bytes,
                ESCPosConfig(
                    charsPerLine = _config.value.characterPerLine.coerceAtLeast(1),
                    paperWidthDots = _config.value.paperWidthDots,
                    charset = _config.value.charsetName
                )
            )
            PrinterProtocol.TSPL -> TsplVirtualRenderer.preview(bytes)
            PrinterProtocol.ESC_POS -> PreviewResult.EMPTY
        }
        _protocolAsciiPreview.value = if (isTextProtocol) {
            bytes.decodeToString().trimEnd()
        } else {
            buildStarReadableSummary(bytes)
        }
    }

    private fun buildCpclWaybillPayload(
        trackingCode: String,
        recipient: String,
        destination: String,
        copies: Int
    ): ByteArray = CpclCommandBuilder(
        heightDots = 620,
        copies = copies.coerceIn(1, 10),
        charset = _config.value.charsetName
    ).apply {
        configureCpclWaybill(trackingCode, recipient, destination)
    }.build()

    private fun CpclCommandBuilder.configureCpclWaybill(
        trackingCode: String,
        recipient: String,
        destination: String
    ) {
        pageWidth(576)
        setBold(1)
        text(x = 24, y = 24, font = 7, size = 1, data = "KMP EXPRESS - WAYBILL")
        setBold(0)
        line(x0 = 24, y0 = 64, x1 = 552, y1 = 64, width = 3)
        barcode(x = 24, y = 84, type = CpclBarcode.CODE128, data = trackingCode, height = 84)
        text(x = 24, y = 184, font = 7, size = 0, data = "RESI: $trackingCode")
        box(x0 = 24, y0 = 220, x1 = 552, y1 = 470, width = 2)
        text(x = 40, y = 244, font = 7, size = 0, data = "TO: $recipient")
        text(x = 40, y = 282, font = 7, size = 0, data = destination)
        qrCode(x = 390, y = 290, data = "https://track.kmp-printer.dev/$trackingCode", size = 5)
    }

    private fun buildStarPrntPayload(
        storeName: String,
        orderNumber: String,
        openCashDrawer: Boolean
    ): ByteArray = StarPrntCommandBuilder(
        ESCPosConfig(
            charsPerLine = _config.value.characterPerLine.coerceAtLeast(1),
            paperWidthDots = _config.value.paperWidthDots,
            charset = _config.value.charsetName
        )
    ).initialize().apply {
        configureStarPrntReceipt(storeName, orderNumber, openCashDrawer)
    }.build()

    private fun StarPrntCommandBuilder.configureStarPrntReceipt(
        storeName: String,
        orderNumber: String,
        openCashDrawer: Boolean
    ) {
        alignCenter()
        bold(true)
        textSize(width = 2, height = 2)
        line(storeName)
        textSize(1, 1)
        bold(false)
        line("Order #$orderNumber")
        divider('=')
        alignLeft()
        segmentedLine("1x Espresso", "Rp 25.000")
        segmentedLine("2x Butter Croissant", "Rp 56.000")
        divider('-')
        bold(true)
        segmentedLine("TOTAL", "Rp 81.000")
        bold(false)
        feed(1)
        barcode(orderNumber, type = StarPrntBarcode.CODE128, heightDots = 64)
        qrCode("https://pos.example/$orderNumber", cellSize = 4)
        feed(2)
        cut(full = true)
        if (openCashDrawer) {
            openCashDrawer(pin = 0)
        }
    }

    private fun buildTsplLabelPayload(
        productName: String,
        sku: String,
        priceText: String,
        widthMm: Double,
        heightMm: Double
    ): ByteArray = TsplCommandBuilder(widthMm = widthMm, heightMm = heightMm).apply {
        configureTsplLabel(productName, sku, priceText)
    }.build()

    private fun TsplCommandBuilder.configureTsplLabel(
        productName: String,
        sku: String,
        priceText: String
    ) {
        direction(0)
        text(x = 16, y = 16, content = productName, font = "3")
        text(x = 16, y = 48, content = priceText, font = "2", xMultiplication = 1, yMultiplication = 1)
        barcode(x = 16, y = 88, data = sku, type = "128", height = 56)
        qrcode(x = 220, y = 84, data = "https://catalog.example/$sku", cellWidth = 4)
        print(1, 1)
    }

    private fun buildStarReadableSummary(bytes: ByteArray): String = buildString {
        appendLine("StarPRNT / Star Line Mode Stream (${bytes.size} bytes)")
        appendLine("- Init: ESC @ (1B 40)")
        appendLine("- Align / Emphasis: ESC GS a / ESC E / ESC i")
        appendLine("- Barcode 1D: ESC b ... RS")
        appendLine("- QR Code: ESC GS y ...")
        appendLine("- Cut: ESC d 02")
        val ascii = bytes.map { b ->
            val c = b.toInt() and 0xFF
            if (c in 32..126) c.toChar() else '.'
        }.joinToString("")
        appendLine()
        appendLine("Printable text tokens:")
        append(ascii.replace(Regex("\\.{2,}"), " · "))
    }

}
