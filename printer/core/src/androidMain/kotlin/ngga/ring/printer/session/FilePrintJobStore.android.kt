package ngga.ring.printer.session

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Disk-backed [PrintJobStore] for Android environments (e.g. `File(context.filesDir, "print_queue")`).
 * Each queued job is written atomically via temp file + rename using [PrintJobFrameCodec].
 */
class FilePrintJobStore(
    private val directory: File
) : PrintJobStore {

    private val mutex = Mutex()

    init {
        if (!directory.exists()) {
            directory.mkdirs()
        }
    }

    override suspend fun enqueue(job: QueuedPrintJob) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                if (!directory.exists()) directory.mkdirs()
                val target = jobFile(job.id)
                val temp = File(directory, "${safeFileName(job.id)}.tmp")
                temp.writeBytes(PrintJobFrameCodec.encode(job))
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    target.writeBytes(temp.readBytes())
                    temp.delete()
                }
            }
        }
    }

    override suspend fun peekAll(): List<QueuedPrintJob> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val files = directory.listFiles { file -> file.isFile && file.name.endsWith(JOB_EXT) }
                ?: return@withContext emptyList()
            files.sortedBy { it.name }
                .mapNotNull { file -> PrintJobFrameCodec.decode(file.readBytes()) }
        }
    }

    override suspend fun remove(id: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val file = jobFile(id)
                if (file.exists()) file.delete()
            }
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                directory.listFiles { file -> file.isFile && file.name.endsWith(JOB_EXT) }
                    ?.forEach { it.delete() }
            }
        }
    }

    override suspend fun count(): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            directory.listFiles { file -> file.isFile && file.name.endsWith(JOB_EXT) }?.size ?: 0
        }
    }

    private fun jobFile(id: String): File = File(directory, "${safeFileName(id)}$JOB_EXT")

    private fun safeFileName(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private companion object {
        const val JOB_EXT = ".kpjob"
    }
}
