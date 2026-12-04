package ngga.ring.printer.session

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Represents a queued print payload awaiting delivery when the printer reconnects.
 */
data class QueuedPrintJob(
    val id: String,
    val payload: ByteArray,
    val createdAtEpochMs: Long = 0L,
    val attemptCount: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QueuedPrintJob) return false
        return id == other.id &&
            createdAtEpochMs == other.createdAtEpochMs &&
            attemptCount == other.attemptCount &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + createdAtEpochMs.hashCode()
        result = 31 * result + attemptCount
        return result
    }
}

/**
 * Storage abstraction for offline/queued print jobs.
 * Default implementation is [InMemoryPrintJobStore]; JVM and Android callers
 * can pass a `FilePrintJobStore` for crash/restart durability.
 */
interface PrintJobStore {
    suspend fun enqueue(job: QueuedPrintJob)
    suspend fun peekAll(): List<QueuedPrintJob>
    suspend fun remove(id: String)
    suspend fun clear()
    suspend fun count(): Int
}

/**
 * Thread-safe in-memory [PrintJobStore] suitable for all KMP targets.
 */
class InMemoryPrintJobStore : PrintJobStore {
    private val mutex = Mutex()
    private val jobs = mutableListOf<QueuedPrintJob>()

    override suspend fun enqueue(job: QueuedPrintJob) {
        mutex.withLock {
            jobs.removeAll { it.id == job.id }
            jobs.add(job)
        }
    }

    override suspend fun peekAll(): List<QueuedPrintJob> = mutex.withLock {
        jobs.toList()
    }

    override suspend fun remove(id: String) {
        mutex.withLock {
            jobs.removeAll { it.id == id }
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            jobs.clear()
        }
    }

    override suspend fun count(): Int = mutex.withLock { jobs.size }
}

/**
 * Compact big-endian binary codec for persisting [QueuedPrintJob] records
 * without external serialization dependencies.
 *
 * Frame layout: `[magic:4B][version:1B][idLen:4B][idBytes][createdAt:8B][attempts:4B][payloadLen:4B][payloadBytes]`
 */
object PrintJobFrameCodec {
    private const val MAGIC = 0x4B504A42 // "KPJB"
    private const val VERSION: Byte = 1

    fun encode(job: QueuedPrintJob): ByteArray {
        val idBytes = job.id.encodeToByteArray()
        val total = 4 + 1 + 4 + idBytes.size + 8 + 4 + 4 + job.payload.size
        val out = ByteArray(total)
        var pos = 0

        pos = writeInt(out, pos, MAGIC)
        out[pos++] = VERSION
        pos = writeInt(out, pos, idBytes.size)
        idBytes.copyInto(out, pos)
        pos += idBytes.size
        pos = writeLong(out, pos, job.createdAtEpochMs)
        pos = writeInt(out, pos, job.attemptCount)
        pos = writeInt(out, pos, job.payload.size)
        job.payload.copyInto(out, pos)
        return out
    }

    fun decode(bytes: ByteArray): QueuedPrintJob? {
        if (bytes.size < 25) return null
        var pos = 0
        val magic = readInt(bytes, pos); pos += 4
        if (magic != MAGIC) return null
        val version = bytes[pos++]
        if (version != VERSION) return null

        val idLen = readInt(bytes, pos); pos += 4
        if (idLen <= 0 || pos + idLen + 16 > bytes.size) return null
        val id = bytes.copyOfRange(pos, pos + idLen).decodeToString()
        pos += idLen

        val createdAt = readLong(bytes, pos); pos += 8
        val attempts = readInt(bytes, pos); pos += 4
        val payloadLen = readInt(bytes, pos); pos += 4
        if (payloadLen < 0 || pos + payloadLen > bytes.size) return null

        val payload = bytes.copyOfRange(pos, pos + payloadLen)
        return QueuedPrintJob(
            id = id,
            payload = payload,
            createdAtEpochMs = createdAt,
            attemptCount = attempts
        )
    }

    private fun writeInt(dst: ByteArray, offset: Int, value: Int): Int {
        dst[offset] = ((value ushr 24) and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        dst[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        dst[offset + 3] = (value and 0xFF).toByte()
        return offset + 4
    }

    private fun readInt(src: ByteArray, offset: Int): Int {
        return ((src[offset].toInt() and 0xFF) shl 24) or
            ((src[offset + 1].toInt() and 0xFF) shl 16) or
            ((src[offset + 2].toInt() and 0xFF) shl 8) or
            (src[offset + 3].toInt() and 0xFF)
    }

    private fun writeLong(dst: ByteArray, offset: Int, value: Long): Int {
        for (shift in 56 downTo 0 step 8) {
            dst[offset + (7 - shift / 8)] = ((value ushr shift) and 0xFF).toByte()
        }
        return offset + 8
    }

    private fun readLong(src: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (src[offset + i].toLong() and 0xFFL)
        }
        return result
    }
}
