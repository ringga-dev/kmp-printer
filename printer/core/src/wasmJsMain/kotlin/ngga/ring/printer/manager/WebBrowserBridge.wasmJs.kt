@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package ngga.ring.printer.manager

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.js.JsAny
import kotlin.js.js

internal actual val webPlatformName: String = "WasmJS Browser"

private external interface JsUint8Array : JsAny

private fun jsCreateUint8Array(length: Int): JsUint8Array =
    js("new Uint8Array(length)")

private fun jsSetUint8(arr: JsUint8Array, index: Int, value: Int): Unit =
    js("arr[index] = value")

private fun jsGetUint8(arr: JsUint8Array, index: Int): Int =
    js("arr[index]")

private fun ByteArray.toJsUint8Array(): JsUint8Array {
    val arr = jsCreateUint8Array(size)
    for (i in indices) {
        jsSetUint8(arr, i, this[i].toInt() and 0xFF)
    }
    return arr
}

// ── WebUSB ───────────────────────────────────────────────────────────────

private fun jsRequestAndOpenUsb(
    onSuccess: (JsAny) -> Unit,
    onFailure: () -> Unit
) {
    js(
        """
        try {
            if (!navigator || !navigator.usb) { onFailure(); return; }
            let opened = null;
            navigator.usb.requestDevice({ filters: [{ classCode: 7 }] })
                .then(d => { opened = d; return d.open(); })
                .then(() => opened.selectConfiguration(1))
                .then(() => opened.claimInterface(0))
                .then(() => onSuccess(opened))
                .catch(() => onFailure());
        } catch (e) {
            onFailure();
        }
        """
    )
}

private fun jsUsbTransferOut(
    device: JsAny,
    endpoint: Int,
    data: JsUint8Array,
    onDone: (Boolean) -> Unit
) {
    js(
        """
        try {
            device.transferOut(endpoint, data)
                .then(() => onDone(true))
                .catch(() => onDone(false));
        } catch (e) {
            onDone(false);
        }
        """
    )
}

private fun jsUsbClose(device: JsAny) {
    js("try { device.close().catch(() => {}); } catch (e) {}")
}

internal actual suspend fun webUsbRequestAndOpen(): WebUsbSession? =
    suspendCancellableCoroutine { cont ->
        jsRequestAndOpenUsb(
            onSuccess = { device -> cont.resume(WasmWebUsbSession(device)) },
            onFailure = { cont.resume(null) }
        )
    }

private class WasmWebUsbSession(private var device: JsAny?) : WebUsbSession {
    override val isOpen: Boolean
        get() = device != null

    override suspend fun transferOut(endpoint: Int, data: ByteArray): Boolean =
        suspendCancellableCoroutine { cont ->
            val d = device ?: run { cont.resume(false); return@suspendCancellableCoroutine }
            jsUsbTransferOut(d, endpoint, data.toJsUint8Array()) { ok ->
                cont.resume(ok)
            }
        }

    override suspend fun close() {
        val d = device
        device = null
        if (d != null) jsUsbClose(d)
    }
}

// ── Web Serial ───────────────────────────────────────────────────────────

private fun jsRequestAndOpenSerial(
    baudRate: Int,
    onSuccess: (JsAny, JsAny) -> Unit,
    onFailure: () -> Unit
) {
    js(
        """
        try {
            if (!navigator || !navigator.serial) { onFailure(); return; }
            let chosenPort = null;
            navigator.serial.requestPort()
                .then(port => {
                    chosenPort = port;
                    return port.open({ baudRate: baudRate });
                })
                .then(() => {
                    const writer = chosenPort.writable.getWriter();
                    onSuccess(chosenPort, writer);
                })
                .catch(() => {
                    try { if (chosenPort) chosenPort.close().catch(() => {}); } catch (_) {}
                    onFailure();
                });
        } catch (e) {
            onFailure();
        }
        """
    )
}

private fun jsSerialWrite(
    writer: JsAny,
    data: JsUint8Array,
    onDone: (Boolean) -> Unit
) {
    js(
        """
        try {
            writer.write(data)
                .then(() => onDone(true))
                .catch(() => onDone(false));
        } catch (e) {
            onDone(false);
        }
        """
    )
}

private fun jsSerialClose(port: JsAny?, writer: JsAny?) {
    js(
        """
        try { if (writer) writer.releaseLock(); } catch (_) {}
        try { if (port) port.close().catch(() => {}); } catch (_) {}
        """
    )
}

internal actual suspend fun webSerialRequestAndOpen(baudRate: Int): WebSerialSession? =
    suspendCancellableCoroutine { cont ->
        jsRequestAndOpenSerial(
            baudRate = baudRate,
            onSuccess = { port, writer -> cont.resume(WasmWebSerialSession(port, writer)) },
            onFailure = { cont.resume(null) }
        )
    }

private class WasmWebSerialSession(
    private var port: JsAny?,
    private var writer: JsAny?
) : WebSerialSession {
    override val isOpen: Boolean
        get() = writer != null

    override suspend fun write(data: ByteArray): Boolean =
        suspendCancellableCoroutine { cont ->
            val activeWriter = writer ?: run { cont.resume(false); return@suspendCancellableCoroutine }
            jsSerialWrite(activeWriter, data.toJsUint8Array()) { ok ->
                if (!ok) writer = null
                cont.resume(ok)
            }
        }

    override suspend fun close() {
        val activePort = port
        val activeWriter = writer
        port = null
        writer = null
        jsSerialClose(activePort, activeWriter)
    }
}

// ── Web Bluetooth ────────────────────────────────────────────────────────

