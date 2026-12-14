package ke.pesatrack.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface IncomeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: IncomeEntryEntity): Long

    @Insert
    suspend fun insertAll(entries: List<IncomeEntryEntity>): List<Long>

    @Query("SELECT * FROM income_entries ORDER BY timestamp DESC, id DESC")
    suspend fun all(): List<IncomeEntryEntity>

    @Query(
        """SELECT * FROM income_entries
           WHERE timestamp >= :start AND timestamp < :end
           ORDER BY timestamp DESC, id DESC"""
    )
    suspend fun between(start: Long, end: Long): List<IncomeEntryEntity>

    @Query(
        """SELECT * FROM income_entries
           WHERE includedInIncome = 1
             AND category NOT IN ('LOAN_INFLOW', 'OWN_TRANSFER')
             AND timestamp >= :start AND timestamp < :end
           ORDER BY timestamp DESC, id DESC"""
    )
    suspend fun includedBetween(start: Long, end: Long): List<IncomeEntryEntity>

    @Query("SELECT * FROM income_entries WHERE documentId = :documentId ORDER BY timestamp")
    suspend fun forDocument(documentId: Long): List<IncomeEntryEntity>

    @Query("DELETE FROM income_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM income_entries WHERE documentId = :documentId")
    suspend fun deleteByDocument(documentId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreAll(entries: List<IncomeEntryEntity>): List<Long>

    @Insert
    suspend fun insertDocument(document: IncomeDocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreDocument(document: IncomeDocumentEntity): Long

    @Query("SELECT * FROM income_documents ORDER BY createdAt DESC, id DESC")
    suspend fun documents(): List<IncomeDocumentEntity>

    @Query("SELECT * FROM income_documents WHERE id = :id LIMIT 1")
    suspend fun document(id: Long): IncomeDocumentEntity?

    @Query("SELECT * FROM income_documents WHERE contentHash = :hash LIMIT 1")
    suspend fun documentByHash(hash: String): IncomeDocumentEntity?

    @Query("DELETE FROM income_documents WHERE id = :id")
    suspend fun deleteDocument(id: Long)
}
