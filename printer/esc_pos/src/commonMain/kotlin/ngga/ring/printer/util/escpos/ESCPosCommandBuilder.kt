package ngga.ring.printer.util.escpos

import ngga.ring.printer.util.platform.encodeString
import ngga.ring.printer.util.platform.ESCPosImageHelper as PlatformImageHelper
import ngga.ring.printer.util.preview.PreviewBlock
import ngga.ring.printer.util.preview.PreviewRaster
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer.util.preview.from
import ngga.ring.printer.model.PrintFileType
import ngga.ring.printer.model.QRCodeLevel
import ngga.ring.printer.model.BarcodeType
import ngga.ring.printer.model.HeatConfig
import ngga.ring.printer.model.NvCachedLogo
import ngga.ring.printer.model.NvImageMode
import ngga.ring.printer.model.NvStorageMode
import ngga.ring.printer.model.PrintQuality
import ngga.ring.printer.model.nvKeyCodes
import ngga.ring.printer.util.template.ReceiptTemplate
import kotlin.math.roundToInt

/**
 * A pure Kotlin, KMP-friendly ESC/POS command builder.
 *
 * - Works in commonMain (Kotlin Multiplatform)
 * - Avoids all java.* dependencies
 * - Produces ESC/POS raw byte commands for any thermal receipt printer
 * - API is intentionally similar to modern printer builders for easier migration
 */
