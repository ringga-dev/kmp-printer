package ngga.ring.printer.manager

import kotlinx.coroutines.delay
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.model.PrinterStatus

/**
 * Strategy interface that sends protocol-specific status inquiries and decodes
 * the printer response into a normalized [PrinterStatus].
 */
interface PrinterStatusCodec {
    val protocol: PrinterProtocol
    val probeCommand: ByteArray
    suspend fun query(connector: PrinterConnector): PrinterStatus
}

/**
 * Registry of built-in [PrinterStatusCodec] implementations per [PrinterProtocol].
 */
object PrinterStatusCodecs {
    fun forProtocol(protocol: PrinterProtocol): PrinterStatusCodec = when (protocol) {
        PrinterProtocol.ESC_POS -> EscPosStatusCodec
        PrinterProtocol.TSPL -> TsplStatusCodec
        PrinterProtocol.CPCL -> CpclStatusCodec
        PrinterProtocol.STAR_PRNT -> StarPrntStatusCodec
    }

    /**
     * Returns the safe liveness probe byte sequence for [protocol].
     */
    fun probeCommand(protocol: PrinterProtocol): ByteArray = forProtocol(protocol).probeCommand
}

/**
 * ESC/POS `DLE EOT n` (types 1..4) real-time status codec.
 */
object EscPosStatusCodec : PrinterStatusCodec {
    override val protocol: PrinterProtocol = PrinterProtocol.ESC_POS
    override val probeCommand: ByteArray = byteArrayOf(0x10, 0x04, 0x01)

    override suspend fun query(connector: PrinterConnector): PrinterStatus {
        val statusBytes = mutableListOf<Byte>()
        for (type in 1..4) {
            val command = byteArrayOf(0x10, 0x04, type.toByte())
            if (!connector.sendData(command)) {
                return transportWriteFailed(connector, "ESC/POS")
            }
            delay(QUERY_SETTLE_DELAY_MS)
            val response = connector.readData(1, READ_TIMEOUT_MS)
            if (response != null && response.isNotEmpty()) {
                statusBytes.add(response[0])
            }
        }

        if (statusBytes.isEmpty()) {
            return noReadbackStatus(connector)
        }
        return parseBytes(statusBytes)
    }

    internal fun parseBytes(bytes: List<Byte>): PrinterStatus {
        val type1 = bytes.getOrNull(0)?.toInt()?.and(0xFF) ?: 0x12
        val type2 = bytes.getOrNull(1)?.toInt()?.and(0xFF) ?: 0x12
        val type3 = bytes.getOrNull(2)?.toInt()?.and(0xFF) ?: 0x12
        val type4 = bytes.getOrNull(3)?.toInt()?.and(0xFF) ?: 0x12

        val isOnline = (type1 and 0x08) == 0
        val isCoverOpen = (type2 and 0x04) != 0
        val isCutterError = (type3 and 0x08) != 0
        val isUnrecoverableError = (type3 and 0x20) != 0
        val isPaperNearEnd = (type4 and 0x0C) != 0
        val isPaperOut = (type4 and 0x60) != 0

        return PrinterStatus(
            isOnline = isOnline,
            isCoverOpen = isCoverOpen,
            isPaperOut = isPaperOut,
            isPaperNearEnd = isPaperNearEnd,
            isError = isCutterError || isUnrecoverableError,
            rawBytes = bytes.toByteArray()
        )
    }
}

/**
 * TSPL `<ESC>!?` (`0x1B 0x21 0x3F`) real-time label printer status codec.
 */
object TsplStatusCodec : PrinterStatusCodec {
    override val protocol: PrinterProtocol = PrinterProtocol.TSPL
    override val probeCommand: ByteArray = byteArrayOf(0x1B, 0x21, 0x3F)

    override suspend fun query(connector: PrinterConnector): PrinterStatus {
        val command = probeCommand
        if (!connector.sendData(command)) {
            return transportWriteFailed(connector, "TSPL")
        }
        delay(QUERY_SETTLE_DELAY_MS)
        val response = connector.readData(1, READ_TIMEOUT_MS)
        if (response == null || response.isEmpty()) {
            return noReadbackStatus(connector)
        }
        return parseByte(response[0])
    }

    internal fun parseByte(statusByte: Byte): PrinterStatus {
        val flags = statusByte.toInt() and 0xFF
        val headOpen = (flags and 0x01) != 0
        val paperJam = (flags and 0x02) != 0
        val outOfPaper = (flags and 0x04) != 0
        val outOfRibbon = (flags and 0x08) != 0
        val paused = (flags and 0x10) != 0
        val otherError = (flags and 0x80) != 0

        val hasError = paperJam || outOfRibbon || otherError
        return PrinterStatus(
            isOnline = !headOpen && !outOfPaper && !paused && !hasError,
            isCoverOpen = headOpen,
            isPaperOut = outOfPaper,
            isError = hasError,
            rawBytes = byteArrayOf(statusByte),
            message = when {
                headOpen -> "TSPL print head open"
                outOfPaper -> "TSPL label roll out of paper"
                paperJam -> "TSPL paper jam"
                outOfRibbon -> "TSPL ribbon out"
                paused -> "TSPL printer paused"
                else -> "TSPL ready"
            }
        )
    }
}

