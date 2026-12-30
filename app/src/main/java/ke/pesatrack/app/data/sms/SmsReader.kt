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
    val timestamp: Long,
    /** Subscription id reported by Android for the SIM that received the SMS. */
    val simSubscriptionId: Int? = null,
    /** Zero-based SIM slot, when Android can map the subscription to a slot. */
    val simSlotIndex: Int? = null,
    /** Friendly SIM name (carrier or user label) stored with the transaction. */
    val simLabel: String? = null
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
        // sub_id is exposed by most dual-SIM devices but is not guaranteed by every SMS
        // provider. Try reading it first and transparently fall back if the provider rejects
        // the column, so SIM metadata is optional and never breaks SMS import.
        val withSubscription = arrayOf("_id", "address", "body", "date", "sub_id")
        val withoutSubscription = arrayOf("_id", "address", "body", "date")
        val cursor = try {
            context.contentResolver.query(
                INBOX_URI,
                withSubscription,
                selection.sql,
                selection.args,
                "date ASC"
            )
        } catch (_: IllegalArgumentException) {
            context.contentResolver.query(
                INBOX_URI,
                withoutSubscription,
                selection.sql,
                selection.args,
                "date ASC"
            )
        } catch (_: SecurityException) {
            throw SecurityException("SMS permission was denied while reading inbox")
        }
        cursor?.use {
            val hasSubscription = it.getColumnIndex("sub_id") >= 0
            val idColumn = it.getColumnIndexOrThrow("_id")
            val senderColumn = it.getColumnIndexOrThrow("address")
            val bodyColumn = it.getColumnIndexOrThrow("body")
            val dateColumn = it.getColumnIndexOrThrow("date")
            val subColumn = if (hasSubscription) it.getColumnIndexOrThrow("sub_id") else -1
            while (it.moveToNext()) {
                val subscriptionId = if (subColumn >= 0 && !it.isNull(subColumn)) {
                    it.getInt(subColumn).takeIf { id -> id >= 0 }
                } else null
                val metadata = SimMetadataResolver.resolve(context, subscriptionId)
                batch += FinancialSms(
                    id = it.getLong(idColumn),
                    sender = it.getString(senderColumn).orEmpty(),
                    body = it.getString(bodyColumn).orEmpty(),
                    timestamp = it.getLong(dateColumn),
                    simSubscriptionId = subscriptionId,
                    simSlotIndex = metadata.slotIndex,
                    simLabel = metadata.label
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
    }
}
