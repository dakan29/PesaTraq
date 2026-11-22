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
            }
            processed += batch.size
            onProgress(processed, total)
        }
        return ImportSummary(processed, total, latestMessageDate)
    }
}
