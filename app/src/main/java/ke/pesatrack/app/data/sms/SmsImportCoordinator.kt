package ke.pesatrack.app.data.sms

fun interface SmsMessageStore {
    suspend fun process(message: FinancialSms)
}

data class ImportSummary(
    val processed: Int,
    val total: Int,
    val latestMessageDate: Long?
)

class SmsImportCoordinator(
    private val reader: SmsReader,
    private val store: SmsMessageStore
) {
    suspend fun import(
        afterDate: Long?,
        onProgress: suspend (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): ImportSummary {
        val total = reader.count(afterDate)
        var processed = 0
        var latestMessageDate: Long? = null
        reader.readBatches(afterDate) { batch ->
            batch.forEach { message ->
                store.process(message)
                latestMessageDate = maxOf(latestMessageDate ?: message.timestamp, message.timestamp)
                processed++
                // Report progress often enough that the bar moves smoothly on a large inbox,
                // without hopping to the main thread for every single message.
                if (processed % PROGRESS_INTERVAL == 0) onProgress(processed, total)
            }
            onProgress(processed, total)
        }
        return ImportSummary(processed, total, latestMessageDate)
    }

    private companion object {
        const val PROGRESS_INTERVAL = 25
    }
}
