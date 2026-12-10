package ke.pesatrack.app.data.sms

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsImportCoordinatorTest {
    @Test
    fun importWithoutDateCheckpointIncludesHistoryBeforeNovember2026() = runBlocking {
        val messages = listOf(
            FinancialSms(
                id = 1,
                sender = "MPESA",
                body = "older",
                timestamp = Instant.parse("2023-01-15T10:00:00Z").toEpochMilli()
            ),
            FinancialSms(
                id = 2,
                sender = "MPESA",
                body = "recent",
                timestamp = Instant.parse("2026-11-15T10:00:00Z").toEpochMilli()
            )
        )
        var stored = 0
        val summary = SmsImportCoordinator(FakeSmsReader(messages)) { stored++ }
            .import(afterDate = null)

        assertEquals(2, summary.processed)
        assertEquals(2, stored)
        assertEquals(messages.last().timestamp, summary.latestMessageDate)
    }

    @Test
    fun importsFiveThousandMessagesInBatchesAndReportsProgress() = runBlocking {
        val messages = (1L..5_000L).map { id ->
            FinancialSms(
                id = id,
                sender = "MPESA",
                body = "transaction-$id",
                timestamp = id
            )
        }
        val reader = FakeSmsReader(messages)
        var stored = 0
        val updates = mutableListOf<Pair<Int, Int>>()
        val coordinator = SmsImportCoordinator(reader) { stored++ }

        val summary = coordinator.import(afterDate = null) { processed, total ->
            updates += processed to total
        }

        assertEquals(5_000, stored)
        assertEquals(5_000, summary.processed)
        assertEquals(5_000, summary.total)
        assertEquals(5_000L, summary.latestMessageDate)
        // Progress is now reported more frequently than once per batch so the bar moves
        // smoothly, and always ends at the exact total.
        assertEquals(5_000 to 5_000, updates.last())
        assertTrue(updates.size > 100)
        assertTrue(updates.zipWithNext().all { (earlier, later) -> later.first >= earlier.first })
        assertTrue(reader.batchSizes.all { it == SmsReader.DEFAULT_BATCH_SIZE })
    }

    private class FakeSmsReader(private val messages: List<FinancialSms>) : SmsReader {
        val batchSizes = mutableListOf<Int>()

        override suspend fun count(afterDate: Long?): Int =
            messages.count { afterDate == null || it.timestamp >= afterDate }

        override suspend fun readBatches(
            afterDate: Long?,
            batchSize: Int,
            onBatch: suspend (List<FinancialSms>) -> Unit
        ) {
            messages.asSequence()
                .filter { afterDate == null || it.timestamp >= afterDate }
                .chunked(batchSize)
                .forEach { batch ->
                    batchSizes += batch.size
                    onBatch(batch)
                }
        }
    }
}
