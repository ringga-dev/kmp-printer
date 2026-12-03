package ngga.ring.printer.util.platform

/**
 * Web (JS & WasmJS) implementation of the platform encoder.
 *
 * Delegates to the shared pure Kotlin charset tables in [CharsetEncoder].
 */
actual fun encodeString(text: String, charsetName: String): ByteArray =
    CharsetEncoder.encode(text, charsetName)