class ESCPosCommandBuilder(
    val config: ESCPosConfig = ESCPosConfig()
) {
    companion object {
        fun fromPrinterConfig(config: ngga.ring.printer.model.PrinterConfig): ESCPosCommandBuilder {
            val dots = if (config.paperWidthDots > 0) {
                config.paperWidthDots
            } else {
                // Heuristic: (PaperWidth - 10mm margin) * 8 dots/mm
                ((config.paperWidth - 10) * 8).coerceAtLeast(384)
            }
            val dotsPerChar = dots.toDouble() / config.characterPerLine
            // FIX (#1): left/right margins must shrink the printable area so the
            // total (leftMargin + text + rightMargin) never exceeds the paper dots.
            val printWidth = if (config.autoCenter) {
                (dots - (2 * config.leftMargin) - config.rightMargin).coerceAtLeast(1)
            } else {
                (dots - config.leftMargin - config.rightMargin).coerceAtLeast(1)
            }

            // Adjust characters per line so text always fits the printable area
            val effectiveChars = (printWidth / dotsPerChar).toInt().coerceAtLeast(1)

            // SMART CALIBRATION: Calculate the gap between printable dots and actual text dots
            // This ensures characters are centered even if charsPerLine < max possible
            val actualTextWidth = effectiveChars * dotsPerChar
            val centeringPadding = if (config.autoCenter) {
                ((printWidth - actualTextWidth) / 2).roundToInt().coerceAtLeast(0)
            } else {
                0
            }

            return ESCPosCommandBuilder(
                ESCPosConfig(
                    charsPerLine = effectiveChars,
                    paperWidthDots = (actualTextWidth.toInt()),
                    leftMargin = config.leftMargin + centeringPadding,
                    lineSpacing = config.lineSpacing,
                    charset = config.charsetName
                )
            ).apply {
                this.hardwareTotalDots = dots
                this.codePage = config.escPosCodePage
            }
        }
    }

    private val buffer = mutableListOf<Byte>()
    private val previewBlocks = mutableListOf<PreviewBlock>()
    private val nvLogoCache = mutableMapOf<Int, NvCachedLogo>()
    private var hardwareTotalDots = 0
    private var codePage: Byte = 0x00
    private var currentWidthMultiplier = 1
    private var currentHeightMultiplier = 1
    private var isBold = false
    private var isUnderline = false
    private var isInverted = false
    private var currentAlignment = TextAlignment.LEFT

    /**
     * Applies a [ReceiptTemplate] into this ESC/POS command builder synchronously.
     */
    fun applyTemplate(
        template: ReceiptTemplate,
        variables: Map<String, String> = emptyMap()
    ): ESCPosCommandBuilder {
        template.render(this, variables)
        return this
    }

    /**
     * Applies a [ReceiptTemplate] into this ESC/POS command builder, including
     * Base64-encoded image files decoded asynchronously.
     */
    suspend fun applyTemplateAsync(
        template: ReceiptTemplate,
        variables: Map<String, String> = emptyMap()
    ): ESCPosCommandBuilder {
        template.renderAsync(this, variables)
        return this
    }

    /**
     * Returns all collected ESC/POS bytes as a ByteArray.
     * Typically this is sent to USB/Bluetooth/TCP printers.
     */
    fun build(): ByteArray = buffer.toByteArray()

    /**
     * Returns a logical list of blocks representing the receipt for UI preview.
     */
    fun buildPreview(): List<PreviewBlock> = previewBlocks.toList()

    /**
     * Professional preview result with blocks, virtual lines, ASCII art,
     * paper dimensions, style analysis, and byte count.
     * Use this for UI rendering instead of raw bytes.
     */
    fun preview(): PreviewResult {
        val bytes = build()
        return PreviewResult.from(previewBlocks.toList(), config, bytes)
    }

    /* ------------------------------------------------------------
     * High-level text helpers
     * ------------------------------------------------------------ */

    /** Writes a text line followed by a line feed (LF). Applies safety margin to prevent hardware wrapping. */
    fun line(text: String = ""): ESCPosCommandBuilder {
        if (text.isEmpty()) {
            previewBlocks.add(PreviewBlock.Space)
        } else {
            previewBlocks.add(PreviewBlock.Text(
                text = text,
                alignment = currentAlignment,
                isBold = isBold,
                isUnderline = isUnderline,
                isInverted = isInverted,
                widthMultiplier = currentWidthMultiplier,
                heightMultiplier = currentHeightMultiplier
            ))
        }
        val safeMax = (config.charsPerLine / currentWidthMultiplier - 1).coerceAtLeast(1)
        val safeText = if (text.length > safeMax) text.take(safeMax) else text
        writeText(safeText)
        writeLF()
        return this
    }

    /**
     * Prints a row of a table with relative weights and optional per-column alignment.
     * When [autoWrap] is true, overflowing text is word-wrapped across multiple lines.
     */
    fun tableRow(
        columns: List<String>,
        weights: List<Int>,
        alignments: List<TextAlignment> = emptyList(),
        autoWrap: Boolean = false
    ): ESCPosCommandBuilder {
        val maxChars = config.charsPerLine / currentWidthMultiplier
        if (autoWrap) {
            val lines = ESCPosTextLayout.tableRowWrapped(columns, weights, maxChars, alignments)
            lines.forEach { line(it) }
        } else {
            line(ESCPosTextLayout.tableRow(columns, weights, maxChars, alignments))
        }
        return this
    }

    /**
     * Prints a multi-line wrapped table row with relative weights and optional per-column alignment.
     */
    fun tableRowWrapped(
        columns: List<String>,
        weights: List<Int>,
        alignments: List<TextAlignment> = emptyList()
    ): ESCPosCommandBuilder {
        return tableRow(columns, weights, alignments, autoWrap = true)
    }

    /**
     * Writes long text wrapped across multiple lines using [ESCPosTextLayout.wrapText],
     * preventing silent text truncation.
     */
    fun lineWrapped(text: String): ESCPosCommandBuilder {
        val safeMax = (config.charsPerLine / currentWidthMultiplier - 1).coerceAtLeast(1)
        val lines = ESCPosTextLayout.wrapText(text, safeMax)
        lines.forEach { line(it) }
        return this
    }

    /** Writes plain text (no LF). */
    /**
     * Automatically selects and applies the best code page for the given text.
     */
    fun selectAutoCodePage(text: String): ESCPosCommandBuilder {
        val codePage = ESCPosCharsetMapper.getBestCodePage(text)
        setPrintCodePage(codePage)
        return this
    }

    /**
     * Manually sets the print code page (ESC t n).
     */
    fun setPrintCodePage(codePage: Byte): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("CODE PAGE", "0x${codePage.toUByte().toString(16).padStart(2, '0')}"))
        writeRaw(0x1B, 0x74, codePage.toInt())
        this.codePage = codePage
        return this
    }

    /**
     * Writes text with automatic code page selection.
     */
    fun lineAuto(text: String): ESCPosCommandBuilder {
        selectAutoCodePage(text)
        line(text)
        return this
    }

    /**
     * Prints text with Arabic letter shaping and right-to-left (RTL) reordering.
     */
    fun lineArabic(text: String): ESCPosCommandBuilder {
        val processed = ngga.ring.printer.util.bidi.ArabicShaper.processForThermalPrinter(text)
        lineAuto(processed)
        return this
    }

    fun textArabic(text: String): ESCPosCommandBuilder {
        val processed = ngga.ring.printer.util.bidi.ArabicShaper.processForThermalPrinter(text)
        text(processed)
        return this
    }

    fun text(text: String): ESCPosCommandBuilder {
        writeText(text)
        return this
    }

    /** Writes an empty line separator. */
    fun breakLine(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.Space)
        writeLF()
        return this
    }

    fun segmentedLine(
        left: String,
        right: String,
        maxCharsPerLine: Int = config.charsPerLine / currentWidthMultiplier
    ): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.KeyValue(left, right, isBold, isInverted))
        writeText(ESCPosTextLayout.segmentedText(left, right, maxCharsPerLine))
        writeLF()
        return this
    }

    /** Centers the given text using the printer's HARDWARE alignment (ESC a 1).
     *  Text is word-wrapped to fit the effective width so nothing is truncated. */
    fun centerText(text: String): ESCPosCommandBuilder {
        val prevAlign = currentAlignment
        setAlignment(TextAlignment.CENTER)
        val effectiveWidth = (config.charsPerLine / currentWidthMultiplier - 1).coerceAtLeast(1)
        ESCPosTextLayout.wrapText(text, effectiveWidth).forEach { lineText ->
            line(lineText)
        }
        setAlignment(prevAlign)
        return this
    }

    /** Centers a single line of text with software padding (legacy behavior). */
    fun centerTextSingleLine(text: String): ESCPosCommandBuilder {
        if (currentAlignment == TextAlignment.CENTER) {
            line(text.trim())
        } else {
            writeText(ESCPosTextLayout.centeredText(text, config.charsPerLine / currentWidthMultiplier))
            writeLF()
        }
        return this
    }

    /** Centers text and splits into multiple lines if needed (hardware alignment). */
    fun centerWrapped(text: String, maxLine: Int = 3): ESCPosCommandBuilder {
        val effectiveWidth = (config.charsPerLine / currentWidthMultiplier - 1).coerceAtLeast(1)
        val wrapped = ESCPosTextLayout.wrapText(text, effectiveWidth).let { lines ->
            if (lines.size > maxLine) {
                lines.take(maxLine).toMutableList().also { cut ->
                    val last = cut[maxLine - 1]
                    cut[maxLine - 1] = if (last.length > effectiveWidth - 3) last.take(effectiveWidth - 3) + "..." else last + "..."
                }
            } else lines
        }
        val prevAlign = currentAlignment
        setAlignment(TextAlignment.CENTER)
        wrapped.forEach { lineText ->
            previewBlocks.add(PreviewBlock.Text(
                text = lineText,
                alignment = TextAlignment.CENTER,
                isBold = isBold,
                isUnderline = isUnderline,
                isInverted = isInverted,
                widthMultiplier = currentWidthMultiplier,
                heightMultiplier = currentHeightMultiplier
            ))
            writeText(lineText)
            writeLF()
        }
        setAlignment(prevAlign)
        return this
    }

    /** Prints a divider line using a specific character. Forces left alignment. */
    fun divider(char: Char = '-'): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.Divider(char))
        val prevAlign = currentAlignment
        setAlignment(TextAlignment.LEFT)
        val safeMax = (config.charsPerLine / currentWidthMultiplier - 1).coerceAtLeast(1)
        line(char.toString().repeat(safeMax))
        setAlignment(prevAlign)
        return this
    }

    /** Prints a sub-divider line using a specific character. Forces left alignment. */
    fun subDivider(char: Char = '-'): ESCPosCommandBuilder {
        val prevAlign = currentAlignment
        setAlignment(TextAlignment.LEFT)
        val safeMax = (config.charsPerLine / currentWidthMultiplier - 1).coerceAtLeast(1)
        line(char.toString().repeat(safeMax))
        setAlignment(prevAlign)
        return this
    }

    /**
     * Executes a block with bold mode enabled, then disabled afterwards.
     */
    fun withBold(
        enabled: Boolean = true,
        block: ESCPosCommandBuilder.() -> Unit
    ): ESCPosCommandBuilder {
        if (enabled) bold(true)
        this.block()
        if (enabled) bold(false)
        return this
    }

    /**
     * Executes a block with a temporary text size, then resets to normal.
     * width/height: 1..8 (ESC/POS spec)
     */
    fun withTextSize(
        width: Int,
        height: Int,
        block: ESCPosCommandBuilder.() -> Unit
    ): ESCPosCommandBuilder {
        setTextSize(width, height)
        this.block()
        setTextSize(1, 1)
        return this
    }

    /**
     * Executes a block with a temporary alignment (ESC a n).
     */
    fun withAlignment(
        alignment: TextAlignment,
        block: ESCPosCommandBuilder.() -> Unit
    ): ESCPosCommandBuilder {
        setAlignment(alignment)
        this.block()
        setAlignment(TextAlignment.LEFT)
        return this
    }

    /** Feeds N empty lines. */
    fun feed(lines: Int = 1): ESCPosCommandBuilder {
        repeat(lines.coerceAtLeast(0)) { 
            previewBlocks.add(PreviewBlock.Space)
            writeLF() 
        }
        return this
    }

    /* ------------------------------------------------------------
     * Graphics, Barcodes, and QR Codes
     * ------------------------------------------------------------ */

    /**
     * Prints an image with advanced processing (Dithering, Levels, Rotation).
     * 
     * @param grayscale Grayscale pixel values (0-255).
     * @param width Image width.
     * @param height Image height.
     * @param dithering One of "FLOYD_STEINBERG", "ATKINSON", or "NONE".
     */
    fun imageAdvanced(
        grayscale: IntArray,
        width: Int,
        height: Int,
        dithering: String = "FLOYD_STEINBERG",
        contrast: Int = 0,
        brightness: Int = 0,
        rotation: Int = 0,
        center: Boolean = false
    ): ESCPosCommandBuilder {
        var processed = if (contrast != 0 || brightness != 0) {
            ESCPosImageHelper.adjustLevels(grayscale, contrast, brightness)
        } else {
            grayscale
        }

        var (bitonal, w, h) = when (dithering) {
            "ATKINSON" -> Triple(ESCPosImageHelper.applyAtkinson(processed, width, height), width, height)
            "NONE" -> Triple(BooleanArray(processed.size) { processed[it] < 128 }, width, height)
            else -> Triple(ESCPosImageHelper.applyFloydSteinberg(processed, width, height), width, height)
        }

        if (rotation != 0) {
            val rotated = ESCPosImageHelper.rotate(bitonal, w, h, rotation)
            bitonal = rotated.first
            w = rotated.second
            h = rotated.third
        }

        val packed = ESCPosImageHelper.packPixelsToRaster(bitonal, w, h)
        return image(packed, w, h, center)
    }

    /**
     * Prints an image with automatic scaling to fit the paper width.
     * The image is scaled to match `config.paperWidthDots` while maintaining aspect ratio.
     *
     * @param grayscale Grayscale pixel values (0-255).
     * @param width Original image width.
     * @param height Original image height.
     * @param dithering Dithering algorithm: "FLOYD_STEINBERG", "ATKINSON", or "NONE".
     * @param algorithm Scaling algorithm: "NEAREST" or "BILINEAR".
     */
    fun imageAutoScale(
        grayscale: IntArray,
        width: Int,
        height: Int,
        dithering: String = "FLOYD_STEINBERG",
        contrast: Int = 0,
        brightness: Int = 0,
        algorithm: String = "BILINEAR",
        center: Boolean = true
    ): ESCPosCommandBuilder {
        val targetWidth = config.paperWidthDots
        val (scaled, newW, newH) = ImageScaler.scaleToFit(grayscale, width, height, targetWidth, algorithm)
        return imageAdvanced(scaled, newW, newH, dithering, contrast, brightness, center = center)
    }

    /**
     * Renders and prints a PDF page using the platform renderer.
     * Only works on platforms that implement ESCPosRenderer (JVM, Android, iOS).
     * 
     * @param pdfData Raw PDF file bytes.
     * @param pageIndex Page index (0-based).
     * @param dithering Dithering algorithm for the rendered page.
     */
    suspend fun printPdfPage(
        pdfData: ByteArray,
        pageIndex: Int = 0,
        dithering: String = "FLOYD_STEINBERG",
        center: Boolean = true
    ): ESCPosCommandBuilder {
        try {
            val renderer = getPlatformRenderer()
            val bitonal = renderer.renderPdfPage(pdfData, pageIndex, config.paperWidthDots)
            if (bitonal != null) {
                val packed = ESCPosImageHelper.packPixelsToRaster(bitonal, config.paperWidthDots, bitonal.size / config.paperWidthDots)
                image(packed, config.paperWidthDots, bitonal.size / config.paperWidthDots, center)
            }
        } catch (_: Exception) {
            // Platform doesn't support PDF rendering
        }
        return this
    }

    /**
     * Decodes an image file (PNG/JPEG/BMP/GIF/WebP) from raw bytes and prints it.
     *
     * File-based counterpart of [image]: the caller hands over the bytes of a
     * downloaded or picked file and the platform decoder does the rest, so no
     * platform-specific image object is required.
     *
     * @param data Encoded image file bytes.
     * @param center Horizontally centre the image on the paper.
     * @return `true` when the image decoded and was queued, `false` when the
     *         bytes could not be decoded. Nothing is printed when `false`.
     */
    suspend fun printImageFile(data: ByteArray, center: Boolean = true): Boolean {
        val raster = PlatformImageHelper.decodeImageBytes(data, config.paperWidthDots)
            ?: return false
        image(raster.first, raster.second, raster.third, center)
        return true
    }

    /**
     * Renders one PDF page and prints it.
     *
     * Returns `false` when the platform cannot render PDFs (the web target has
     * no PDF renderer yet) or when the page index is out of range, so callers
     * can surface the failure instead of a silent no-op.
     *
     * @param data Raw PDF file bytes.
     * @param pageIndex Zero-based page index.
     * @param center Horizontally centre the page on the paper.
     */
    suspend fun printPdf(data: ByteArray, pageIndex: Int = 0, center: Boolean = true): Boolean {
        val width = config.paperWidthDots
        if (width <= 0) return false
        val bitonal = getPlatformRenderer().renderPdfPage(data, pageIndex, width) ?: return false
        val height = bitonal.size / width
        if (height <= 0) return false
        image(ESCPosImageHelper.packPixelsToRaster(bitonal, width, height), width, height, center)
        return true
    }

    /**
     * Prints every page of a PDF in order.
     *
     * Returns `false` when the platform reports no readable pages.
     */
    suspend fun printPdfAll(data: ByteArray, center: Boolean = true): Boolean {
        val pages = getPlatformRenderer().pdfPageCount(data)
        if (pages <= 0) return false
        var printed = 0
        for (page in 0 until pages) {
            if (printPdf(data, page, center)) printed++
        }
        return printed > 0
    }

    /**
     * Prints any supported file, detecting the type from magic bytes when [type]
     * is [PrintFileType.AUTO].
     *
     * @return `true` when something was queued for printing.
     */
    suspend fun printFile(
        data: ByteArray,
        type: PrintFileType = PrintFileType.AUTO,
        center: Boolean = true
    ): Boolean {
        val resolved = if (type == PrintFileType.AUTO) PrintFileType.fromBytes(data) else type
        return when (resolved) {
            PrintFileType.PDF -> printPdf(data, 0, center)
            PrintFileType.PNG, PrintFileType.JPEG, PrintFileType.GIF,
            PrintFileType.BMP, PrintFileType.WEBP -> printImageFile(data, center)
            PrintFileType.AUTO, null -> false
        }
    }

    /**
     * Prints a raster bit image (GS v 0).
     */
    fun image(
        bytes: ByteArray, 
        width: Int, 
        height: Int,
        center: Boolean = false
    ): ESCPosCommandBuilder {
        if (center) alignCenter()
        previewBlocks.add(
            PreviewBlock.Image(
                width = width,
                height = height,
                alignment = currentAlignment,
                previewData = PreviewRaster(width, height, bytes)
            )
        )
        
        val widthBytes = (width + 7) / 8
        val xL = widthBytes % 256
        val xH = widthBytes / 256
        val yL = height % 256
        val yH = height / 256

        writeRaw(0x1D, 0x76, 0x30, 0x00, xL, xH, yL, yH)
        writeBytes(bytes)
        
        if (center) alignLeft()
        return this
    }

    /**
     * Prints a Barcode (GS k).
     *
     * @param data Barcode content string.
     * @param type Barcode system (Default 73 = CODE128).
     * @param height Barcode height in dots (Default 162).
     * @param width Barcode width multiplier 2..6 (Default 3).
     */
    fun barcode(
        data: String,
        type: BarcodeType = BarcodeType.CODE128,
        height: Int = 162,
        width: Int = 3,
        center: Boolean = false
    ): ESCPosCommandBuilder {
        if (center) alignCenter()
        previewBlocks.add(PreviewBlock.Barcode(data, currentAlignment))
        
        // Set height
        writeRaw(0x1D, 0x68, height.coerceIn(1, 255))
        // Set width
        writeRaw(0x1D, 0x77, width.coerceIn(2, 6))
        
        // Print barcode (System B: 1D 6B m n d1...dn)
        val bytes = encodeString(data, config.charset)
        writeRaw(0x1D, 0x6B, type.value, bytes.size)
        writeBytes(bytes)
        
        if (center) alignLeft()
        return this
    }

    /**
     * Prints a PDF417 barcode.
     */
    fun pdf417(
        data: String, 
        columns: Int = 0, 
        rows: Int = 0, 
        width: Int = 3, 
        height: Int = 3, 
        errorLevel: Int = 1,
        center: Boolean = false
    ): ESCPosCommandBuilder {
        if (center) alignCenter()
        previewBlocks.add(PreviewBlock.Barcode(data, currentAlignment))

        val bytes = encodeString(data, config.charset)
        val pL = (bytes.size + 3) % 256
        val pH = (bytes.size + 3) / 256

        // Set number of columns (fn 65)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x30, 0x41, columns)
        // Set number of rows (fn 66)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x30, 0x42, rows)
        // Set width of module (fn 67)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x30, 0x43, width)
        // Set row height (fn 68)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x30, 0x44, height)
        // Set error correction (fn 69)
        writeRaw(0x1D, 0x28, 0x6B, 0x04, 0x00, 0x30, 0x45, 0x30, errorLevel)
        // Store data (fn 80)
        writeRaw(0x1D, 0x28, 0x6B, pL, pH, 0x30, 0x50, 0x30)
        writeBytes(bytes)
        // Print (fn 81)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x30, 0x51, 0x30)
        
        if (center) alignLeft()
        return this
    }

    /**
     * Prints a DataMatrix barcode.
     */
    fun dataMatrix(data: String, size: Int = 0, center: Boolean = false): ESCPosCommandBuilder {
        if (center) alignCenter()
        previewBlocks.add(PreviewBlock.Barcode(data, currentAlignment))

        val bytes = encodeString(data, config.charset)
        val pL = (bytes.size + 3) % 256
        val pH = (bytes.size + 3) / 256

        // Set module size (fn 67)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x34, 0x43, size.coerceIn(0, 16))
        // Store data (fn 80)
        writeRaw(0x1D, 0x28, 0x6B, pL, pH, 0x34, 0x50, 0x30)
        writeBytes(bytes)
        // Print (fn 81)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x34, 0x51, 0x30)
        
        if (center) alignLeft()
        return this
    }

    /**
     * Prints a QR Code using the legacy "System A" sequence.
     * Use this as a fallback for older printers.
     */
    fun qrLegacy(data: String, size: Int = 3, center: Boolean = false): ESCPosCommandBuilder {
        if (center) alignCenter()
        previewBlocks.add(PreviewBlock.Barcode(data, currentAlignment))
        
        val bytes = encodeString(data, config.charset)
        // GS k 11 pL pH ...
        writeRaw(0x1D, 0x6B, 11, bytes.size % 256, bytes.size / 256)
        writeBytes(bytes)
        
        if (center) alignLeft()
        return this
    }

    /**
     * Prints a QR Code using the standard native sequence (GS ( k).
     * Strictly follows the 5-step hardware sequence.
     *
     * @param data QR code content.
     * @param size Module size 1..16 (Default 8).
     * @param center Whether to center the QR code.
     */
    fun qrCodeNative(
        data: String, 
        size: Int = 8, 
        level: QRCodeLevel = QRCodeLevel.L,
        center: Boolean = false
    ): ESCPosCommandBuilder {
        if (center) alignCenter()
        previewBlocks.add(PreviewBlock.QRCode(data, currentAlignment))

        val bytes = encodeString(data, config.charset)
        val numBytes = bytes.size + 3
        val pL = numBytes % 256
        val pH = numBytes / 256

        // 1. Tentukan Model (1D 28 6B 04 00 31 41 n1 n2)
        // n1=50 (Model 2), n2=0
        writeRaw(0x1D, 0x28, 0x6B, 0x04, 0x00, 0x31, 0x41, 0x32, 0x00)

        // 2. Tentukan Ukuran Module (1D 28 6B 03 00 31 43 n)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x43, size.coerceIn(1, 16))

        // 3. Tentukan Error Correction (1D 28 6B 03 00 31 45 n)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x45, level.value)

        // 4. Simpan Data ke Memory (1D 28 6B pL pH 31 50 30 d1...dk)
        writeRaw(0x1D, 0x28, 0x6B, pL, pH, 0x31, 0x50, 0x30)
        writeBytes(bytes)

        // 5. Cetak QR (1D 28 6B 03 00 31 51 30)
        writeRaw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x51, 0x30)

        if (center) alignLeft()
        return this
    }

    /** Alias for qrCodeNative to maintain backward compatibility. */
    fun qrCode(
        data: String, 
        size: Int = 8, 
        level: QRCodeLevel = QRCodeLevel.L, 
        center: Boolean = false
    ): ESCPosCommandBuilder {
        return qrCodeNative(data, size, level, center)
    }

    /* ------------------------------------------------------------
     * STATEFUL STYLING (for easier migration)
     * ------------------------------------------------------------ */

    fun alignCenter(): ESCPosCommandBuilder {
        setAlignment(TextAlignment.CENTER)
        return this
    }

    fun alignLeft(): ESCPosCommandBuilder {
        setAlignment(TextAlignment.LEFT)
        return this
    }

    fun alignRight(): ESCPosCommandBuilder {
        setAlignment(TextAlignment.RIGHT)
        return this
    }

    fun bold(enabled: Boolean): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("BOLD", if (enabled) "On" else "Off"))
        this.isBold = enabled
        if (enabled) boldOn() else boldOff()
        return this
    }

    fun underline(enabled: Boolean): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("UNDERLINE", if (enabled) "On" else "Off"))
        this.isUnderline = enabled
        if (enabled) underlineOn() else underlineOff()
        return this
    }

    fun invert(enabled: Boolean): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("INVERT", if (enabled) "On" else "Off"))
        this.isInverted = enabled
        if (enabled) invertOn() else invertOff()
        return this
    }

    fun bigFont(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("FONT", "2x"))
        setTextSize(2, 2)
        return this
    }

    fun normalFont(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("FONT", "1x"))
        setTextSize(1, 1)
        return this
    }

    fun feedLines(lines: Int): ESCPosCommandBuilder = feed(lines)

    /**
     * Prints a calibration ruler to help identify the hardware's printable area in dots.
     * Output format: 0    50   100  150...
     *                |....|....|....|....
     */
    fun printRuler(): ESCPosCommandBuilder {
        val totalDots = if (hardwareTotalDots > 0) hardwareTotalDots else config.paperWidthDots
        line("HARDWARE CALIBRATION RULER")
        line("-".repeat(config.charsPerLine))
        
        // Numbers row (every 50 dots)
        val numbers = StringBuilder()
        for (i in 0..totalDots step 50) {
            numbers.append(i.toString().padEnd(5))
        }
        line(numbers.toString())
        
        // Ticks row (every 10 dots)
        val ticks = StringBuilder()
        for (i in 0..totalDots step 10) {
            ticks.append(if (i % 50 == 0) "|" else ".")
        }
        line(ticks.toString())
        
        line("-".repeat(config.charsPerLine))
        line("Max Dots Configured: $totalDots")
        feed(3)
        return this
    }

    /** Sends the ESC @ command (printer reset/initialize). */
    fun initialize(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("INIT", ""))
        writeRaw(0x1B, 0x40) // Reset
        setLeftMargin(config.leftMargin)
        setPrintableAreaWidth(config.paperWidthDots) // Align hardware to paper size
        if (config.lineSpacing > 0) setLineSpacing(config.lineSpacing)
        // Apply the configured hardware code page after reset so it matches the
        // charset used to encode payloads (byte-level `config.charset`).
        if (codePage != 0x00.toByte()) setPrintCodePage(codePage)
        return this
    }

    /**
     * Sets the left margin of the printable area. (GS L nL nH)
     * n = nL + nH * 256
     */
    fun setLeftMargin(dots: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("LEFT MARGIN", "${dots}dots"))
        val nL = dots % 256
        val nH = dots / 256
        writeRaw(0x1D, 0x4C, nL, nH)
        return this
    }

    /**
     * Sets the width of the printable area. (GS W nL nH)
     * n = nL + nH * 256
     */
    fun setPrintableAreaWidth(dots: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PRINT AREA", "${dots}dots"))
        val nL = dots % 256
        val nH = dots / 256
        writeRaw(0x1D, 0x57, nL, nH)
        return this
    }

    /**
     * Cuts the paper (full or partial, if supported).
     */
    fun cut(full: Boolean = true): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("CUT", if (full) "Full" else "Partial"))
        val mode: Int = if (full) 0x00 else 0x01
        writeRaw(0x1D, 0x56, mode)
        return this
    }

    /**
     * Pulse command to kick the cash drawer.
     * Usually pin 2 or pin 5 (Default pin 2).
     */
    fun openCashDrawer(pin: Int = 0): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("CASH DRAWER", "Pin $pin"))
        val p = if (pin == 0) 0x00 else 0x01
        writeRaw(0x1B, 0x70, p, 0x32, 0xFF)
        return this
    }

    /**
     * Sends a beep command to the printer (ESC ( A).
     * @param count Number of beeps (1..9).
     * @param duration Duration of each beep (1..9 * 100ms).
     */
    fun beep(count: Int = 1, duration: Int = 1): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("BEEP", "$count x ${duration * 100}ms"))
        writeRaw(0x1B, 0x28, 0x41, 0x02, 0x00, count.coerceIn(1, 9), duration.coerceIn(1, 9))
        return this
    }

    /**
     * Sends custom raw bytes to the printer.
     */
    fun rawCommand(vararg bytes: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("RAW", bytes.joinToString(" ") { "0x${it.toString(16).padStart(2, '0')}" }))
        writeRaw(*bytes)
        return this
    }

    /**
     * Best-effort print density command used by many low-cost ESC/POS printers.
     * Some firmware ignores this command or uses vendor-specific alternatives.
     */
    fun setPrintDensity(level: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("DENSITY", "Level $level"))
        writeRaw(0x12, 0x23, level.coerceIn(0, 15))
        return this
    }

    /**
     * Best-effort thermal head heat configuration (ESC 7).
     * Higher values can make output darker but may slow printing and stress the printer.
     */
    fun setHeatConfig(
        dots: Int = HeatConfig.DEFAULT.dots,
        time: Int = HeatConfig.DEFAULT.time,
        interval: Int = HeatConfig.DEFAULT.interval
    ): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("HEAT", "Dots=$dots Time=$time Interval=$interval"))
        writeRaw(
            0x1B,
            0x37,
            dots.coerceIn(0, 255),
            time.coerceIn(0, 255),
            interval.coerceIn(0, 255)
        )
        return this
    }

    fun setHeatConfig(config: HeatConfig): ESCPosCommandBuilder {
        return setHeatConfig(config.dots, config.time, config.interval)
    }

    /**
     * Applies a named quality profile using common density/heat commands.
     */
    fun printQuality(quality: PrintQuality): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("QUALITY", "density=${quality.density}"))
        setPrintDensity(quality.density)
        quality.heatConfig?.let { setHeatConfig(it) }
        return this
    }

    /**
     * Sets line spacing in dots (n/180 inch or n/203 inch depending on printer).
     * ESC 3 n
     */
    fun setLineSpacing(dots: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("LINE SPACING", "${dots}dots"))
        writeRaw(0x1B, 0x33, dots.coerceIn(0, 255))
        return this
    }

    /**
     * Resets line spacing to default (1/6 inch).
     * ESC 2
     */
    fun resetLineSpacing(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("LINE SPACING", "Default"))
        writeRaw(0x1B, 0x32)
        return this
    }

    /**
     * Selects a code page for the printer (ESC t n).
     *
     * @param page Code page index (check your printer's manual, e.g., 0x00 for PC437, 0x10 for WPC1252).
     */
    fun selectCodePage(page: Byte): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("CODE PAGE", "0x${page.toUByte().toString(16).padStart(2, '0')}"))
        writeRaw(0x1B, 0x74, page.toInt())
        return this
    }

    /**
     * Inquires printer status (DLE EOT n).
     * 1: Printer status
     * 2: Offline status
     * 3: Error status
     * 4: Paper roll sensor status
     */
    fun checkStatus(type: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("STATUS CHECK", "Type $type"))
        writeRaw(0x10, 0x04, type.coerceIn(1, 4))
        return this
    }

    /* ------------------------------------------------------------
     * Page Mode Support (ESC L)
     * ------------------------------------------------------------ */

    /** Enters Page Mode (ESC L). */
    fun enterPageMode(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PAGE MODE", "Enter"))
        writeRaw(0x1B, 0x4C)
        return this
    }

    /** Exits Page Mode and returns to Standard Mode (ESC S). */
    fun exitPageMode(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PAGE MODE", "Exit"))
        writeRaw(0x1B, 0x53)
        return this
    }

    /**
     * Sets the print area in Page Mode (ESC W).
     * All parameters are in dots.
     */
    fun setPagePrintArea(x: Int, y: Int, width: Int, height: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PAGE AREA", "$x,$y ${width}x$height"))
        val xL = x % 256; val xH = x / 256
        val yL = y % 256; val yH = y / 256
        val dxL = width % 256; val dxH = width / 256
        val dyL = height % 256; val dyH = height / 256
        writeRaw(0x1B, 0x57, xL, xH, yL, yH, dxL, dxH, dyL, dyH)
        return this
    }

    /**
     * Sets the absolute vertical print position in Page Mode (GS $ nL nH).
     */
    fun setPageVerticalPosition(dots: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PAGE VERTICAL", "${dots}dots"))
        val nL = dots % 256
        val nH = dots / 256
        writeRaw(0x1D, 0x24, nL, nH)
        return this
    }

    /**
     * Sets the absolute horizontal print position (ESC $ nL nH).
     */
    fun setHorizontalPosition(dots: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("H POSITION", "${dots}dots"))
        val nL = dots % 256
        val nH = dots / 256
        writeRaw(0x1B, 0x24, nL, nH)
        return this
    }

    /**
     * Prints all data in the page area and returns to Standard Mode (ESC FF).
     */
    fun printPageAndReturn(): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PRINT PAGE", ""))
        writeRaw(0x1B, 0x0C)
        return this
    }

    /**
     * Sets the print direction in Page Mode (ESC T n).
     * 0: Left to right
     * 1: Bottom to top
     * 2: Right to left
     * 3: Top to bottom
     */
    fun setPageDirection(direction: Int): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PAGE DIRECTION", direction.toString()))
        writeRaw(0x1B, 0x54, direction.coerceIn(0, 3))
        return this
    }

    /**
     * Attaches an in-memory NV logo cache (usually managed by [KmpPrinter] or [PrinterSession])
     * so [printNvLogo] can automatically fall back to raster printing if NV RAM is unsupported.
     */
    fun attachNvLogoCache(cache: Map<Int, NvCachedLogo>): ESCPosCommandBuilder {
        nvLogoCache.clear()
        nvLogoCache.putAll(cache)
        return this
    }

    /**
     * Prints a previously stored NV bit image (`FS p n m`).
     * @param n NV image index (defined in printer memory).
     * @param mode 0: Normal, 1: Double-width, 2: Double-height, 3: Quadruple.
     */
    fun printNVImage(n: Int, mode: Int = 0): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("NV IMAGE", "#$n mode=$mode"))
        writeRaw(0x1C, 0x70, n.coerceIn(1, 255), mode.coerceIn(0, 3))
        return this
    }

    /**
     * Registers a pre-packed 1-bit raster logo into printer NV memory (`FS q` or `GS ( L`)
     * and stores it in this builder's local fallback cache.
     */
    fun registerNvImage(
        key: Int = 1,
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        storageMode: NvStorageMode = NvStorageMode.LEGACY_FS
    ): ESCPosCommandBuilder {
        val slot = key.coerceIn(1, 255)
        nvLogoCache[slot] = NvCachedLogo(
            key = slot,
            rasterBytes = rasterBytes,
            width = width,
            height = height,
            storageMode = storageMode,
            nvSupported = storageMode != NvStorageMode.RASTER_FALLBACK
        )
        when (storageMode) {
            NvStorageMode.LEGACY_FS -> {
                previewBlocks.add(PreviewBlock.SystemCommand("DEFINE NV", "#$slot ${width}x${height}"))
                writeBytes(NVGraphicsHelper.defineNVBitImageFromRaster(rasterBytes, width, height))
            }
            NvStorageMode.GS_L -> {
                val (kc1, kc2) = nvKeyCodes(slot)
                previewBlocks.add(PreviewBlock.SystemCommand("DEFINE GRAPHIC", "#$slot ${width}x${height}"))
                writeBytes(NVGraphicsHelper.defineDownloadGraphicsFromRaster(rasterBytes, width, height, kc1, kc2))
            }
            NvStorageMode.RASTER_FALLBACK -> {
                // No NV flash write needed; kept in memory for raster fallback printing.
            }
        }
        return this
    }

    /**
     * Registers a grayscale logo into printer NV memory (`FS q` or `GS ( L`).
     */
    fun registerNvImage(
        key: Int = 1,
        grayscale: IntArray,
        width: Int,
        height: Int,
        autoScale: Boolean = true,
        threshold: Int = 128,
        storageMode: NvStorageMode = NvStorageMode.LEGACY_FS
    ): ESCPosCommandBuilder {
        val (finalPixels, finalW, finalH) = if (autoScale && width != config.paperWidthDots) {
            ImageScaler.scaleToFit(grayscale, width, height, config.paperWidthDots)
        } else {
            Triple(grayscale, width, height)
        }
        val packed = ESCPosImageHelper.packGrayscaleToRaster(finalPixels, finalW, finalH, threshold)
        return registerNvImage(key, packed, finalW, finalH, storageMode)
    }

    /**
     * Prints a cached NV logo by [key] (`FS p` or `GS ( L`), automatically falling back
     * to direct bitonal raster printing (`GS v 0`) if the cached entry indicates NV RAM
     * is unsupported by the printer firmware.
     */
    fun printNvLogo(
        key: Int = 1,
        mode: NvImageMode = NvImageMode.NORMAL,
        storageMode: NvStorageMode? = null,
        center: Boolean = true,
        fallbackToRaster: Boolean = true
    ): ESCPosCommandBuilder {
        val slot = key.coerceIn(1, 255)
        val cached = nvLogoCache[slot]
        val resolvedMode = storageMode ?: cached?.storageMode ?: NvStorageMode.LEGACY_FS

        if (cached != null && fallbackToRaster &&
            (!cached.nvSupported || resolvedMode == NvStorageMode.RASTER_FALLBACK)
        ) {
            return image(cached.rasterBytes, cached.width, cached.height, center)
        }

        if (center) alignCenter()
        when (resolvedMode) {
            NvStorageMode.LEGACY_FS -> printNVImage(slot, mode.code)
            NvStorageMode.GS_L -> {
                previewBlocks.add(PreviewBlock.SystemCommand("PRINT GRAPHIC", "#$slot mode=${mode.name}"))
                writeBytes(NVGraphicsHelper.printDownloadGraphicsForSlot(slot, mode.code))
            }
            NvStorageMode.RASTER_FALLBACK -> {
                if (cached != null) {
                    if (center) alignLeft()
                    return image(cached.rasterBytes, cached.width, cached.height, center)
                }
                // No cached raster available — try legacy FS p as last resort
                printNVImage(slot, mode.code)
            }
        }
        if (center) alignLeft()
        return this
    }

    /**
     * Convenience alias matching [printNvLogo] for callers migrating from `printNvImage`.
     */
    fun printNvImage(
        key: Int = 1,
        mode: NvImageMode = NvImageMode.NORMAL,
        storageMode: NvStorageMode? = null,
        center: Boolean = false,
        fallbackToRaster: Boolean = true
    ): ESCPosCommandBuilder = printNvLogo(key, mode, storageMode, center, fallbackToRaster)

    /**
     * Defines (stores) an NV bit image in the printer's non-volatile memory.
     * The image persists even after power off.
     *
     * @param grayscale Grayscale pixel values (0-255).
     * @param width Image width in pixels.
     * @param height Image height in pixels.
     * @param autoScale If true, scales the image to fit the paper width.
     */
    fun defineNVBitImage(
        grayscale: IntArray,
        width: Int,
        height: Int,
        autoScale: Boolean = true,
        threshold: Int = 128
    ): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("DEFINE NV", "${width}x${height}"))
        val (finalPixels, finalW, finalH) = if (autoScale && width != config.paperWidthDots) {
            ImageScaler.scaleToFit(grayscale, width, height, config.paperWidthDots)
        } else {
            Triple(grayscale, width, height)
        }
        val bytes = NVGraphicsHelper.defineNVBitImage(1, finalPixels, finalW, finalH, threshold)
        writeBytes(bytes)
        return this
    }

    /**
     * Deletes all NV bit images from the printer's non-volatile memory.
     */
    fun deleteNVBitImages(): ESCPosCommandBuilder {
        nvLogoCache.clear()
        previewBlocks.add(PreviewBlock.SystemCommand("DELETE NV", "All"))
        writeBytes(NVGraphicsHelper.deleteAllNVBitImages())
        return this
    }

    /**
     * Defines a download graphic using the newer GS ( L command.
     * Supported by newer Epson-compatible printers.
     */
    fun defineDownloadGraphic(
        grayscale: IntArray,
        width: Int,
        height: Int,
        keyCode1: Int = 0x20,
        keyCode2: Int = 0x20
    ): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("DEFINE GRAPHIC", "${width}x${height}"))
        val bytes = NVGraphicsHelper.defineDownloadGraphics(grayscale, width, height, keyCode1, keyCode2)
        writeBytes(bytes)
        return this
    }

    /**
     * Prints a previously defined download graphic.
     */
    fun printDownloadGraphic(keyCode1: Int = 0x20, keyCode2: Int = 0x20): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("PRINT GRAPHIC", ""))
        writeBytes(NVGraphicsHelper.printDownloadGraphics(keyCode1, keyCode2))
        return this
    }
    /* ------------------------------------------------------------
     * Low-level ESC/POS byte operations
     * ------------------------------------------------------------ */

    fun writeRaw(vararg bytes: Int): ESCPosCommandBuilder {
        bytes.forEach { buffer.add(it.toByte()) }
        return this
    }

    fun writeBytes(bytes: ByteArray): ESCPosCommandBuilder {
        buffer.addAll(bytes.asList())
        return this
    }

    private fun writeText(text: String) {
        if (text.isNotEmpty()) {
            val bytes = ngga.ring.printer.util.platform.encodeString(text, config.charset)
            writeBytes(bytes)
        }
    }

    private fun writeLF() {
        buffer.add(0x0A) // Line feed
    }

    /* ------------------------------------------------------------
     * ESC/POS Styling (Internal)
     * ------------------------------------------------------------ */

    private fun boldOn() = writeRaw(0x1B, 0x45, 0x01)
    private fun boldOff() = writeRaw(0x1B, 0x45, 0x00)

    private fun underlineOn() = writeRaw(0x1B, 0x2D, 0x01)
    private fun underlineOff() = writeRaw(0x1B, 0x2D, 0x00)

    private fun invertOn() = writeRaw(0x1D, 0x42, 0x01)
    private fun invertOff() = writeRaw(0x1D, 0x42, 0x00)

    fun setAlignment(align: TextAlignment): ESCPosCommandBuilder {
        previewBlocks.add(PreviewBlock.SystemCommand("ALIGN", align.name))
        this.currentAlignment = align
        val mode = when (align) {
            TextAlignment.LEFT -> 0
            TextAlignment.CENTER -> 1
            TextAlignment.RIGHT -> 2
        }
        writeRaw(0x1B, 0x61, mode)
        return this
    }

    private fun setTextSize(width: Int, height: Int) {
        val w = width.coerceIn(1, 8) - 1
        val h = height.coerceIn(1, 8) - 1
        currentWidthMultiplier = width.coerceIn(1, 8)
        currentHeightMultiplier = height.coerceIn(1, 8)
        val size = (w shl 4) or h
        writeRaw(0x1D, 0x21, size)
        
        // RE-APPLY ALIGNMENT:
        // Some printers reset alignment to LEFT when GS ! n (set size) is called.
        // We re-send the current alignment command to ensure consistency.
        val alignMode = when (currentAlignment) {
            TextAlignment.LEFT -> 0
            TextAlignment.CENTER -> 1
            TextAlignment.RIGHT -> 2
        }
        writeRaw(0x1B, 0x61, alignMode)
    }
}
