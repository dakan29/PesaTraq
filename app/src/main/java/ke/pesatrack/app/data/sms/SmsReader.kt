package ke.pesatrack.app.data.sms

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FinancialSms(
    val id: Long?,
    val sender: String,
    val body: String,
    val timestamp: Long
)

interface SmsReader {
    suspend fun count(afterDate: Long?): Int

    suspend fun readBatches(
        afterDate: Long?,
        batchSize: Int = DEFAULT_BATCH_SIZE,
        onBatch: suspend (List<FinancialSms>) -> Unit
    )

    companion object {
        const val DEFAULT_BATCH_SIZE = 500
    }
}

class ContentSmsReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val senderAllowlist: SenderAllowlist
) : SmsReader {
    override suspend fun count(afterDate: Long?): Int = withContext(Dispatchers.IO) {
        val selection = selection(afterDate)
        if (selection.senders.isEmpty()) return@withContext 0
        context.contentResolver.query(
            INBOX_URI,
            arrayOf("_id"),
            selection.sql,
            selection.args,
            "date ASC"
        )?.use { it.count } ?: 0
    }

    override suspend fun readBatches(
        afterDate: Long?,
        batchSize: Int,
        onBatch: suspend (List<FinancialSms>) -> Unit
    ) = withContext(Dispatchers.IO) {
        require(batchSize > 0) { "Batch size must be positive" }
        val selection = selection(afterDate)
        if (selection.senders.isEmpty()) return@withContext
        val batch = ArrayList<FinancialSms>(batchSize)
        context.contentResolver.query(
            INBOX_URI,
            arrayOf("_id", "address", "body", "date"),
            selection.sql,
            selection.args,
            "date ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow("_id")
            val senderColumn = cursor.getColumnIndexOrThrow("address")
            val bodyColumn = cursor.getColumnIndexOrThrow("body")
            val dateColumn = cursor.getColumnIndexOrThrow("date")
            while (cursor.moveToNext()) {
                batch += FinancialSms(
                    id = cursor.getLong(idColumn),
                    sender = cursor.getString(senderColumn).orEmpty(),
                    body = cursor.getString(bodyColumn).orEmpty(),
                    timestamp = cursor.getLong(dateColumn)
                )
                if (batch.size == batchSize) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
            if (batch.isNotEmpty()) onBatch(batch.toList())
        }
        Unit
    }

    private suspend fun selection(afterDate: Long?): Selection {
        val senders = expandKnownSenderAliases(senderAllowlist.senders()).sorted()
        if (senders.isEmpty()) return Selection(emptyList(), "0", emptyArray())
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()
        senders.forEach { sender ->
            val compact = sender.compactForMatching()
            if (compact.isEmpty()) return@forEach
            if (compact.length >= PREFIX_MATCH_MIN_LENGTH) {
                clauses += "($COMPACT_ADDRESS = ? OR $COMPACT_ADDRESS LIKE ?)"
                args += compact
                args += "$compact%"
            } else {
                clauses += "$COMPACT_ADDRESS = ?"
                args += compact
            }
        }
        if (clauses.isEmpty()) return Selection(emptyList(), "0", emptyArray())
        val dateClause = if (afterDate == null) "" else " AND date >= ?"
        afterDate?.let { args += it.toString() }
        return Selection(
            senders = senders,
            sql = "(${clauses.joinToString(" OR ")})$dateClause",
            args = args.toTypedArray()
        )
    }

    private data class Selection(
        val senders: List<String>,
        val sql: String,
        val args: Array<String>
    )

    private companion object {
        const val PREFIX_MATCH_MIN_LENGTH = 4
        const val COMPACT_ADDRESS =
            "REPLACE(REPLACE(REPLACE(REPLACE(UPPER(TRIM(address)), ' ', ''), '-', ''), '.', ''), '&', '')"
        val INBOX_URI: Uri = Uri.parse("content://sms/inbox")

        fun String.compactForMatching(): String =
            uppercase().replace(Regex("[^A-Z0-9]"), "")
    }
}
