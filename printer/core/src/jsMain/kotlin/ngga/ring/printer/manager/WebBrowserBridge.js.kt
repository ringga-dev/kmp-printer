package ngga.ring.printer.manager

import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.suspendCancellableCoroutine
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLImageElement
import org.w3c.dom.events.Event
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

internal actual val webPlatformName: String = "JS Browser"

internal actual suspend fun webUsbRequestAndOpen(): WebUsbSession? =
    suspendCancellableCoroutine { cont ->
        try {
            val nav = window.navigator.asDynamic()
            if (nav.usb == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            var openedDevice: dynamic = null
            nav.usb.requestDevice(js("({ filters: [{ classCode: 7 }] })"))
                .then { d ->
                    openedDevice = d
                    d.open()
                }
                .then { openedDevice.selectConfiguration(1) }
                .then { openedDevice.claimInterface(0) }
                .then { cont.resume(JsWebUsbSession(openedDevice)) }
                .catch { cont.resume(null) }
        } catch (_: Throwable) {
            cont.resume(null)
        }
    }

private class JsWebUsbSession(private var device: dynamic) : WebUsbSession {
    override val isOpen: Boolean
        get() = device != null

    override suspend fun transferOut(endpoint: Int, data: ByteArray): Boolean =
        suspendCancellableCoroutine { cont ->
            val d = device ?: run { cont.resume(false); return@suspendCancellableCoroutine }
            try {
                d.transferOut(endpoint, data.toTypedArray().asDynamic())
                    .then { cont.resume(true) }
                    .catch { cont.resume(false) }
            } catch (_: Throwable) {
                cont.resume(false)
            }
        }

    override suspend fun close() {
        val d = device
        device = null
        runCatching { d?.close() }
    }
}

internal actual suspend fun webSerialRequestAndOpen(baudRate: Int): WebSerialSession? =
    suspendCancellableCoroutine { cont ->
        try {
            val serial = window.navigator.asDynamic().serial
            if (serial == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            var port: dynamic = null
            val options = js("({ baudRate: baudRate })")
            serial.requestPort()
                .then { requested: dynamic ->
                    port = requested
                    requested.open(options)
                }
                .then {
                    val writer = port.writable.getWriter()
                    cont.resume(JsWebSerialSession(port, writer))
                }
                .catch {
                    runCatching { port?.close() }
                    cont.resume(null)
                }
        } catch (_: Throwable) {
            cont.resume(null)
        }
    }

private class JsWebSerialSession(
    private var port: dynamic,
    private var writer: dynamic
) : WebSerialSession {
    override val isOpen: Boolean
        get() = writer != null

    override suspend fun write(data: ByteArray): Boolean =
        suspendCancellableCoroutine { cont ->
            val activeWriter = writer ?: run { cont.resume(false); return@suspendCancellableCoroutine }
            try {
                activeWriter.write(data.toTypedArray().asDynamic())
                    .then { cont.resume(true) }
                    .catch {
                        writer = null
                        cont.resume(false)
                    }
            } catch (_: Throwable) {
                writer = null
                cont.resume(false)
            }
        }

    override suspend fun close() {
        val activeWriter = writer
        writer = null
        if (activeWriter != null) {
            runCatching { activeWriter.releaseLock() }
        }
        val activePort = port
        port = null
        if (activePort != null) {
            runCatching { activePort.close() }
        }
    }
}

internal actual suspend fun webBleRequestAndConnect(): WebBleSession? =
    suspendCancellableCoroutine { cont ->
        try {
            val nav = window.navigator.asDynamic()
            if (nav.bluetooth == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            var device: dynamic = null
            nav.bluetooth.requestDevice(
                js("({ filters: [{ services: ['0000ff00-0000-1000-8000-00805f9b34fb'] }, { services: [0xff00] }, { namePrefix: 'Printer' }, { namePrefix: 'MTP' }] })")
            )
                .then { d ->
                    device = d
                    d.gatt.connect()
                }
                .then { server -> server.getPrimaryService(0xff00) }
                .then { service -> service.getCharacteristic(0xff01) }
                .then { char -> cont.resume(JsWebBleSession(device, char)) }
                .catch { cont.resume(null) }
        } catch (_: Throwable) {
            cont.resume(null)
        }
    }

private class JsWebBleSession(
    private var device: dynamic,
    private var characteristic: dynamic
) : WebBleSession {
    override val isConnected: Boolean
        get() = device != null && characteristic != null

    override suspend fun writeValue(data: ByteArray): Boolean =
        suspendCancellableCoroutine { cont ->
            val char = characteristic ?: run { cont.resume(false); return@suspendCancellableCoroutine }
            try {
                char.writeValue(data.toTypedArray().asDynamic())
                    .then { cont.resume(true) }
                    .catch { cont.resume(false) }
            } catch (_: Throwable) {
                cont.resume(false)
            }
        }

    override suspend fun disconnect() {
        val d = device
        device = null
        characteristic = null
        runCatching { d?.gatt?.disconnect() }
    }
}

internal actual fun webRasterizeDomImageToGrayscale(image: Any, maxWidth: Int): WebGrayscaleRaster {
    val source: dynamic = image
    val sourceWidth: Int = when (image) {
        is HTMLImageElement -> image.width
        is HTMLCanvasElement -> image.width
        else -> (source.width as? Number)?.toInt() ?: 0
    }
    val sourceHeight: Int = when (image) {
        is HTMLImageElement -> image.height
        is HTMLCanvasElement -> image.height
        else -> (source.height as? Number)?.toInt() ?: 0
    }

    if (!acceptsDomImage(image)) {
        throw IllegalArgumentException(
            "JS image processing expects an HTMLImageElement, ImageBitmap or HTMLCanvasElement"
        )
    }
    require(sourceWidth > 0 && sourceHeight > 0) { "Image has no intrinsic size" }

    val targetHeight = ((sourceHeight.toDouble() * maxWidth) / sourceWidth)
        .toInt()
        .coerceAtLeast(1)

    val canvas = document.createElement("canvas") as HTMLCanvasElement
    canvas.width = maxWidth
    canvas.height = targetHeight

    val ctx = canvas.getContext("2d")
    ctx.asDynamic().fillStyle = "white"
    ctx.asDynamic().fillRect(0, 0, maxWidth, targetHeight)
    ctx.asDynamic().drawImage(image.asDynamic(), 0, 0, maxWidth, targetHeight)

    val data: dynamic = ctx.asDynamic().getImageData(0, 0, maxWidth, targetHeight).data
    val gray = IntArray(maxWidth * targetHeight)
    for (index in gray.indices) {
        val r = (data[index * 4] as Number).toInt()
        val g = (data[index * 4 + 1] as Number).toInt()
        val b = (data[index * 4 + 2] as Number).toInt()
        gray[index] = (r * 0.299 + g * 0.587 + b * 0.114).toInt()
    }
    return WebGrayscaleRaster(gray, maxWidth, targetHeight)
}

internal actual suspend fun webDecodeImageBytesToGrayscale(data: ByteArray, maxWidth: Int): WebGrayscaleRaster? {
    var objectUrl: String? = null
    return try {
        val url: dynamic = window.asDynamic().URL
        val mime = if (isSvgPayload(data)) "image/svg+xml" else ""
        val blob: dynamic = js("new Blob([data], { type: mime })")
        objectUrl = url.createObjectURL(blob) as String

        val image = document.createElement("img") as HTMLImageElement
        image.src = objectUrl
        if (!image.complete || image.naturalWidth == 0) {
            awaitImageLoad(image)
        }
        webRasterizeDomImageToGrayscale(image, maxWidth)
    } catch (_: Throwable) {
        null
    } finally {
        objectUrl?.let { window.asDynamic().URL.revokeObjectURL(it) }
    }
}

private suspend fun awaitImageLoad(image: HTMLImageElement) = suspendCoroutine { continuation ->
    val onLoad: (Event) -> Unit = { continuation.resume(Unit) }
    val onError: (Event) -> Unit = {
        continuation.resumeWithException(IllegalStateException("Image failed to decode"))
    }
    image.addEventListener("load", onLoad)
    image.addEventListener("error", onError)
}

private fun acceptsDomImage(image: Any): Boolean =
    image is HTMLImageElement ||
        image is HTMLCanvasElement ||
        hasDrawableSize(image)

private fun hasDrawableSize(image: Any): Boolean {
    val dynamicImage = image.asDynamic()
    return dynamicImage != null &&
        dynamicImage.width != null &&
        dynamicImage.height != null
}
