package ke.pesatrack.app.data.sms

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsImportCoordinatorTest {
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
        assertEquals((1..10).map { it * 500 to 5_000 }, updates)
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
