package ke.pesatrack.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface TransactionSplitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(splits: List<TransactionSplitEntity>)

    @Query("SELECT * FROM transaction_splits WHERE transactionId = :transactionId")
    suspend fun forTransaction(transactionId: Long): List<TransactionSplitEntity>

    @Query("DELETE FROM transaction_splits WHERE transactionId = :transactionId")
    suspend fun deleteForTransaction(transactionId: Long)
}

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attach(tag: TransactionTagEntity)

    @Query(
        """SELECT tags.* FROM tags
           INNER JOIN transaction_tags ON tags.id = transaction_tags.tagId
           WHERE transaction_tags.transactionId = :transactionId
           ORDER BY tags.name"""
    )
    suspend fun forTransaction(transactionId: Long): List<TagEntity>

    @Query("DELETE FROM transaction_tags WHERE transactionId = :transactionId AND tagId = :tagId")
    suspend fun detach(transactionId: Long, tagId: Long)
}

@Dao
interface UnparsedMessageDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(message: UnparsedMessageEntity): Long

    @Query(
        """SELECT EXISTS(
               SELECT 1 FROM unparsed_messages
               WHERE sender = :sender AND body = :body AND timestamp = :timestamp
           )"""
    )
    suspend fun exists(sender: String, body: String, timestamp: Long): Boolean

    @Query("SELECT * FROM unparsed_messages WHERE resolved = 0 ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
    suspend fun unresolved(limit: Int, offset: Int): List<UnparsedMessageEntity>

    @Query("UPDATE unparsed_messages SET resolved = 1 WHERE id = :id")
    suspend fun markResolved(id: Long)
}
