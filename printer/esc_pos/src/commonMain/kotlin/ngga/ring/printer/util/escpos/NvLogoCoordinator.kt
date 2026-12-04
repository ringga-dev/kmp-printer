package ngga.ring.printer.util.escpos

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ngga.ring.printer.model.NvCachedLogo
import ngga.ring.printer.model.NvStorageMode
import ngga.ring.printer.model.PrintStatus
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnectionType
import ngga.ring.printer.model.PrinterErrorCode
import ngga.ring.printer.model.nvKeyCodes
import ngga.ring.printer.util.PrinterLogger
import ngga.ring.printer.util.platform.ESCPosImageHelper as PlatformImageHelper

/**
 * Shared thread-safe NV logo cache & registration coordinator used by [ngga.ring.printer.KmpPrinter]
 * and [ngga.ring.printer.session.DefaultPrinterSession].
 */
internal class NvLogoCoordinator {
    private val mutex = Mutex()
    private val cachesByEndpoint = mutableMapOf<String, MutableMap<Int, NvCachedLogo>>()

    private fun endpointKey(config: PrinterConfig): String {
        val type = PrinterConnectionType.normalize(config.connectionType)
        return "$type|${config.address.orEmpty()}|${config.port}"
    }

    private fun resolveMaxWidthDots(config: PrinterConfig): Int {
        return if (config.paperWidthDots > 0) {
            config.paperWidthDots
        } else {
            ((config.paperWidth - 10) * 8).coerceAtLeast(384)
        }
    }

    suspend fun snapshotFor(config: PrinterConfig): Map<Int, NvCachedLogo> = mutex.withLock {
        cachesByEndpoint[endpointKey(config)]?.toMap().orEmpty()
    }

    suspend fun markNvUnsupported(config: PrinterConfig) = mutex.withLock {
        val map = cachesByEndpoint[endpointKey(config)] ?: return@withLock
        map.keys.toList().forEach { key ->
            val current = map[key] ?: return@forEach
            map[key] = current.copy(nvSupported = false)
        }
    }

    suspend fun clear(config: PrinterConfig? = null) = mutex.withLock {
        if (config == null) {
            cachesByEndpoint.clear()
        } else {
            cachesByEndpoint.remove(endpointKey(config))
        }
    }

    fun registerFromImageBytes(
        config: PrinterConfig,
        key: Int,
        imageBytes: ByteArray,
        storageMode: NvStorageMode,
        fallbackToRaster: Boolean,
        dispatchRaw: (ByteArray) -> Flow<PrintStatus>
    ): Flow<PrintStatus> = flow {
        emit(PrintStatus.Processing)
        val maxWidth = resolveMaxWidthDots(config)
        val decoded = PlatformImageHelper.decodeImageBytes(imageBytes, maxWidth)
        if (decoded == null) {
            val message = "Failed to decode NV logo image bytes."
            PrinterLogger.warn("NvLogo", message)
            emit(PrintStatus.Error(message, PrinterErrorCode.INVALID_CONFIG))
            return@flow
        }
        val (raster, width, height) = decoded
        registerRasterInternal(
            config = config,
            key = key,
            rasterBytes = raster,
            width = width,
            height = height,
            storageMode = storageMode,
            fallbackToRaster = fallbackToRaster,
            dispatchRaw = dispatchRaw
        ).collect { status ->
            emit(status)
        }
    }

    fun registerFromRaster(
        config: PrinterConfig,
        key: Int,
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        storageMode: NvStorageMode,
        fallbackToRaster: Boolean,
        dispatchRaw: (ByteArray) -> Flow<PrintStatus>
    ): Flow<PrintStatus> = flow {
        emit(PrintStatus.Processing)
        registerRasterInternal(
            config = config,
            key = key,
            rasterBytes = rasterBytes,
            width = width,
            height = height,
            storageMode = storageMode,
            fallbackToRaster = fallbackToRaster,
            dispatchRaw = dispatchRaw
        ).collect { status ->
            emit(status)
        }
    }

    private fun registerRasterInternal(
        config: PrinterConfig,
        key: Int,
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        storageMode: NvStorageMode,
        fallbackToRaster: Boolean,
        dispatchRaw: (ByteArray) -> Flow<PrintStatus>
    ): Flow<PrintStatus> = flow {
        val slot = key.coerceIn(1, 255)
        if (width <= 0 || height <= 0 || rasterBytes.isEmpty()) {
            emit(PrintStatus.Error("Invalid NV logo dimensions or empty raster payload.", PrinterErrorCode.INVALID_CONFIG))
            return@flow
        }

        if (storageMode == NvStorageMode.RASTER_FALLBACK) {
            storeCache(
                config = config,
                entry = NvCachedLogo(slot, rasterBytes, width, height, storageMode, nvSupported = false)
            )
            emit(PrintStatus.Success)
            return@flow
        }

        val payload = buildDefinePayload(config, slot, rasterBytes, width, height, storageMode)
        var succeeded = false
        var lastError: PrintStatus.Error? = null

        dispatchRaw(payload).collect { status ->
            when (status) {
                is PrintStatus.Success -> {
                    succeeded = true
                    emit(status)
                }
                is PrintStatus.Error -> {
                    lastError = status
                    if (!fallbackToRaster) {
                        emit(status)
                    }
                }
                else -> emit(status)
            }
        }

        if (succeeded) {
            storeCache(
                config = config,
                entry = NvCachedLogo(slot, rasterBytes, width, height, storageMode, nvSupported = true)
            )
        } else if (fallbackToRaster) {
            PrinterLogger.warn(
                "NvLogo",
                "NV flash registration failed (${lastError?.message ?: "unsupported"}); caching raster fallback for slot #$slot."
            )
            storeCache(
                config = config,
                entry = NvCachedLogo(slot, rasterBytes, width, height, storageMode, nvSupported = false)
            )
            emit(PrintStatus.Success)
        }
    }

    private suspend fun buildDefinePayload(
        config: PrinterConfig,
        slot: Int,
        rasterBytes: ByteArray,
        width: Int,
        height: Int,
        storageMode: NvStorageMode
    ): ByteArray {
        return when (storageMode) {
            NvStorageMode.LEGACY_FS -> {
                if (slot == 1) {
                    NVGraphicsHelper.defineNVBitImageFromRaster(rasterBytes, width, height)
                } else {
                    val existing = snapshotFor(config)
                    val orderedSlots = (1..slot).mapNotNull { idx ->
                        if (idx == slot) {
                            Triple(rasterBytes, width, height)
                        } else {
                            existing[idx]?.let { Triple(it.rasterBytes, it.width, it.height) }
                        }
                    }
                    NVGraphicsHelper.defineNVBitImagesFromRaster(orderedSlots)
                }
            }
            NvStorageMode.GS_L -> {
                val (kc1, kc2) = nvKeyCodes(slot)
                NVGraphicsHelper.defineDownloadGraphicsFromRaster(rasterBytes, width, height, kc1, kc2)
            }
            NvStorageMode.RASTER_FALLBACK -> ByteArray(0)
        }
    }

    private suspend fun storeCache(config: PrinterConfig, entry: NvCachedLogo) = mutex.withLock {
        val map = cachesByEndpoint.getOrPut(endpointKey(config)) { mutableMapOf() }
        map[entry.key] = entry
    }
}