/**
 * CPCL status query (`ESC h` / `0x1B 0x68` and `! U1 getvar "device.status"`) codec.
 */
object CpclStatusCodec : PrinterStatusCodec {
    override val protocol: PrinterProtocol = PrinterProtocol.CPCL
    override val probeCommand: ByteArray = byteArrayOf(0x1B, 0x68)

    override suspend fun query(connector: PrinterConnector): PrinterStatus {
        val command = probeCommand
        if (!connector.sendData(command)) {
            return transportWriteFailed(connector, "CPCL")
        }
        delay(QUERY_SETTLE_DELAY_MS)
        val response = connector.readData(64, READ_TIMEOUT_MS)
        if (response == null || response.isEmpty()) {
            return noReadbackStatus(connector)
        }
        return parseResponse(response)
    }

    internal fun parseResponse(response: ByteArray): PrinterStatus {
        // ASCII text response from SGD (! U1 getvar) or single-byte ESC h status.
        val text = response.decodeToString().trim()
        if (response.size > 1 && text.any { it.isLetter() }) {
            val lower = text.lowercase()
            val paperOut = lower.contains("paper") && (lower.contains("out") || lower.contains("empty"))
            val coverOpen = lower.contains("head") || lower.contains("door") || lower.contains("open")
            val error = lower.contains("error") || lower.contains("jam") || lower.contains("fault")
            return PrinterStatus(
                isOnline = !paperOut && !coverOpen && !error && !lower.contains("offline"),
                isPaperOut = paperOut,
                isCoverOpen = coverOpen,
                isError = error,
                rawBytes = response,
                message = text
            )
        }

        val flags = response[0].toInt() and 0xFF
        val busy = (flags and 0x01) != 0
        val paperOut = (flags and 0x02) != 0
        val headOpen = (flags and 0x04) != 0
        val lowBattery = (flags and 0x08) != 0
        return PrinterStatus(
            isOnline = !paperOut && !headOpen && !busy,
            isPaperOut = paperOut,
            isCoverOpen = headOpen,
            isPaperNearEnd = lowBattery,
            isError = false,
            rawBytes = response,
            message = if (lowBattery) "CPCL low battery warning" else "CPCL status read"
        )
    }
}

/**
 * StarPRNT / Star Line Mode real-time status (`ESC ACK SOH` / `0x1B 0x06 0x01`) codec.
 */
object StarPrntStatusCodec : PrinterStatusCodec {
    override val protocol: PrinterProtocol = PrinterProtocol.STAR_PRNT
    override val probeCommand: ByteArray = byteArrayOf(0x1B, 0x06, 0x01)

    override suspend fun query(connector: PrinterConnector): PrinterStatus {
        val command = probeCommand
        if (!connector.sendData(command)) {
            return transportWriteFailed(connector, "StarPRNT")
        }
        delay(QUERY_SETTLE_DELAY_MS)
        val response = connector.readData(9, READ_TIMEOUT_MS)
        if (response == null || response.isEmpty()) {
            return noReadbackStatus(connector)
        }
        return parseAsb(response)
    }

    internal fun parseAsb(bytes: ByteArray): PrinterStatus {
        // Star ASB byte 2 (index 2) carries printer offline/cover; byte 3 (index 3) cutter; byte 5 (index 5) paper.
        // When a short 1-byte status is returned, evaluate index 0 as a compact ASB byte.
        val printerByte = (bytes.getOrNull(2) ?: bytes[0]).toInt() and 0xFF
        val errorByte = bytes.getOrNull(3)?.toInt()?.and(0xFF) ?: 0
        val sensorByte = bytes.getOrNull(5)?.toInt()?.and(0xFF) ?: 0

        val isOffline = (printerByte and 0x08) != 0
        val isCoverOpen = (printerByte and 0x20) != 0
        val isCutterError = (errorByte and 0x08) != 0
        val isPaperNearEnd = (sensorByte and 0x0C) != 0
        val isPaperOut = (sensorByte and 0x08) != 0

        return PrinterStatus(
            isOnline = !isOffline && !isCoverOpen && !isPaperOut && !isCutterError,
            isCoverOpen = isCoverOpen,
            isPaperOut = isPaperOut,
            isPaperNearEnd = isPaperNearEnd,
            isError = isCutterError,
            rawBytes = bytes,
            message = "StarPRNT ASB status"
        )
    }
}

private const val QUERY_SETTLE_DELAY_MS = 100L
private const val READ_TIMEOUT_MS = 500L

private fun transportWriteFailed(connector: PrinterConnector, protocolName: String) = PrinterStatus(
    isOnline = connector.isConnected(),
    isError = true,
    isStatusSupported = false,
    message = "Transport could not send $protocolName status query."
)

private fun noReadbackStatus(connector: PrinterConnector) = PrinterStatus(
    isOnline = connector.isConnected(),
    isStatusSupported = false,
    message = "No status bytes returned. This transport or printer driver may not support readback."
)