private fun jsRequestAndConnectBle(
    onSuccess: (JsAny, JsAny) -> Unit,
    onFailure: () -> Unit
) {
    js(
        """
        try {
            if (!navigator || !navigator.bluetooth) { onFailure(); return; }
            let chosenDevice = null;
            navigator.bluetooth.requestDevice({
                filters: [
                    { services: ['0000ff00-0000-1000-8000-00805f9b34fb'] },
                    { services: [0xff00] },
                    { namePrefix: 'Printer' },
                    { namePrefix: 'MTP' }
                ]
            })
                .then(d => { chosenDevice = d; return d.gatt.connect(); })
                .then(server => server.getPrimaryService(0xff00))
                .then(service => service.getCharacteristic(0xff01))
                .then(ch => onSuccess(chosenDevice, ch))
                .catch(() => onFailure());
        } catch (e) {
            onFailure();
        }
        """
    )
}

private fun jsBleWriteValue(
    characteristic: JsAny,
    data: JsUint8Array,
    onDone: (Boolean) -> Unit
) {
    js(
        """
        try {
            characteristic.writeValue(data)
                .then(() => onDone(true))
                .catch(() => onDone(false));
        } catch (e) {
            onDone(false);
        }
        """
    )
}

private fun jsBleDisconnect(device: JsAny) {
    js("try { if (device && device.gatt) device.gatt.disconnect(); } catch (e) {}")
}

internal actual suspend fun webBleRequestAndConnect(): WebBleSession? =
    suspendCancellableCoroutine { cont ->
        jsRequestAndConnectBle(
            onSuccess = { device, ch -> cont.resume(WasmWebBleSession(device, ch)) },
            onFailure = { cont.resume(null) }
        )
    }

private class WasmWebBleSession(
    private var device: JsAny?,
    private var characteristic: JsAny?
) : WebBleSession {
    override val isConnected: Boolean
        get() = device != null && characteristic != null

    override suspend fun writeValue(data: ByteArray): Boolean =
        suspendCancellableCoroutine { cont ->
            val ch = characteristic ?: run { cont.resume(false); return@suspendCancellableCoroutine }
            jsBleWriteValue(ch, data.toJsUint8Array()) { ok ->
                cont.resume(ok)
            }
        }

    override suspend fun disconnect() {
        val d = device
        device = null
        characteristic = null
        if (d != null) jsBleDisconnect(d)
    }
}

// ── Browser Image / Canvas Decoding ──────────────────────────────────────

private fun jsDecodeBytesToGrayscale(
    data: JsUint8Array,
    maxWidth: Int,
    mimeType: String,
    onSuccess: (JsUint8Array, Int, Int) -> Unit,
    onFailure: () -> Unit
) {
    js(
        """
        try {
            const blob = new Blob([data], { type: mimeType });
            const objectUrl = URL.createObjectURL(blob);
            const img = document.createElement('img');
            img.onload = () => {
                try {
                    const srcW = img.naturalWidth || img.width;
                    const srcH = img.naturalHeight || img.height;
                    if (!srcW || !srcH) {
                        URL.revokeObjectURL(objectUrl);
                        onFailure();
                        return;
                    }
                    const targetH = Math.max(1, Math.floor((srcH * maxWidth) / srcW));
                    const canvas = document.createElement('canvas');
                    canvas.width = maxWidth;
                    canvas.height = targetH;
                    const ctx = canvas.getContext('2d');
                    ctx.fillStyle = 'white';
                    ctx.fillRect(0, 0, maxWidth, targetH);
                    ctx.drawImage(img, 0, 0, maxWidth, targetH);
                    const rgba = ctx.getImageData(0, 0, maxWidth, targetH).data;
                    const total = maxWidth * targetH;
                    const gray = new Uint8Array(total);
                    for (let i = 0; i < total; i++) {
                        const r = rgba[i * 4];
                        const g = rgba[i * 4 + 1];
                        const b = rgba[i * 4 + 2];
                        gray[i] = Math.floor(r * 0.299 + g * 0.587 + b * 0.114);
                    }
                    URL.revokeObjectURL(objectUrl);
                    onSuccess(gray, maxWidth, targetH);
                } catch (e) {
                    URL.revokeObjectURL(objectUrl);
                    onFailure();
                }
            };
            img.onerror = () => {
                URL.revokeObjectURL(objectUrl);
                onFailure();
            };
            img.src = objectUrl;
        } catch (e) {
            onFailure();
        }
        """
    )
}

internal actual fun webRasterizeDomImageToGrayscale(image: Any, maxWidth: Int): WebGrayscaleRaster {
    throw UnsupportedOperationException(
        "Direct DOM object rasterization is not available through Any on WasmJS; use decodeImageBytes(ByteArray) instead."
    )
}

internal actual suspend fun webDecodeImageBytesToGrayscale(
    data: ByteArray,
    maxWidth: Int
): WebGrayscaleRaster? = suspendCancellableCoroutine { cont ->
    if (data.isEmpty()) {
        cont.resume(null)
        return@suspendCancellableCoroutine
    }
    jsDecodeBytesToGrayscale(
        data = data.toJsUint8Array(),
        maxWidth = maxWidth,
        mimeType = if (isSvgPayload(data)) "image/svg+xml" else "",
        onSuccess = { grayJs, w, h ->
            val gray = IntArray(w * h) { idx -> jsGetUint8(grayJs, idx) }
            cont.resume(WebGrayscaleRaster(gray, w, h))
        },
        onFailure = {
            cont.resume(null)
        }
    )
}
