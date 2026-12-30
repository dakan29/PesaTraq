package ke.pesatrack.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface FreedomDao {
    @Query("SELECT * FROM freedom_profile WHERE id = 1")
    suspend fun profile(): FreedomProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: FreedomProfileEntity)

    @Query("SELECT * FROM debts ORDER BY annualRatePercent DESC, balanceCents ASC")
    suspend fun debts(): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDebt(debt: DebtEntity): Long

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebt(id: Long)

    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1")
    suspend fun debtById(id: Long): DebtEntity?
}

@Dao
interface AlertStateDao {
    @Query("SELECT * FROM alert_states")
    suspend fun all(): List<AlertStateEntity>

    @Query("SELECT * FROM alert_states WHERE alertKey = :key LIMIT 1")
    suspend fun byKey(key: String): AlertStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: AlertStateEntity)

    @Query("DELETE FROM alert_states")
    suspend fun clear()
}
