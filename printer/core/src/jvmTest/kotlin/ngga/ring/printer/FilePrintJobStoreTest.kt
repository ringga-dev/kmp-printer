package ngga.ring.printer

import kotlinx.coroutines.test.runTest
import ngga.ring.printer.session.FilePrintJobStore
import ngga.ring.printer.session.QueuedPrintJob
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class FilePrintJobStoreTest {

    @Test
    fun persistsAndReloadsQueuedPrintJobsAcrossStoreInstances() = runTest {
        val dir = Files.createTempDirectory("kmp-printer-jobs").toFile()
        try {
            val firstStore = FilePrintJobStore(dir)
            firstStore.enqueue(QueuedPrintJob("job_01", byteArrayOf(0x1B, 0x40, 0x41), createdAtEpochMs = 100L))
            firstStore.enqueue(QueuedPrintJob("job_02", byteArrayOf(0x1B, 0x40, 0x42), createdAtEpochMs = 200L))
            assertEquals(2, firstStore.count())

            // New instance reading from the same folder
            val reloaded = FilePrintJobStore(dir)
            val jobs = reloaded.peekAll()
            assertEquals(2, jobs.size)
            assertEquals("job_01", jobs[0].id)
            assertContentEquals(byteArrayOf(0x1B, 0x40, 0x42), jobs[1].payload)

            reloaded.remove("job_01")
            assertEquals(1, reloaded.count())
            reloaded.clear()
            assertEquals(0, reloaded.count())
        } finally {
            dir.deleteRecursively()
        }
    }
}
