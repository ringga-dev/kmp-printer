package ngga.ring.printer.manager

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.util.BleUuidHelper
import ngga.ring.printer.util.PrinterLogger
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCharacteristic
import platform.CoreBluetooth.CBCharacteristicPropertyIndicate
import platform.CoreBluetooth.CBCharacteristicPropertyNotify
import platform.CoreBluetooth.CBCharacteristicPropertyRead
import platform.CoreBluetooth.CBCharacteristicPropertyWrite
import platform.CoreBluetooth.CBCharacteristicPropertyWriteWithoutResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithoutResponse
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.CoreBluetooth.CBPeripheral
import platform.CoreBluetooth.CBPeripheralDelegateProtocol
import platform.CoreBluetooth.CBService
import platform.CoreBluetooth.CBUUID
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSNumber
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.darwin.NSObject
import platform.posix.memcpy

/**
 * iOS CoreBluetooth Low Energy (BLE) connector.
 *
 * Honors [PrinterConfig.bleServiceUuid], [PrinterConfig.bleWriteCharacteristicUuid],
 * [PrinterConfig.bleAutoDiscover], and [PrinterConfig.bleChunkSize], and falls back
 * to scanning when CoreBluetooth has not cached the target peripheral identifier.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosBluetoothConnector : BasePrinterConnector() {
    private var centralManager: CBCentralManager? = null
    private var connectedPeripheral: CBPeripheral? = null
    private var writeCharacteristic: CBCharacteristic? = null
    private var readCharacteristic: CBCharacteristic? = null

    private var connectDeferred: CompletableDeferred<Boolean>? = null
    private var writeDeferred: CompletableDeferred<Boolean>? = null
    private val incomingBytes = Channel<ByteArray>(Channel.UNLIMITED)

    private var targetAddress: String? = null
    private var targetServiceUuid: String? = null
    private var targetWriteUuid: String? = null
    private var autoDiscoverCharacteristics: Boolean = true
    private var configuredChunkSize: Int = DEFAULT_BLE_CHUNK_SIZE
    private var commandDelayMs: Long = DEFAULT_COMMAND_DELAY_MS

    private val bleDelegate = BleDelegate()

    override suspend fun connect(config: PrinterConfig): Boolean {
        configureFlowControl(config)
        disconnect()

        val address = config.address?.trim().orEmpty()
        if (!BleUuidHelper.isValid128BitUuid(address)) {
            PrinterLogger.warn(TAG, "Invalid iOS BLE peripheral UUID: '$address'")
            return false
        }

        targetAddress = address
        targetServiceUuid = BleUuidHelper.toCoreBluetoothUuidString(config.bleServiceUuid)
        targetWriteUuid = BleUuidHelper.toCoreBluetoothUuidString(config.bleWriteCharacteristicUuid)
        autoDiscoverCharacteristics = config.bleAutoDiscover
        configuredChunkSize = config.bleChunkSize.coerceIn(1, MAX_BLE_CHUNK_SIZE)
        commandDelayMs = config.bleCommandDelayMs.coerceAtLeast(0)

        val deferred = CompletableDeferred<Boolean>()
        connectDeferred = deferred

        val manager = centralManager ?: CBCentralManager(delegate = bleDelegate, queue = null).also {
            centralManager = it
        }

        if (manager.state == CBManagerStatePoweredOn) {
            initiateConnection(manager)
        } else if (manager.state == CBManagerStatePoweredOff ||
            manager.state == CBManagerStateUnauthorized ||
            manager.state == CBManagerStateUnsupported
        ) {
            completeConnect(false)
        }

        val timeoutMs = config.connectionTimeoutMs.toLong().coerceAtLeast(MIN_CONNECT_TIMEOUT_MS)
        val ok = withTimeoutOrNull(timeoutMs) { deferred.await() } == true
        if (!ok) {
            disconnect()
        }
        return ok
    }

    private fun initiateConnection(manager: CBCentralManager) {
        val address = targetAddress ?: run {
            completeConnect(false)
            return
        }
        val uuid = NSUUID(uUIDString = address)
        val cached = manager.retrievePeripheralsWithIdentifiers(listOf(uuid))
            .filterIsInstance<CBPeripheral>()
            .firstOrNull()

        if (cached != null) {
            connectPeripheral(manager, cached)
        } else {
            // Fall back to scanning so first-time or uncached peripherals can still connect.
            manager.scanForPeripheralsWithServices(null, null)
        }
    }

    private fun connectPeripheral(manager: CBCentralManager, peripheral: CBPeripheral) {
        manager.stopScan()
        connectedPeripheral = peripheral
        peripheral.delegate = bleDelegate
        manager.connectPeripheral(peripheral, options = null)
    }

    override suspend fun sendRawData(data: ByteArray): Boolean = withContext(Dispatchers.Default) {
        val char = writeCharacteristic ?: return@withContext false
        val peripheral = connectedPeripheral ?: return@withContext false
        if (data.isEmpty()) return@withContext true

        val supportsWithResponse = (char.properties and CBCharacteristicPropertyWrite) != 0UL
        val supportsWithoutResponse = (char.properties and CBCharacteristicPropertyWriteWithoutResponse) != 0UL
        val writeType = if (supportsWithResponse && !supportsWithoutResponse) {
            CBCharacteristicWriteWithResponse
        } else {
            CBCharacteristicWriteWithoutResponse
        }

        val maxWriteLen = peripheral.maximumWriteValueLengthForType(writeType)
            .toInt()
            .coerceIn(DEFAULT_BLE_CHUNK_SIZE, MAX_BLE_CHUNK_SIZE)
        val chunkSize = configuredChunkSize.coerceAtMost(maxWriteLen).coerceAtLeast(1)

        var offset = 0
        while (offset < data.size) {
            val end = (offset + chunkSize).coerceAtMost(data.size)
            val chunk = data.copyOfRange(offset, end)
            val nsData = chunk.usePinned { pinned ->
                NSData.create(bytes = pinned.addressOf(0), length = chunk.size.toULong())
            }

            if (writeType == CBCharacteristicWriteWithResponse) {
                val deferred = CompletableDeferred<Boolean>()
                writeDeferred = deferred
                peripheral.writeValue(nsData, forCharacteristic = char, type = writeType)
                val ack = withTimeoutOrNull(WRITE_TIMEOUT_MS) { deferred.await() } == true
                writeDeferred = null
                if (!ack) return@withContext false
            } else {
                peripheral.writeValue(nsData, forCharacteristic = char, type = writeType)
            }

            offset = end
            if (offset < data.size && commandDelayMs > 0) {
                delay(commandDelayMs.coerceAtMost(MAX_INTER_CHUNK_DELAY_MS))
            }
        }
        true
    }

    override suspend fun readData(count: Int, timeout: Long): ByteArray? {
        if (count <= 0) return ByteArray(0)
        val peripheral = connectedPeripheral
        val readable = readCharacteristic
        if (peripheral != null && readable != null && (readable.properties and CBCharacteristicPropertyRead) != 0UL) {
            peripheral.readValueForCharacteristic(readable)
        }
        val received = withTimeoutOrNull(timeout.coerceAtLeast(1)) {
            incomingBytes.receive()
        } ?: return null
        return if (received.size <= count) received else received.copyOf(count)
    }

    override suspend fun disconnect() {
        centralManager?.stopScan()
        connectedPeripheral?.let { centralManager?.cancelPeripheralConnection(it) }
        connectedPeripheral = null
        writeCharacteristic = null
        readCharacteristic = null
        targetAddress = null
        completeConnect(false)
        writeDeferred?.complete(false)
        writeDeferred = null
        while (incomingBytes.tryReceive().isSuccess) {
            // Drain stale buffered notifications.
        }
    }

    override fun isConnected(): Boolean = connectedPeripheral != null && writeCharacteristic != null

    private fun completeConnect(success: Boolean) {
        val deferred = connectDeferred ?: return
        if (!deferred.isCompleted) {
            deferred.complete(success)
        }
        connectDeferred = null
    }

    private fun selectCharacteristics(service: CBService): Boolean {
        val characteristics = (service.characteristics ?: emptyList<Any?>())
            .filterIsInstance<CBCharacteristic>()

        val preferredWrite = characteristics.firstOrNull { char ->
            val uuidStr = char.UUID.UUIDString
            targetWriteUuid != null &&
                BleUuidHelper.matches(uuidStr, targetWriteUuid) &&
                isWritable(char)
        }
        val fallbackWrite = if (autoDiscoverCharacteristics) {
            characteristics.firstOrNull { isWritable(it) }
        } else {
            null
        }

        val chosenWrite = preferredWrite ?: fallbackWrite ?: return false
        writeCharacteristic = chosenWrite

        readCharacteristic = characteristics.firstOrNull { char ->
            (char.properties and (CBCharacteristicPropertyNotify or CBCharacteristicPropertyIndicate or CBCharacteristicPropertyRead)) != 0UL
        }
        readCharacteristic?.let { char ->
            if ((char.properties and (CBCharacteristicPropertyNotify or CBCharacteristicPropertyIndicate)) != 0UL) {
                connectedPeripheral?.setNotifyValue(true, forCharacteristic = char)
            }
        }
        return true
    }

    private fun isWritable(char: CBCharacteristic): Boolean {
        return (char.properties and (CBCharacteristicPropertyWrite or CBCharacteristicPropertyWriteWithoutResponse)) != 0UL
    }

    private inner class BleDelegate : NSObject(), CBCentralManagerDelegateProtocol,
        CBPeripheralDelegateProtocol {

        override fun centralManagerDidUpdateState(central: CBCentralManager) {
            when (central.state) {
                CBManagerStatePoweredOn -> {
                    if (connectDeferred != null && connectedPeripheral == null) {
                        initiateConnection(central)
                    }
                }
                CBManagerStatePoweredOff,
                CBManagerStateUnauthorized,
                CBManagerStateUnsupported -> completeConnect(false)
                else -> Unit
            }
        }

        override fun centralManager(
            central: CBCentralManager,
            didDiscoverPeripheral: CBPeripheral,
            advertisementData: Map<Any?, *>,
            RSSI: NSNumber
        ) {
            val expected = targetAddress ?: return
            if (didDiscoverPeripheral.identifier.UUIDString.equals(expected, ignoreCase = true)) {
                connectPeripheral(central, didDiscoverPeripheral)
            }
        }

        override fun centralManager(central: CBCentralManager, didConnectPeripheral: CBPeripheral) {
            val filter = if (!autoDiscoverCharacteristics && targetServiceUuid != null) {
                listOf(CBUUID.UUIDWithString(targetServiceUuid!!))
            } else {
                null
            }
            didConnectPeripheral.discoverServices(filter)
        }

        @ObjCSignatureOverride
        override fun centralManager(
            central: CBCentralManager,
            didFailToConnectPeripheral: CBPeripheral,
            error: NSError?
        ) {
            PrinterLogger.warn(TAG, "iOS BLE connect failed: ${error?.localizedDescription ?: "unknown"}")
            completeConnect(false)
        }

        @ObjCSignatureOverride
        override fun centralManager(
            central: CBCentralManager,
            didDisconnectPeripheral: CBPeripheral,
            error: NSError?
        ) {
            if (didDisconnectPeripheral == connectedPeripheral) {
                connectedPeripheral = null
                writeCharacteristic = null
                readCharacteristic = null
                completeConnect(false)
                writeDeferred?.complete(false)
            }
        }

        override fun peripheral(peripheral: CBPeripheral, didDiscoverServices: NSError?) {
            if (didDiscoverServices != null) {
                completeConnect(false)
                return
            }
            val services = (peripheral.services ?: emptyList<Any?>()).filterIsInstance<CBService>()
            if (services.isEmpty()) {
                completeConnect(false)
                return
            }

            val preferredService = targetServiceUuid?.let { expected ->
                services.firstOrNull { BleUuidHelper.matches(it.UUID.UUIDString, expected) }
            }

            val orderedServices = if (preferredService != null) {
                listOf(preferredService) + services.filter { it != preferredService }
            } else if (autoDiscoverCharacteristics) {
                services
            } else {
                emptyList()
            }

            if (orderedServices.isEmpty()) {
                completeConnect(false)
                return
            }

            orderedServices.forEach { service ->
                peripheral.discoverCharacteristics(null, forService = service)
            }
        }

        override fun peripheral(
            peripheral: CBPeripheral,
            didDiscoverCharacteristicsForService: CBService,
            error: NSError?
        ) {
            if (writeCharacteristic != null) return
            if (error == null && selectCharacteristics(didDiscoverCharacteristicsForService)) {
                completeConnect(true)
            } else if (!autoDiscoverCharacteristics) {
                completeConnect(false)
            }
        }

        @ObjCSignatureOverride
        override fun peripheral(
            peripheral: CBPeripheral,
            didWriteValueForCharacteristic: CBCharacteristic,
            error: NSError?
        ) {
            writeDeferred?.complete(error == null)
        }

        @ObjCSignatureOverride
        override fun peripheral(
            peripheral: CBPeripheral,
            didUpdateValueForCharacteristic: CBCharacteristic,
            error: NSError?
        ) {
            if (error != null) return
            val nsData = didUpdateValueForCharacteristic.value ?: return
            val length = nsData.length.toInt()
            if (length <= 0) return

            val bytes = ByteArray(length)
            nsData.bytes?.let { bytesPtr ->
                bytes.usePinned { pinned ->
                    memcpy(pinned.addressOf(0), bytesPtr, nsData.length)
                }
            }
            incomingBytes.trySend(bytes)
        }
    }

    private companion object {
        const val TAG = "IosBluetoothConnector"
        const val DEFAULT_BLE_CHUNK_SIZE = 20
        const val MAX_BLE_CHUNK_SIZE = 512
        const val DEFAULT_COMMAND_DELAY_MS = 20L
        const val MAX_INTER_CHUNK_DELAY_MS = 30L
        const val MIN_CONNECT_TIMEOUT_MS = 1_000L
        const val WRITE_TIMEOUT_MS = 3_000L
    }
}
